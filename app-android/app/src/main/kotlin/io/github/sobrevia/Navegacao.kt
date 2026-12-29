package io.github.sobrevia

enum class Manobra(val seta: String) {
    ESQUERDA("←"), DIREITA("→"), LEVE_ESQUERDA("↖"), LEVE_DIREITA("↗"),
    FRENTE("↑"), RETORNO("↓"), ROTATORIA("O"), DESTINO("*"), PERIGO("!"), DESCONHECIDA("?")
}

data class Passo(
    val distancia: String,
    val metros: Int?,
    val manobra: Manobra,
    val instrucao: String,
    val rua: String,
    val chegada: String,
) {
    /** Duas linhas, como devem aparecer na pulseira. */
    fun texto() = "${manobra.seta} $distancia".trim() + "\n" + rua.ifBlank { instrucao }
}

/** Le os campos da notificacao do Google Maps em pt-BR (ver capturas/). */
object ParserMaps {
    private val medida = Regex("""^(\d+(?:[.,]\d+)?)\s*(km|m)$""", RegexOption.IGNORE_CASE)
    private val hora = Regex("""\b\d{1,2}:\d{2}\b""")

    fun ler(titulo: String?, subTexto: String?, distancia: String?, rua: String?): Passo? {
        val partes = limpar(titulo).split("·", limit = 2).map { it.trim() }
        val dist = limpar(distancia).takeIf { metros(it) != null }
            ?: partes[0].takeIf { metros(it) != null } ?: ""
        val instrucao = if (partes.size == 2) partes[1] else partes[0].takeIf { metros(it) == null } ?: ""
        if (dist.isEmpty() && instrucao.isEmpty()) return null
        return Passo(dist, metros(dist), manobra(instrucao), instrucao, limpar(rua),
            hora.find(limpar(subTexto))?.value ?: "")
    }

    fun metros(texto: String): Int? {
        val m = medida.find(texto) ?: return null
        val km = m.groupValues[2].equals("km", ignoreCase = true)
        val n = m.groupValues[1]
        // pt-BR: virgula e decimal; "1.200 m" usa ponto de milhar.
        val valor = (if (!km && '.' in n) n.replace(".", "") else n.replace(',', '.')).toDoubleOrNull()
        return valor?.let { Math.round(if (km) it * 1000 else it).toInt() }
    }

    fun manobra(instrucao: String): Manobra {
        val t = instrucao.lowercase()
        fun tem(vararg p: String) = p.any { it in t }
        val esquerda = "à esquerda" in t
        val direita = "à direita" in t
        val leve = tem("levemente", "leve ", "curva suave", "mantenha-se", "mantenha")
        return when {
            tem("acidente", "obras", "polícia", "policial", "blitz", "objeto na", "veículo parado", "interditad", "bloquead",
                "congestionamento", "lentidão", "buraco", "alagad", "perigo") &&
                !tem("vire", "siga", "continue", "curva", "saída", "pegue", "mantenha", "retorno") -> Manobra.PERIGO
            tem("destino", "você chegou") -> Manobra.DESTINO
            tem("rotatória") -> Manobra.ROTATORIA
            tem("retorno", "meia-volta", "em u") && !tem("em um") -> Manobra.RETORNO
            esquerda && direita -> Manobra.DESCONHECIDA
            esquerda -> if (leve) Manobra.LEVE_ESQUERDA else Manobra.ESQUERDA
            direita -> if (leve) Manobra.LEVE_DIREITA else Manobra.DIREITA
            tem("siga", "continue", "em frente") -> Manobra.FRENTE
            else -> Manobra.DESCONHECIDA
        }
    }

    private fun limpar(s: String?) = s.orEmpty().replace('\u00A0', ' ').replace('\u202F', ' ').trim()
}
