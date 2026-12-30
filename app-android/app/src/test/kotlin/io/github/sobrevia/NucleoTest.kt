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

    @Test fun policiaPedagioEPerigo() {
        val r = Radares(sequenceOf("c"), sequenceOf("c", "1,-26.0,-48.0,policia", "2,-20.0,-48.0,pedagio"))
        assertEquals(Tipo.POLICIA, r.aFrente(-26.002, -48.0, 0f)!!.tipo)
        assertEquals(Tipo.PEDAGIO, r.aFrente(-20.002, -48.0, 0f)!!.tipo)
        val m = Decisor(Modo.AVISO).decidir(null, RadarAFrente(1, 200, null, Tipo.POLICIA), 0) as Acao.Mostrar
        assertEquals("POLÍCIA", m.titulo)
        assertEquals(Manobra.PERIGO, ParserMaps.manobra("Acidente à frente"))
        assertEquals(Manobra.DIREITA, ParserMaps.manobra("Vire à direita na R. das Obras Sociais"))
        val d = Decisor(Modo.AVISO)
        assertNotNull(d.decidir(null, RadarAFrente(1, 250, 60), 0))
        assertNull("vizinho igual nao repete", d.decidir(null, RadarAFrente(2, 245, 60), 0))
        assertNotNull("outro radar adiante", d.decidir(null, RadarAFrente(3, 590, 60), 0))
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
        assertEquals(Acao.Mostrar("RADAR 60", "300 m"), d.decidir(passo(800), RadarAFrente(1, 298, 60), 0))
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

    private val modelo get() = raiz("app-android/app/src/main/assets/modelo.bin").readBytes()

    @Test fun mostradorSoMudaOQueDeve() {
        val m = modelo
        val pontos = ByteArray(126 * 294) { i -> (m[0x120 + i / 126 * 32 + i % 126 / 4].toInt() shr (6 - 2 * (i % 126 % 4)) and 3).toByte() }
        val cores = intArrayOf(0, 0x005029, 0x00E676, 0x80F2BA)
        assertArrayEquals("refaz o modelo igual", m, Mostrador.montar(m, pontos, cores))
        val pecas = List(20) { n -> ByteArray(42 * 60) { if (it == n) 2 else 0 } }
        val novo = Mostrador.montar(m, pontos, cores, pecas)
        assertEquals(m.size, novo.size)
        assertArrayEquals("cabecalho", m.copyOfRange(22, 0x71), novo.copyOfRange(22, 0x71))
        assertArrayEquals("tabela de imagens", m.copyOfRange(0xA8, 0x25E0), novo.copyOfRange(0xA8, 0x25E0))
        // Parametros: percorre os campos e confere que os tamanhos fecham em 55 bytes.
        var o = 0x71; val campos = mutableListOf<Int>()
        while (o < 0xA8) { campos += novo[o].toInt(); o += if (novo[o].toInt() and 7 == 2) 2 + novo[o + 1] else 2 }
        assertEquals(0xA8, o); assertEquals(listOf(0x0A, 0x12, 0x2A, 0x58), campos)
        for (n in 0 until 20) {
            val k = 0x25E0 + n * 688
            assertEquals("424d64002a003c000b0002000300", novo.copyOfRange(k, k + 14).hex())
            assertEquals(2, novo[k + 28 + n / 4].toInt() shr (6 - 2 * (n % 4)) and 3)
        }
        assertEquals("0108" + "6c5c0000", Mostrador.pacoteInicio(novo).hex().take(12))
    }

    /** Le o arquivo como a pulseira le: indice, secoes, tabela e imagens precisam fechar. */
    @Test fun bateriaEBatimentosNoFormatoDaPulseira() {
        fun varint(b: ByteArray, i: Int): Pair<Int, Int> { var o = i; var r = 0; var s = 0
            while (true) { val c = b[o++].toInt(); r = r or ((c and 127) shl s); s += 7; if (c >= 0) return r to o } }
        fun ler(b: ByteArray): List<Pair<Int, Any>> { var i = 0; val l = mutableListOf<Pair<Int, Any>>()
            while (i < b.size) { val (k, a) = varint(b, i); val (v, d) = varint(b, a)
                if (k and 7 == 2) { l += (k shr 3) to b.copyOfRange(d, d + v); i = d + v } else { l += (k shr 3) to v; i = d } }
            return l }
        fun sub(b: Any, n: Int) = ler(b as ByteArray).first { it.first == n }.second
        fun nums(b: Any) = ler(b as ByteArray).map { it.second as Int }
        fun u32(b: ByteArray, o: Int) = (0..3).sumOf { (b[o + it].toInt() and 255) shl (8 * it) }
        val m = File("src/main/assets/modelo.bin").readBytes()
        val extras = List(10) { Mostrador.Imagem(12, 20, ByteArray(240), intArrayOf(1, 2)) } +
            List(9) { Mostrador.Imagem(24, 14, ByteArray(336), intArrayOf(1, 2)) } + Mostrador.Imagem(24, 20, ByteArray(480), intArrayOf(1, 2))
        for (relogio in listOf(false, true)) {
            val b = Mostrador.montar(m, ByteArray(126 * 294), IntArray(4), List(20) { ByteArray(42 * 60) }, relogio, extras)
            val indice = ler(b.copyOfRange(0x57, 0x57 + u32(b, 0x53)))
            assertEquals(if (relogio) listOf(1, 2, 3, 4, 9) else listOf(1, 2, 3, 9), indice.map { it.first })
            val (corpo, imagens) = nums(indice[0].second)
            val inicio = 0x57 + u32(b, 0x53)
            val secoes = indice.drop(1).associate { (n, v) -> val (o, t) = nums(v); assertTrue(t <= u32(b, 0x4F)); n to b.copyOfRange(inicio + o, inicio + o + t) }
            assertEquals(corpo, secoes.values.sumOf { it.size })
            assertEquals(listOf(60, 3, 96, 23, 0x44, 0, 0, 22, 10), nums(sub(sub(secoes[9]!!, 1), 1)))
            assertEquals(listOf(99, 6, 32, 9), nums(sub(secoes[9]!!, 2)))
            if (relogio) { val pulso = sub(secoes[4]!!, 4)
                assertEquals(listOf(21, 3, 57, 23, 0x42, 0, 0, 22, 10), nums(sub(pulso, 1))); assertEquals(41, sub(pulso, 3)) }
            assertEquals(42, imagens)
            var fim = inicio + corpo + 4 * imagens
            for (n in 0 until imagens) { // uma imagem termina onde a outra comeca
                val o = inicio + corpo + 4 * imagens + u32(b, inicio + corpo + 4 * n)
                assertEquals(fim, o); assertEquals("424d6400", b.copyOfRange(o, o + 4).hex())
                val h = u32(b, o + 6) and 0xFFFF; val linha = u32(b, o + 8) and 0xFFFF; val cores = u32(b, o + 12) and 0xFFFF
                fim = o + 16 + 4 * cores + h * linha
            }
            assertEquals(b.size, fim)
            assertEquals(Mostrador.crc(b.copyOfRange(22, b.size)), u32(b, 18))
        }
    }

    @Test fun relogioViraDistancia() {
        fun r(m: Int) = Quadro(Manobra.DIREITA, m).relogio()
        assertEquals(Comando.Relogio(11, 35), r(352))
        assertEquals(Comando.Relogio(11, 0), r(0))
        assertEquals(Comando.Relogio(11, 59), r(594))
        assertEquals(Comando.Relogio(22, 1), r(600))
        assertEquals(Comando.Relogio(22, 59), r(59_499))
        assertNull(r(60_000))
    }

    @Test fun viagemUsaPoucasImagensEManteAcesa() {
        val p = PainelVivo()
        val tudo = (0..60).map { s -> s to p.decidir(passo(1200 - s * 20), null, 100_000L + s * 1000, 20f) }
        assertEquals("siga e curva", 2, tudo.sumOf { (_, c) -> c.count { it is Comando.Imagem } })
        val luz = tudo.filter { (_, c) -> c.any { it is Comando.Imagem || it is Comando.Acender } }.map { it.first }
        assertTrue("$luz", luz.first() == 0 && luz.zipWithNext().all { (a, b) -> b - a <= 10 } && luz.last() >= 51)
        val horas = tudo.filter { (_, c) -> c.any { it is Comando.Relogio } }.map { it.first }.filter { it > 35 }
        assertTrue("metros ao vivo $horas", horas.zipWithNext().all { (a, b) -> b - a in 1..3 } && horas.last() >= 57)
        val toques = tudo.filter { (s, c) -> s >= 44 && c.any { it is Comando.Acender } }
        assertTrue("numero novo antes de cada toque", toques.size >= 5 && toques.all { (_, c) -> c.first() is Comando.Relogio && c.last() is Comando.Acender })
        assertTrue("imagem ja nasce com o numero", tudo[0].second.first() is Comando.Relogio && tudo[0].second.last() is Comando.Imagem)
        // Mesma manobra em outra rua: so numeros e luz.
        val c = p.decidir(passo(250, "R. B"), null, 170_000, 0f)
        assertTrue(c.none { it is Comando.Imagem } && c.any { it is Comando.Acender })
        // Reta longa: apaga. "Sempre acesa": segura.
        val q = PainelVivo()
        q.decidir(passo(9000), null, 100_000, 25f)
        assertTrue((1..30).none { s -> q.decidir(passo(9000 - s * 25), null, 100_000L + s * 1000, 25f).any { it is Comando.Acender } })
        q.sempreAcesa = true
        assertTrue(q.decidir(passo(8200), null, 131_000, 25f).any { it is Comando.Acender })
        // Parado ha mais de um minuto: deixa apagar.
        val z = PainelVivo()
        z.decidir(passo(200), null, 100_000)
        assertTrue(z.decidir(passo(200), null, 110_000).any { it is Comando.Acender })
        assertTrue(z.decidir(passo(200), null, 165_000).none { it is Comando.Acender })
    }

    @Test fun fimDaViagemVoltaAoRelogio() {
        val p = PainelVivo()
        assertTrue("sem viagem, nao mexe", p.decidir(null, null, 100_000).isEmpty())
        p.decidir(passo(200), null, 101_000)
        assertTrue("espera um pouco", p.decidir(null, null, 120_000).isEmpty())
        assertEquals(listOf(Comando.Encerrar), p.decidir(null, null, 132_000))
        assertTrue("uma vez so", p.decidir(null, null, 170_000).isEmpty())
        val pecas = List(20) { ByteArray(42 * 60) }
        val r = Mostrador.montar(modelo, ByteArray(126 * 294), IntArray(4), pecas, relogio = true)
        assertEquals("0a14" + "0a080815102218" + "0b200a", r.copyOfRange(0x71, 0x7D).hex())
        assertArrayEquals(modelo.copyOfRange(0xA8, 0x100), r.copyOfRange(0xA8, 0x100))
    }

    @Test fun radarNoPainelVivo() {
        val p = PainelVivo()
        fun img(c: List<Comando>) = c.filterIsInstance<Comando.Imagem>().singleOrNull()?.quadro
        assertFalse(img(p.decidir(passo(3000), RadarAFrente(1, 700, 80), 0, 22f))!!.excesso)
        assertTrue(img(p.decidir(passo(2980), RadarAFrente(1, 680, 80), 1000, 25f))!!.excesso)
        assertNull("nao fica trocando", img(p.decidir(passo(2960), RadarAFrente(1, 660, 80), 2000, 20f)))
        assertFalse("depois do radar volta a rota", img(p.decidir(passo(2200), null, 9000, 20f))!!.radar)
        assertFalse("na hora de virar, a curva", img(PainelVivo().decidir(passo(60), RadarAFrente(1, 50, 60), 0, 16f))!!.radar)
        val r = Radares(sequenceOf("c", "7,-26.0000,-48.0000,100,", "8,-20.0,-48.0,5,"))
        val sul = -26.0 - 900 / Radares.METROS_GRAU
        assertNull("devagar avisa mais perto", r.aFrente(sul, -48.0, 0f, 12f))
        assertEquals("rapido avisa antes", 100, r.aFrente(sul, -48.0, 0f, 30f)!!.limite)
        assertNull("limite absurdo", r.aFrente(-20.001, -48.0, 0f)!!.limite)
    }

    @Test fun mostradorRecusaOutrosArquivos() {
        assertThrows(IllegalArgumentException::class.java) { Mostrador.pacoteInicio(ByteArray(500)) }
        assertThrows(IllegalArgumentException::class.java) { Mostrador.pacoteInicio("HMDX".toByteArray() + ByteArray(500) { 1 }) }
    }

    @Test fun config() {
        assertNotNull(Config.interpretar("aa:bb:cc:dd:ee:ff 0x" + "ab".repeat(16)))
        assertNull(Config.interpretar("aa:bb:cc:dd:ee:ff 1234"))
        assertNull(Config.interpretar(""))
    }

    private fun assertEquals(esperado: Int, real: Int, folga: Int) = assertTrue("$real", kotlin.math.abs(esperado - real) <= folga)
}
