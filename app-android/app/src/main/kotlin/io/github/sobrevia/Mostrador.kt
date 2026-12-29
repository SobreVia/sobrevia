package io.github.sobrevia

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * Mostrador (tela inteira) da Mi Band 5. Parte de um modelo que ja funciona e troca so a imagem
 * de fundo: 126x294, 4 cores, 2 bits por ponto. Os numeros do relogio ficam transparentes.
 */
object Mostrador {
    const val LARGURA = 126
    const val ALTURA = 294
    private const val TAMANHO = 23660
    private const val FUNDO = 0x100
    private const val LINHA = 32
    private const val DIGITOS = 0x25E0

    /** [pontos]: indice de cor (0 a 3) de cada ponto, linha a linha. [cores]: 4 cores 0xRRGGBB. */
    fun montar(modelo: ByteArray, pontos: ByteArray, cores: IntArray, apagarRelogio: Boolean = true): ByteArray {
        validar(modelo)
        require(modelo.size == TAMANHO && pontos.size == LARGURA * ALTURA && cores.size == 4)
        val b = modelo.copyOf()
        cores.forEachIndexed { i, c ->
            val o = FUNDO + 16 + i * 4
            b[o] = (c shr 16).toByte(); b[o + 1] = (c shr 8).toByte(); b[o + 2] = c.toByte(); b[o + 3] = 0
        }
        b.fill(0, FUNDO + 32, FUNDO + 32 + LINHA * ALTURA)
        for (y in 0 until ALTURA) for (x in 0 until LARGURA) {
            val o = FUNDO + 32 + y * LINHA + x / 4
            b[o] = (b[o].toInt() or ((pontos[y * LARGURA + x].toInt() and 3) shl (6 - 2 * (x % 4)))).toByte()
        }
        if (apagarRelogio) {
            var o = DIGITOS
            while (o < b.size) {
                check(b[o] == 'B'.code.toByte() && b[o + 1] == 'M'.code.toByte())
                val altura = b[o + 6].toInt() and 0xFF
                val inicio = o + 16 + 4 * (b[o + 12].toInt() and 0xFF)
                val fim = inicio + altura * (b[o + 8].toInt() and 0xFF)
                b.fill(0, inicio, fim)
                o = fim
            }
            // Cada imagem precisa de identificacao propria, senao a pulseira pode achar que e a mesma.
            ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putInt(18, crc(b.copyOfRange(22, b.size)))
        }
        return b
    }

    /** Trava de seguranca: so mostradores passam, nunca firmware, fonte ou recursos. */
    fun validar(b: ByteArray) = require(b.size in 100..400_000 && String(b, 0, 4, Charsets.ISO_8859_1) == "UIHH" && b[4] in 1..2)

    fun crc(b: ByteArray) = CRC32().apply { update(b) }.value.toInt()

    fun pacoteConfig(b: ByteArray): ByteArray {
        validar(b)
        return byteArrayOf(0x39, 0, 0, -1, -1, -1) + b.copyOfRange(18, 22)
    }

    /** O 0x08 fixo quer dizer "mostrador". */
    fun pacoteInicio(b: ByteArray): ByteArray {
        validar(b)
        return byteArrayOf(1, 8) + tamanhoECrc(b)
    }

    fun tamanhoECrc(b: ByteArray): ByteArray =
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(b.size).putInt(crc(b)).array()
}

/** Quanto falta para a manobra. Em velocidade maior, cada fase comeca mais cedo. */
enum class Fase {
    LONGE, PERTO, AGORA;
    companion object {
        fun de(metros: Int?, velocidade: Float) = when {
            metros == null -> PERTO
            metros <= maxOf(30f, velocidade * 3) -> AGORA
            metros <= maxOf(300f, velocidade * 20) -> PERTO
            else -> LONGE
        }
    }
}

/** O que a tela cheia mostra. Com [radar], [limite] e a velocidade da placa. */
data class Quadro(val manobra: Manobra, val metros: Int?, val radar: Boolean = false, val limite: Int? = null,
    val fase: Fase = Fase.de(metros, 0f), val excesso: Boolean = false,
    val tipo: Tipo = Tipo.RADAR) {
    val agora get() = !radar && fase == Fase.AGORA
    /** Longe da curva: em cima "siga em frente"; embaixo, a distancia e a proxima manobra. */
    val siga get() = !radar && fase == Fase.LONGE && manobra != Manobra.FRENTE

    fun numero(): String = when {
        metros == null -> ""
        metros < 1000 -> "${(metros + 5) / 10 * 10}"
        metros < 10_000 -> "${metros / 1000},${metros % 1000 / 100}"
        else -> "${metros / 1000}"
    }
    fun unidade() = when { metros == null -> ""; metros < 1000 -> "m"; else -> "km" }
}
