package io.github.sobrevia

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/**
 * Mostrador (tela inteira) da Mi Band 5. Parte de um modelo que ja funciona e troca so a imagem
 * de fundo (126x294, 4 cores, 2 bits por ponto) e as pecas que o relogio escolhe.
 */
object Mostrador {
    const val LARGURA = 126
    const val ALTURA = 294
    private const val TAMANHO = 23660
    private const val FUNDO = 0x100
    private const val LINHA = 32
    private const val DIGITOS = 0x25E0
    private const val PARAMETROS = 0x71

    /** Limite conhecido da pulseira: 3056 pontos por peca. */
    const val PECA_L = 42
    const val PECA_A = 60
    private const val PECA_LINHA = 11
    private const val PECA_BYTES = 688

    // Ordem das 20 pecas (imagens 1 a 20): vazio,1..5 | "0" "km" | "m" vazio | 0..9
    const val X_FINAL = 84
    const val Y_UNIDADE = 26
    private fun peca(campo: Int, x: Int, y: Int, imagem: Int) =
        byteArrayOf(campo.toByte(), 8, 8, x.toByte(), 0x10, y.toByte(), 0x18, imagem.toByte(), 0x20, 10)
    private val POSICOES = byteArrayOf(0x0A, 20) + peca(0x0A, X_FINAL, 0, 6) + peca(0x12, X_FINAL, Y_UNIDADE, 8) +
        byteArrayOf(0x12, 20) + peca(0x0A, 0, 0, 1) + peca(0x12, PECA_L, 0, 11) +
        byteArrayOf(0x2A, 7, 8, 33, 0x10, 0x90.toByte(), 1, 0x18, 21, 0x58, 0)

    /** Relogio de verdade, para o fim da viagem: horas em cima, minutos embaixo. */
    const val X_RELOGIO = 21
    const val Y_HORA = 34
    const val Y_MINUTO = 104
    private val POSICOES_RELOGIO = byteArrayOf(0x0A, 20) + peca(0x0A, X_RELOGIO, Y_HORA, 11) + peca(0x12, X_RELOGIO + PECA_L, Y_HORA, 11) +
        byteArrayOf(0x12, 20) + peca(0x0A, X_RELOGIO, Y_MINUTO, 11) + peca(0x12, X_RELOGIO + PECA_L, Y_MINUTO, 11) +
        byteArrayOf(0x2A, 7, 8, 33, 0x10, 0x90.toByte(), 1, 0x18, 21, 0x58, 0)

    /** [pontos]: indice de cor (0 a 3) de cada ponto, linha a linha. [cores]: 4 cores 0xRRGGBB. */
    fun montar(modelo: ByteArray, pontos: ByteArray, cores: IntArray, pecas: List<ByteArray>? = null, relogio: Boolean = false): ByteArray {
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
        if (pecas == null) return b
        require(pecas.size == 20 && pecas.all { it.size == PECA_L * PECA_A })
        (if (relogio) POSICOES_RELOGIO else POSICOES).copyInto(b, PARAMETROS)
        // Cada peca ocupa os mesmos bytes que os numeros do modelo: 42x60 no lugar de 60x44.
        for (n in 0 until 20) {
            val o = DIGITOS + n * PECA_BYTES
            check(b[o] == 'B'.code.toByte() && b[o + 1] == 'M'.code.toByte())
            b[o + 4] = PECA_L.toByte(); b[o + 6] = PECA_A.toByte(); b[o + 8] = PECA_LINHA.toByte()
            for (c in 0..2) b[o + 20 + c] = 0x80.toByte() // cor 1: cinza, para suavizar a borda
            b.fill(0, o + 28, o + PECA_BYTES)
            for (y in 0 until PECA_A) for (x in 0 until PECA_L) {
                val k = o + 28 + y * PECA_LINHA + x / 4
                b[k] = (b[k].toInt() or ((pecas[n][y * PECA_L + x].toInt() and 3) shl (6 - 2 * (x % 4)))).toByte()
            }
        }
        b.fill(0, DIGITOS + 20 * PECA_BYTES + 24, b.size) // os dois-pontos somem
        // Cada imagem precisa de identificacao propria, senao a pulseira pode achar que e a mesma.
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putInt(18, crc(b.copyOfRange(22, b.size)))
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
            metros <= maxOf(30f, velocidade * 4) -> AGORA
            metros <= maxOf(300f, velocidade * 20) -> PERTO
            else -> LONGE
        }
    }
}

/** O que a tela mostra. Com [radar], [limite] e a velocidade da placa. */
data class Quadro(val manobra: Manobra, val metros: Int?, val radar: Boolean = false, val limite: Int? = null,
    val fase: Fase = Fase.de(metros, 0f), val excesso: Boolean = false, val tipo: Tipo = Tipo.RADAR) {
    /** Longe da curva: "siga em frente" e, embaixo, a proxima manobra. */
    val siga get() = !radar && fase == Fase.LONGE && manobra != Manobra.FRENTE
    /** O relogio so chega a 59: distancia maior ou desconhecida vai desenhada no fundo. */
    val vivo get() = metros != null && metros < 59_500

    /** O que obriga a trocar o desenho. A distancia fica de fora quando vem pelo relogio. */
    fun cara() = copy(metros = when { metros == null -> null; vivo -> 0; else -> metros / 10_000 * 10_000 })

    /** 11h = metros (o relogio marca dezenas); 22h = quilometros. So horas do dia. */
    fun relogio(): Comando.Relogio? = when {
        !vivo -> null
        metros!! < 595 -> Comando.Relogio(11, (metros + 5) / 10)
        else -> Comando.Relogio(22, maxOf(1, (metros + 500) / 1000))
    }
}
