package io.github.sobrevia

enum class Modo(val nome: String) { SETA("seta grande"), AVISO("aviso"), CHAMADA("chamada") }

sealed interface Acao {
    data class Mostrar(val titulo: String, val texto: String) : Acao
    data object Apagar : Acao
}

data class RadarAFrente(val id: Long, val metros: Int, val limite: Int?, val tipo: Tipo = Tipo.RADAR)

/** Modos de texto: decide quando avisar, para a pulseira nao receber um aviso por segundo. */
class Decisor(var modo: Modo) {
    private var chave = ""
    private var faixa = Int.MAX_VALUE
    private var ultimo: Acao.Mostrar? = null
    private var enviadoEm = 0L
    private var distRadar = 0

    fun reiniciar() { chave = ""; faixa = Int.MAX_VALUE; ultimo = null; enviadoEm = 0L }

    fun decidir(passo: Passo?, radar: RadarAFrente?, agora: Long): Acao? {
        val curva = passo?.metros
        val usarRadar = radar != null && (curva == null || radar.metros <= curva)
        val metros = if (usarRadar) radar!!.metros else curva
        val mostrar = when {
            usarRadar -> Acao.Mostrar("${radar!!.tipo.titulo} ${radar.limite ?: ""}".trim(), "${arredondar(radar.metros)} m")
            passo != null -> Acao.Mostrar("${passo.manobra.seta} ${passo.distancia}".trim(), passo.rua.ifBlank { passo.instrucao })
            else -> null
        }
        if (mostrar == null || (metros != null && metros > LONGE)) {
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
        val novaFaixa = metros?.let { m -> FAIXAS.firstOrNull { m <= it } } ?: Int.MAX_VALUE
        // Dois radares vizinhos iguais contam como um; se a distancia salta, e outro.
        val mudou = novaChave != chave || (usarRadar && radar!!.metros > distRadar + 80)
        if (usarRadar) distRadar = radar!!.metros
        val aproximou = novaFaixa < faixa
        if (modo == Modo.CHAMADA) {
            if (mostrar == ultimo || (!mudou && agora - enviadoEm < INTERVALO_MS)) return null
        } else if (!mudou && !aproximou) return null
        chave = novaChave
        faixa = if (mudou) novaFaixa else minOf(faixa, novaFaixa)
        return enviar(mostrar, agora)
    }

    private fun enviar(m: Acao.Mostrar, agora: Long): Acao { ultimo = m; enviadoEm = agora; return m }
    private fun chavePasso(p: Passo) = "${p.manobra}|${p.instrucao}|${p.rua}"
    private fun arredondar(m: Int) = (m + 5) / 10 * 10

    companion object {
        const val LONGE = 1000
        const val INTERVALO_MS = 2000L
        val FAIXAS = listOf(30, 100, 200, 300, 500, 1000)
    }
}
