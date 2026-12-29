package io.github.sobrevia

sealed interface Comando {
    /** Troca o desenho de fundo. A pulseira mostra "sincronizando" por cerca de 1 s. */
    data class Imagem(val quadro: Quadro) : Comando
    /** Acerta o relogio da pulseira, que no nosso mostrador aparece como distancia. Instantaneo. */
    data class Relogio(val hora: Int, val minuto: Int) : Comando
    /** Uma chamada rapidissima: acende a tela por 10 s e atualiza os numeros. */
    data class Acender(val texto: String) : Comando
    /** Fim da viagem: volta ao relogio comum, com a hora certa. */
    data object Encerrar : Comando
}

/**
 * Modo seta grande. O desenho vai uma vez por manobra; os metros mudam pelo relogio.
 * Chamar a cada segundo, com o que se sabe agora.
 */
class PainelVivo(var sempreAcesa: Boolean = false) {
    private var cara: Quadro? = null
    private var relogio: Comando.Relogio? = null
    private var relogioEm = 0L
    private var acesoEm = 0L
    private var passoAtual = ""
    private var metrosAntes: Int? = null
    private var mexeuEm = 0L
    private var ultimoEm = 0L
    var quadro: Quadro? = null
        private set

    fun reiniciar() { cara = null; relogio = null; passoAtual = ""; metrosAntes = null; quadro = null }

    fun decidir(passo: Passo?, radar: RadarAFrente?, agora: Long, velocidade: Float = 0f): List<Comando> {
        val q = montar(passo, radar, velocidade)
        quadro = q
        if (q == null) {
            passoAtual = ""
            if (cara == null || agora - ultimoEm < FIM_MS) return emptyList()
            reiniciar()
            return listOf(Comando.Encerrar)
        }
        ultimoEm = agora
        val saida = mutableListOf<Comando>()
        if (q.metros != metrosAntes) { metrosAntes = q.metros; mexeuEm = agora }
        val chave = passo?.let { "${it.manobra}|${it.instrucao}|${it.rua}" } ?: ""
        val passoNovo = chave != passoAtual
        passoAtual = chave

        val novaCara = q.cara()
        val imagem = novaCara != cara
        val perto = q.radar || q.fase != Fase.LONGE
        val intervalo = if (perto && q.relogio() != relogio) RAPIDO_MS else ACENDER_MS
        val segurar = agora - acesoEm >= intervalo && agora - mexeuEm < (if (sempreAcesa) 300_000 else 60_000) &&
            (sempreAcesa || q.radar || (q.metros != null && q.metros <= maxOf(1000f, velocidade * 40)))
        val acender = !imagem && (segurar || (passoNovo && agora - acesoEm >= RAPIDO_MS))

        // O numero vai antes: a pulseira so o redesenha quando a imagem ou a chamada entra em cena.
        // Repete de tempos em tempos porque o relogio anda sozinho.
        val r = q.relogio()
        if (r != null && (imagem || relogio == null || (r != relogio && (acender || agora - relogioEm >= RAPIDO_MS)) || agora - relogioEm >= 20_000)) {
            relogio = r; relogioEm = agora; saida += r
        }
        if (imagem) { cara = novaCara; acesoEm = agora + 1_000; saida += Comando.Imagem(q) }
        if (acender) { acesoEm = agora; saida += Comando.Acender("SobreVia") }
        return saida
    }

    private fun montar(passo: Passo?, radarLido: RadarAFrente?, v: Float): Quadro? {
        val andado = (v * ATRASO_S).toInt()
        val curva = passo?.metros?.let { maxOf(0, it - andado) }
        val radar = radarLido?.let { it.copy(metros = maxOf(0, it.metros - andado)) }
        val fase = Fase.de(curva, v)
        // Perto de virar, a curva vem antes do radar.
        if (radar != null && (curva == null || (radar.metros <= curva && fase != Fase.AGORA))) {
            val c = cara
            val mesmo = c != null && c.radar && c.tipo == radar.tipo && c.limite == radar.limite
            // Passou do limite: fica vermelho ate o fim deste radar, para nao trocar a imagem a toda hora.
            val excesso = (mesmo && c!!.excesso) || (radar.limite != null && v * 3.6f > radar.limite + 3)
            return Quadro(Manobra.FRENTE, radar.metros, true, radar.limite, Fase.PERTO, excesso, radar.tipo)
        }
        if (passo == null) return null
        // Depois de mostrar a curva grande, nao volta para "siga" se a velocidade cair.
        val c = cara
        val jaPerto = c != null && !c.radar && c.manobra == passo.manobra && c.fase == Fase.PERTO &&
            curva != null && (metrosAntes ?: Int.MAX_VALUE) >= curva - 50
        return Quadro(passo.manobra, curva, fase = if (fase == Fase.LONGE && !jaPerto) Fase.LONGE else Fase.PERTO)
    }

    companion object {
        const val RAPIDO_MS = 2_900L
        const val FIM_MS = 30_000L
        const val ACENDER_MS = 8_000L
        const val ATRASO_S = 0.7f
    }
}
