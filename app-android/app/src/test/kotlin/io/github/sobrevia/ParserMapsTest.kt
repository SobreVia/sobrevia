package io.github.sobrevia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParserMapsTest {
    @Test fun capturaRealDoS23() {
        val p = ParserMaps.ler("80 m · Vire à esquerda na R. Exemplo", "Chegada: 03:54", "80 m", "R. Exemplo")!!
        assertEquals(80, p.metros)
        assertEquals(Manobra.ESQUERDA, p.manobra)
        assertEquals("03:54", p.chegada)
        assertEquals("← 80 m\nR. Exemplo", p.texto())
    }

    @Test fun semExtrasDaSamsung() {
        val p = ParserMaps.ler("1,2\u00A0km · Vire à direita na Av. Exemplo", null, null, null)!!
        assertEquals(1200, p.metros)
        assertEquals("→ 1,2 km\nVire à direita na Av. Exemplo", p.texto())
    }

    @Test fun distancias() {
        assertEquals(1200, ParserMaps.metros("1.200 m"))
        assertEquals(12000, ParserMaps.metros("12 km"))
        assertNull(ParserMaps.metros("60 km/h"))
    }

    @Test fun manobras() {
        mapOf(
            "Na rotatória, pegue a 2ª saída à direita" to Manobra.ROTATORIA,
            "Mantenha-se à esquerda" to Manobra.LEVE_ESQUERDA,
            "Faça um retorno na Av. Exemplo" to Manobra.RETORNO,
            "Seu destino está à direita" to Manobra.DESTINO,
            "Continue na R. Direita" to Manobra.FRENTE,
            "Texto novo" to Manobra.DESCONHECIDA,
        ).forEach { (texto, esperado) -> assertEquals(texto, esperado, ParserMaps.manobra(texto)) }
    }

    @Test fun vazio() = assertNull(ParserMaps.ler(null, null, null, null))
}
