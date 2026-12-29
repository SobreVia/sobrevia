package io.github.sobrevia

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Radares do OpenStreetMap. O sentido raramente e informado: pode avisar um da pista contraria. */
class Radares(linhas: Sequence<String>) {
    private class Ponto(val id: Long, val lat: Double, val lon: Double, val limite: Int?)

    private val pontos = linhas.drop(1).mapNotNull { l ->
        val c = l.split(',')
        if (c.size < 4) return@mapNotNull null
        Ponto(c[0].toLongOrNull() ?: return@mapNotNull null, c[1].toDoubleOrNull() ?: return@mapNotNull null,
            c[2].toDoubleOrNull() ?: return@mapNotNull null, c[3].toIntOrNull())
    }.sortedBy { it.lat }.toList()

    val total get() = pontos.size

    /** O mais proximo a frente, quase na linha do movimento. [rumo] em graus a partir do norte. */
    fun aFrente(lat: Double, lon: Double, rumo: Float): RadarAFrente? {
        val margem = ALCANCE / METROS_GRAU
        var i = pontos.binarySearchBy(lat - margem) { it.lat }.let { if (it < 0) -it - 1 else it }
        var melhor: RadarAFrente? = null
        while (i < pontos.size && pontos[i].lat <= lat + margem) {
            val p = pontos[i++]
            val y = (p.lat - lat) * METROS_GRAU
            val x = (p.lon - lon) * METROS_GRAU * cos(Math.toRadians(lat))
            val d = hypot(x, y)
            if (d > ALCANCE || d >= (melhor?.metros ?: Int.MAX_VALUE)) continue
            val desvio = abs((Math.toDegrees(atan2(x, y)) - rumo + 540) % 360 - 180)
            if (desvio < 40 && d * sin(Math.toRadians(desvio)) < LATERAL) melhor = RadarAFrente(p.id, d.toInt(), p.limite)
        }
        return melhor
    }

    companion object {
        const val ALCANCE = 600.0
        const val LATERAL = 60.0
        const val METROS_GRAU = 111_195.0
    }
}
