package io.github.sobrevia

enum class Modo(val nome: String) { SETA("seta grande"), AVISO("aviso"), CHAMADA("chamada") }

sealed interface Acao {
    data class Mostrar(val titulo: String, val texto: String, val quadro: Quadro) : Acao
    data object Apagar : Acao
}

data class RadarAFrente(val id: Long, val metros: Int, val limite: Int?, val tipo: Tipo = Tipo.RADAR)

/** Decide o que mostrar e quando, para a pulseira nao receber um aviso por segundo. */
class Decisor(var modo: Modo) {
    private var chave = ""
    private var faixa = Int.MAX_VALUE
    private var distRadar = 0
    private var excesso = false
    private var fase = Fase.LONGE
    private var ultimo: Acao.Mostrar? = null
    private var enviadoEm = 0L

    fun reiniciar() { chave = ""; faixa = Int.MAX_VALUE; ultimo = null; enviadoEm = 0L }

    fun decidir(passo: Passo?, radarLido: RadarAFrente?, agora: Long, velocidade: Float = 0f): Acao? {
        // A tela demora a chegar: usa a distancia que vai valer quando ela aparecer.
        val andado = if (modo == Modo.SETA) (velocidade * ATRASO_S).toInt() else 0
        val curva = passo?.metros?.let { maxOf(0, it - andado) }
        val radar = radarLido?.let { it.copy(metros = maxOf(0, it.metros - andado)) }
        // Na hora de virar, a curva vem antes do radar.
        val usarRadar = radar != null && (curva == null || (radar.metros <= curva && Fase.de(curva, velocidade) != Fase.AGORA))
        val metros = if (usarRadar) radar!!.metros else curva
        val novaFase = Fase.de(metros, velocidade)
        // Folga de 3 km/h, e outra para voltar, para a tela nao ficar piscando.
        val kmh = velocidade * 3.6f
        val novoExcesso = usarRadar && radar!!.limite?.let { kmh > it + if (excesso) 0 else 3 } == true
        val mostrar = when {
            usarRadar -> Acao.Mostrar("${radar!!.tipo.titulo} ${radar.limite ?: ""}".trim(), "${arredondar(radar.metros)} m",
                Quadro(Manobra.FRENTE, radar.metros, true, radar.limite, novaFase, novoExcesso, radar.tipo))
            passo != null -> Acao.Mostrar("${passo.manobra.seta} ${passo.distancia}".trim(), passo.rua.ifBlank { passo.instrucao },
                Quadro(passo.manobra, curva, fase = novaFase))
            else -> null
        }
        if (mostrar == null || (modo != Modo.SETA && metros != null && metros > LONGE)) {
            // Reta longa ou fim da rota: solta a tela, mas ainda avisa a manobra nova uma vez.
            val nova = passo != null && chavePasso(passo) != chave
            if (nova) {
                chave = chavePasso(passo!!); faixa = Int.MAX_VALUE
                if (modo != Modo.CHAMADA) return enviar(mostrar!!, agora)
            }
            if (passo == null) chave = ""
            val aceso = ultimo != null
            ultimo = null
            return if (aceso && modo == Modo.CHAMADA) Acao.Apagar else null
        }
        val novaChave = if (usarRadar) "${radar!!.tipo} ${radar.limite}" else chavePasso(passo!!)
        val novaFaixa = metros?.let { m -> (if (modo == Modo.SETA) FAIXAS_SETA else FAIXAS).firstOrNull { m <= it } } ?: Int.MAX_VALUE
        // Dois radares vizinhos iguais contam como um; se a distancia salta, e outro.
        val mudou = novaChave != chave || (usarRadar && radar!!.metros > distRadar + 80)
        if (usarRadar) distRadar = radar!!.metros
        val aproximou = novaFaixa < faixa || (modo == Modo.SETA && (novaFase > fase || novoExcesso != excesso))
        if (modo == Modo.CHAMADA) {
            if (mostrar == ultimo || (!mudou && agora - enviadoEm < INTERVALO_MS)) return null
        } else if (!mudou && !aproximou) return null
        chave = novaChave
        excesso = novoExcesso
        fase = if (mudou) novaFase else maxOf(fase, novaFase)
        faixa = if (mudou) novaFaixa else minOf(faixa, novaFaixa)
        return enviar(mostrar, agora)
    }

    private fun enviar(m: Acao.Mostrar, agora: Long): Acao { ultimo = m; enviadoEm = agora; return m }
    private fun chavePasso(p: Passo) = "${p.manobra}|${p.instrucao}|${p.rua}"
    private fun arredondar(m: Int) = (m + 5) / 10 * 10

    companion object {
        const val LONGE = 1000
        const val INTERVALO_MS = 2000L
        const val ATRASO_S = 1.5f
        val FAIXAS_SETA = listOf(30, 50, 100, 150, 200, 250, 300, 400, 500, 750, 1000, 1500) + (2..10).map { it * 1000 } +
            (3..100).map { it * 5000 }
        val FAIXAS = listOf(30, 100, 200, 300, 500, 1000)
    }
}
