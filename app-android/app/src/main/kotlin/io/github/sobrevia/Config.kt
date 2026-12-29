package io.github.sobrevia

import android.content.Context
import java.io.File

/** Endereco e chave da pulseira, na pasta privada do app. */
class Config private constructor(val mac: String, val chave: ByteArray) {
    companion object {
        private fun arquivo(c: Context) = File(c.filesDir, "pulseira.txt")

        fun ler(c: Context): Config? = arquivo(c).takeIf { it.exists() }?.readText()?.let(::interpretar)

        fun interpretar(texto: String): Config? {
            val p = texto.trim().split(Regex("\\s+"))
            if (p.size != 2) return null
            val mac = p[0].uppercase()
            val hex = p[1].lowercase().removePrefix("0x")
            if (!Regex("([0-9A-F]{2}:){5}[0-9A-F]{2}").matches(mac) || !Regex("[0-9a-f]{32}").matches(hex)) return null
            return Config(mac, hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        }

        fun salvar(c: Context, mac: String, chave: String): Boolean {
            val texto = "${mac.trim()} ${chave.trim()}"
            if (interpretar(texto) == null) return false
            arquivo(c).writeText(texto)
            return true
        }
    }
}
