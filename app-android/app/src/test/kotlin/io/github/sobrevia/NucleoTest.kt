package io.github.sobrevia

import org.junit.Assert.*
import org.junit.Test
import java.io.File

private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
private fun passo(m: Int, rua: String = "R. A") = Passo("$m m", m, Manobra.DIREITA, "Vire", rua, "")

class NucleoTest {
    @Test fun protocoloIgualAoDaBancada() {
        assertEquals("0300000000004100000002", Protocolo.chamada("A").hex())
        assertEquals("fa000000000100" + "4100" + "4200" + "536f6272655669" + "6100", Protocolo.notificacao("A", "B").hex())
        val c = Protocolo.pedacos(ByteArray(40) { it.toByte() }, 0, 23)
        assertEquals(listOf(0x00, 0x40, 0x80), c.map { it[1].toInt() and 0xFF })
        assertEquals(0xC0, Protocolo.pedacos(byteArrayOf(1), 0, 23)[0][1].toInt() and 0xFF)
        // Vetor AES-128 do FIPS-197.
        val chave = ByteArray(16) { it.toByte() }
        val desafio = byteArrayOf(0x10, 2, 1) + ByteArray(16) { (it * 0x11).toByte() }
        assertEquals("030069c4e0d86a7b0430d8cdb78070b4c55a", Protocolo.responderDesafio(chave, desafio).hex())
    }

    @Test fun avisoSoNasFaixas() {
        val d = Decisor(Modo.AVISO)
        val envios = (900 downTo 10 step 10).filter { d.decidir(passo(it), null, 0) != null }
        assertEquals(listOf(900, 500, 300, 200, 100, 30), envios)
        assertNotNull("rua nova avisa", d.decidir(passo(800, "R. B"), null, 0))
        assertNotNull("longe avisa uma vez", d.decidir(passo(5000, "R. C"), null, 0))
        assertNull(d.decidir(passo(4900, "R. C"), null, 0))
        assertNotNull(d.decidir(passo(1000, "R. C"), null, 0))
    }

    @Test fun chamadaApagaEmRetaLonga() {
        val d = Decisor(Modo.CHAMADA)
        assertTrue(d.decidir(passo(300), null, 0) is Acao.Mostrar)
        assertNull("respeita o intervalo", d.decidir(passo(290), null, 500))
        assertTrue(d.decidir(passo(280), null, 2500) is Acao.Mostrar)
        assertEquals(Acao.Apagar, d.decidir(passo(4000, "R. B"), null, 5000))
        assertNull(d.decidir(passo(3900, "R. B"), null, 8000))
        assertTrue(d.decidir(passo(900, "R. B"), null, 9000) is Acao.Mostrar)
        assertEquals(Acao.Apagar, d.decidir(null, null, 9500))
    }

    @Test fun radarMaisPertoTemPrioridade() {
        val d = Decisor(Modo.AVISO)
        assertEquals(Acao.Mostrar("RADAR 60", "300 m", Quadro(Manobra.FRENTE, 298, true, 60)), d.decidir(passo(800), RadarAFrente(1, 298, 60), 0))
        assertEquals("→ 800 m", (d.decidir(passo(800), null, 1) as Acao.Mostrar).titulo)
        assertEquals("→ 200 m", (d.decidir(passo(200), RadarAFrente(1, 400, 60), 2) as Acao.Mostrar).titulo)
        assertEquals("RADAR", (d.decidir(null, RadarAFrente(2, 90, null), 3) as Acao.Mostrar).titulo)
    }

    @Test fun radarSoAFrente() {
        val r = Radares(sequenceOf("osm_id,lat,lon,limite_kmh,direcao", "7,-26.0000,-48.0000,60,"))
        val sul = -26.0 - 300 / Radares.METROS_GRAU
        assertEquals(RadarAFrente(7, 300, 60), r.aFrente(sul, -48.0, 0f)?.copy(metros = 300))
        assertEquals(300, r.aFrente(sul, -48.0, 359f)!!.metros, 1)
        assertNull("atras", r.aFrente(sul, -48.0, 180f))
        assertNull("rua paralela", r.aFrente(sul, -48.0 + 0.0012, 0f))
        assertNull("longe", r.aFrente(-26.01, -48.0, 0f))
    }

    @Test fun baseRealDeRadares() {
        val f = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "dados/radares_br.csv") }.first { it.exists() }
        assertEquals(10323, f.useLines { Radares(it).total })
    }

    private fun raiz(c: String) = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, c) }.first { it.exists() }

    @Test fun mostradorRefazOModeloIgual() {
        val m = raiz("app-android/app/src/main/assets/modelo.bin").readBytes()
        val pontos = ByteArray(126 * 294) { i -> (m[0x120 + i / 126 * 32 + i % 126 / 4].toInt() shr (6 - 2 * (i % 126 % 4)) and 3).toByte() }
        val cores = intArrayOf(0, 0x005029, 0x00E676, 0x80F2BA)
        assertArrayEquals(m, Mostrador.montar(m, pontos, cores, apagarRelogio = false))
        val novo = Mostrador.montar(m, pontos, cores)
        assertEquals(m.size, novo.size)
        assertArrayEquals("estrutura intacta", m.copyOfRange(22, 0x25E0), novo.copyOfRange(22, 0x25E0))
        assertEquals("0108" + "6c5c0000", Mostrador.pacoteInicio(novo).hex().take(12))
        assertEquals("390000ffffff", Mostrador.pacoteConfig(novo).hex().take(12))
    }

    @Test fun mostradorRecusaOutrosArquivos() {
        assertThrows(IllegalArgumentException::class.java) { Mostrador.pacoteInicio(ByteArray(500)) }
        assertThrows(IllegalArgumentException::class.java) { Mostrador.pacoteInicio("HMDX".toByteArray() + ByteArray(500) { 1 }) }
    }

    @Test fun quadro() {
        assertEquals("480", Quadro(Manobra.DIREITA, 482).numero())
        assertEquals("1,2 km", Quadro(Manobra.DIREITA, 1250).run { numero() + " " + unidade() })
        assertEquals("12", Quadro(Manobra.DIREITA, 12300).numero())
        assertTrue(Quadro(Manobra.DIREITA, 30).agora)
        assertFalse(Quadro(Manobra.DIREITA, 30, radar = true).agora)
    }

    @Test fun config() {
        assertNotNull(Config.interpretar("aa:bb:cc:dd:ee:ff 0x" + "ab".repeat(16)))
        assertNull(Config.interpretar("aa:bb:cc:dd:ee:ff 1234"))
        assertNull(Config.interpretar(""))
    }

    private fun assertEquals(esperado: Int, real: Int, folga: Int) = assertTrue("$real", kotlin.math.abs(esperado - real) <= folga)
}
