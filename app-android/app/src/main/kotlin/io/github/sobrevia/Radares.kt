package io.github.sobrevia

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class Tipo(val titulo: String, val lateral: Double) {
    RADAR("RADAR", 60.0), POLICIA("POLÍCIA", 100.0), PEDAGIO("PEDÁGIO", 80.0)
}

/** Radares, policia rodoviaria e pedagios do OpenStreetMap, guardados no app: funciona sem internet. O sentido raramente e informado: pode avisar um da pista contraria. */
class Radares(linhas: Sequence<String>, alertas: Sequence<String> = emptySequence()) {
    private class Ponto(val id: Long, val lat: Double, val lon: Double, val limite: Int?, val tipo: Tipo)

    private val pontos = (ler(linhas) + ler(alertas)).sortedBy { it.lat }.toList()

    private fun ler(linhas: Sequence<String>) = linhas.drop(1).mapNotNull { l ->
        val c = l.split(',')
        if (c.size < 4) return@mapNotNull null
        Ponto(c[0].toLongOrNull() ?: return@mapNotNull null, c[1].toDoubleOrNull() ?: return@mapNotNull null,
            c[2].toDoubleOrNull() ?: return@mapNotNull null, c[3].toIntOrNull()?.takeIf { it in 20..120 },
            Tipo.entries.firstOrNull { it.name.equals(c[3], ignoreCase = true) } ?: Tipo.RADAR)
    }

    val total get() = pontos.size

    /** O mais proximo a frente, quase na linha do movimento. [rumo] em graus a partir do norte. */
    fun aFrente(lat: Double, lon: Double, rumo: Float, velocidade: Float = 0f): RadarAFrente? {
        val alcance = (velocidade * ANTECEDENCIA_S).toDouble().coerceIn(ALCANCE, ALCANCE_MAX)
        val margem = alcance / METROS_GRAU
        var i = pontos.binarySearchBy(lat - margem) { it.lat }.let { if (it < 0) -it - 1 else it }
        var melhor: RadarAFrente? = null
        while (i < pontos.size && pontos[i].lat <= lat + margem) {
            val p = pontos[i++]
            val y = (p.lat - lat) * METROS_GRAU
            val x = (p.lon - lon) * METROS_GRAU * cos(Math.toRadians(lat))
            val d = hypot(x, y)
            if (d > alcance || d >= (melhor?.metros ?: Int.MAX_VALUE)) continue
            val desvio = abs((Math.toDegrees(atan2(x, y)) - rumo + 540) % 360 - 180)
            if (desvio < 40 && d * sin(Math.toRadians(desvio)) < p.tipo.lateral) melhor = RadarAFrente(p.id, d.toInt(), p.limite, p.tipo)
        }
        return melhor
    }

    companion object {
        /** Avisa uns 30 s antes: 600 m na cidade, ate 1200 m na estrada. */
        const val ANTECEDENCIA_S = 32f
        const val ALCANCE = 600.0
        const val ALCANCE_MAX = 1200.0
        const val METROS_GRAU = 111_195.0
    }
}
