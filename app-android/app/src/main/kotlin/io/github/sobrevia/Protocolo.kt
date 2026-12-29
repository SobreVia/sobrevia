package io.github.sobrevia

import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/** Comandos da Mi Band 5. Iguais aos de bancada/protocolo.py. Nada aqui grava firmware. */
object Protocolo {
    fun pedacos(dados: ByteArray, tipo: Int, mtu: Int): List<ByteArray> {
        val partes = dados.toList().chunked(mtu - 6)
        return partes.mapIndexed { n, p ->
            val flags = when {
                n == partes.lastIndex -> if (n == 0) 0xC0 else 0x80
                n > 0 -> 0x40
                else -> 0
            }
            byteArrayOf(0, (flags or tipo).toByte(), n.toByte()) + p.toByteArray()
        }
    }

    fun notificacao(titulo: String, texto: String): ByteArray = ByteArrayOutputStream().apply {
        write(byteArrayOf(0xFA.toByte(), 0, 0, 0, 0, 1, 0))
        write("$titulo\u0000$texto\u0000SobreVia\u0000".toByteArray())
    }.toByteArray()

    fun chamada(texto: String) = byteArrayOf(3, 0, 0, 0, 0, 0) + texto.toByteArray() + byteArrayOf(0, 0, 0, 2)
    fun fimChamada() = byteArrayOf(3, 3, 0, 0, 0, 0)

    fun responderDesafio(chave: ByteArray, resposta: ByteArray): ByteArray {
        val aes = Cipher.getInstance("AES/ECB/NoPadding")
        aes.init(Cipher.ENCRYPT_MODE, SecretKeySpec(chave, "AES"))
        return byteArrayOf(3, 0) + aes.doFinal(resposta.copyOfRange(3, 19))
    }
}
