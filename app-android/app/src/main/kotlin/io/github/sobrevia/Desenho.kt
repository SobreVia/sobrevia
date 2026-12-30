package io.github.sobrevia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** Desenha a tela da pulseira: distancia em cima e a seta enorme. */
object Desenho {
    private const val PRETO = 0x000000
    private const val AMARELO = 0xFFC20E
    private const val BRANCO = 0xFFFFFF
    private const val VERMELHO = 0xE3000F
    private const val AZUL = 0x1E6BFF
    private const val L = Mostrador.LARGURA.toFloat()

    private fun cores(q: Quadro) = if (q.radar && q.tipo == Tipo.POLICIA) intArrayOf(PRETO, AZUL, BRANCO, 0x808080)
        else if (q.radar && q.tipo == Tipo.RADAR) intArrayOf(PRETO, VERMELHO, BRANCO, 0x808080)
        else intArrayOf(PRETO, AMARELO, BRANCO, 0x806107)

    /** Fundo: em cima ficam os espacos da bateria e da distancia, que a pulseira preenche. */
    private fun fundo(q: Quadro): Bitmap {
        val bmp = Bitmap.createBitmap(Mostrador.LARGURA, Mostrador.ALTURA, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(opaca(if (q.excesso) VERMELHO else PRETO))
        if (q.metros != null && !q.vivo) texto(c, "${q.metros / 1000} km", 80f, 60f, opaca(BRANCO))
        if (q.radar) radar(c, q) else if (q.siga) {
            c.save(); c.translate(L * 0.25f, 97f); c.scale(0.5f, 0.5f)
            manobra(c, Manobra.FRENTE, opaca(BRANCO)); c.restore()
            c.save(); c.translate(L * 0.24f, 194f); c.scale(0.52f, 0.52f)
            manobra(c, q.manobra, opaca(AMARELO)); c.restore()
        } else {
            c.save(); c.translate(0f, 109f)
            manobra(c, q.manobra, opaca(AMARELO)); c.restore()
        }
        return bmp
    }

    private fun peca(t: String, base: Float, tamanho: Float): Bitmap {
        val bmp = Bitmap.createBitmap(Mostrador.PECA_L, Mostrador.PECA_A, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = tamanho
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        val w = p.measureText(t)
        if (w > Mostrador.PECA_L - 1) p.textSize = tamanho * (Mostrador.PECA_L - 1) / w
        Canvas(bmp).drawText(t, Mostrador.PECA_L / 2f, base, p)
        return bmp
    }

    /** Na ordem de Mostrador.POSICOES. */
    private val pecas by lazy {
        listOf("", "1", "2", "3", "4", "5", "0").map { peca(it, 57f, 80f) } + peca("km", 57f, 40f) +
            peca("m", 56f, 32f) + peca("", 0f, 1f) + (0..9).map { peca("$it", 57f, 80f) }
    }
    private val pontosPecas by lazy {
        pecas.map { b ->
            val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
            ByteArray(px.size) { val a = Color.alpha(px[it]); if (a > 170) 2 else if (a > 80) 1 else 0 }
        }
    }

    private const val CORACAO_L = 17
    private fun pequena(l: Int, a: Int, cor1: Int, cor2: Int, desenhar: (Canvas, Paint) -> Unit): Mostrador.Imagem {
        val bmp = Bitmap.createBitmap(l, a, Bitmap.Config.ARGB_8888)
        desenhar(Canvas(bmp), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 25f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        })
        val px = IntArray(l * a).also { bmp.getPixels(it, 0, l, 0, 0, l, a) }
        // Verde no desenho marca o enchimento da bateria; o resto vai pela transparencia.
        return Mostrador.Imagem(l, a, ByteArray(px.size) {
            val p = px[it]; val alfa = Color.alpha(p)
            when { alfa < 80 -> 0; Color.red(p) < 80 || alfa < 170 -> 1; else -> 2 }
        }, intArrayOf(cor1, cor2))
    }

    /** Algarismos pequenos, carga da bateria (9 niveis) e o traco de "sem leitura". */
    private val extras by lazy {
        (0..9).map { n -> pequena(Mostrador.DIGITO_L, Mostrador.DIGITO_A, 0x808080, BRANCO) { c, p ->
            c.drawText("$n", Mostrador.DIGITO_L / 2f, 19f, p) } } +
        (1..Mostrador.ICONES).map { n -> pequena(Mostrador.ICONE_L, Mostrador.ICONE_A, if (n <= 2) VERMELHO else 0x2ECC71, BRANCO) { c, p ->
            p.isAntiAlias = false
            c.drawRect(0f, 0f, 21f, 14f, p); c.drawRect(21f, 4f, 24f, 10f, p)
            p.color = Color.TRANSPARENT; p.blendMode = android.graphics.BlendMode.SRC; c.drawRect(2f, 2f, 19f, 12f, p)
            p.color = Color.GREEN; c.drawRect(3f, 3f, 3f + 15f * n / Mostrador.ICONES, 11f, p) } } +
        pequena(24, Mostrador.DIGITO_A, 0x808080, BRANCO) { c, p -> c.drawRect(2f, 9f, 10f, 12f, p); c.drawRect(14f, 9f, 22f, 12f, p) }
    }
    private val extrasProntos by lazy { extras.map { i ->
        Bitmap.createBitmap(IntArray(i.pontos.size) { val n = i.pontos[it].toInt(); if (n == 0) 0 else opaca(i.cores[n - 1]) }, i.l, i.a, Bitmap.Config.ARGB_8888)
    } }

    private fun Canvas.porBateria(nivel: Int?) {
        if (nivel == null) return
        val t = "$nivel"
        t.forEachIndexed { i, d -> drawBitmap(extrasProntos[d - '0'], (Mostrador.X_BATERIA + (3 - t.length + i) * Mostrador.DIGITO_L).toFloat(), Mostrador.Y_TOPO.toFloat(), null) }
        val n = (nivel * Mostrador.ICONES / 100).coerceIn(0, Mostrador.ICONES - 1)
        drawBitmap(extrasProntos[10 + n], Mostrador.X_ICONE.toFloat(), Mostrador.Y_TOPO + 3f, null)
    }

    /** Como vai aparecer na pulseira, com a distancia. */
    fun imagem(q: Quadro, bateria: Int? = null): Bitmap = fundo(q).also { bmp ->
        Canvas(bmp).porBateria(bateria)
        val r = q.relogio() ?: return@also
        Canvas(bmp).run {
            fun por(n: Int, x: Int, y: Int) = drawBitmap(pecas[n - 1], x.toFloat(), y.toFloat(), null)
            por(6 + r.hora / 10, Mostrador.X_FINAL, Mostrador.Y_DISTANCIA); por(8 + r.hora % 10, Mostrador.X_FINAL, Mostrador.Y_UNIDADE)
            por(1 + r.minuto / 10, 0, Mostrador.Y_DISTANCIA); por(11 + r.minuto % 10, Mostrador.PECA_L, Mostrador.Y_DISTANCIA)
        }
    }

    private fun fundoRelogio(): Bitmap {
        val bmp = Bitmap.createBitmap(Mostrador.LARGURA, Mostrador.ALTURA, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(opaca(PRETO))
        c.save(); c.translate(L * 0.35f, 184f); c.scale(0.3f, 0.3f)
        manobra(c, Manobra.DIREITA, opaca(AMARELO)); c.restore()
        texto(c, "SobreVia", 270f, 26f, opaca(AMARELO))
        // Coracao dos batimentos; o numero ao lado e da pulseira.
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = opaca(VERMELHO) }
        c.drawPath(Path().apply {
            val x = 2f; val y = Mostrador.Y_TOPO + 3f; val l = CORACAO_L.toFloat()
            moveTo(x + l / 2, y + 15f); lineTo(x, y + 6f); quadTo(x - 0.5f, y, x + l / 4, y); quadTo(x + l / 2, y, x + l / 2, y + 4f)
            quadTo(x + l / 2, y, x + l * 3 / 4, y); quadTo(x + l + 0.5f, y, x + l, y + 6f); close()
        }, p)
        return bmp
    }

    /** Relogio comum que fica na pulseira quando a viagem acaba. */
    fun relogio(modelo: ByteArray) = codificar(modelo, fundoRelogio(), intArrayOf(PRETO, AMARELO, VERMELHO, 0x806107), true)

    fun imagemRelogio(hora: Int, minuto: Int, bateria: Int? = null, pulso: Int? = null): Bitmap = fundoRelogio().also { bmp ->
        Canvas(bmp).porBateria(bateria)
        if (pulso == null) Canvas(bmp).drawBitmap(extrasProntos.last(), Mostrador.X_PULSO.toFloat(), Mostrador.Y_TOPO.toFloat(), null)
        else "$pulso".forEachIndexed { i, d -> Canvas(bmp).drawBitmap(extrasProntos[d - '0'], (Mostrador.X_PULSO + i * Mostrador.DIGITO_L).toFloat(), Mostrador.Y_TOPO.toFloat(), null) }
        Canvas(bmp).run {
            fun por(n: Int, x: Int, y: Int) = drawBitmap(pecas[10 + n], (Mostrador.X_RELOGIO + x).toFloat(), y.toFloat(), null)
            por(hora / 10, 0, Mostrador.Y_HORA); por(hora % 10, Mostrador.PECA_L, Mostrador.Y_HORA)
            por(minuto / 10, 0, Mostrador.Y_MINUTO); por(minuto % 10, Mostrador.PECA_L, Mostrador.Y_MINUTO)
        }
    }

    fun mostrador(modelo: ByteArray, q: Quadro) = codificar(modelo, fundo(q), cores(q), false)

    private fun codificar(modelo: ByteArray, bmp: Bitmap, cores: IntArray, relogio: Boolean): ByteArray {
        val px = IntArray(Mostrador.LARGURA * Mostrador.ALTURA)
        bmp.getPixels(px, 0, Mostrador.LARGURA, 0, 0, Mostrador.LARGURA, Mostrador.ALTURA)
        return Mostrador.montar(modelo, ByteArray(px.size) { proxima(px[it], cores) }, cores, pontosPecas, relogio, extras)
    }

    private fun proxima(p: Int, cores: IntArray): Byte = cores.indices.minByOrNull {
        val c = cores[it]
        val r = Color.red(p) - (c shr 16 and 255); val g = Color.green(p) - (c shr 8 and 255); val b = Color.blue(p) - (c and 255)
        r * r + g * g + b * b
    }!!.toByte()

    private fun opaca(c: Int) = c or (0xFF shl 24)

    private fun texto(c: Canvas, t: String, base: Float, maximo: Float, cor: Int, largura: Float = L - 4) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cor; textAlign = Paint.Align.CENTER; textSize = maximo
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        }
        val w = p.measureText(t)
        if (w > largura) p.textSize = maximo * largura / w
        c.drawText(t, L / 2, base, p)
    }

    private fun radar(c: Canvas, q: Quadro) {
        texto(c, q.tipo.titulo, 288f, 36f, opaca(BRANCO))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save(); c.translate(0f, 66f)
        when (q.tipo) {
            Tipo.RADAR -> { // acima do limite, o fundo ja e vermelho
                p.color = opaca(if (q.excesso) PRETO else VERMELHO); c.drawCircle(L / 2, 114f, 61f, p)
                p.color = opaca(BRANCO); c.drawCircle(L / 2, 114f, 46f, p)
                texto(c, q.limite?.toString() ?: "!", 137f, 66f, opaca(PRETO), 82f)
            }
            Tipo.POLICIA -> {
                p.color = opaca(AZUL)
                c.drawPath(Path().apply {
                    moveTo(L / 2, 46f); lineTo(118f, 64f); lineTo(118f, 108f)
                    quadTo(114f, 150f, L / 2, 172f); quadTo(12f, 150f, 8f, 108f); lineTo(8f, 64f); close()
                }, p)
                p.color = opaca(BRANCO)
                c.drawPath(Path().apply {
                    for (i in 0..9) {
                        val r = if (i % 2 == 0) 40.0 else 16.0
                        val a = Math.PI * i / 5
                        val x = (L / 2 + r * Math.sin(a)).toFloat(); val y = (108 - r * Math.cos(a)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }, p)
            }
            Tipo.PEDAGIO -> {
                p.color = opaca(AMARELO)
                c.drawPath(Path().apply { moveTo(L / 2, 46f); lineTo(125f, 109f); lineTo(L / 2, 172f); lineTo(1f, 109f); close() }, p)
                texto(c, "$", 135f, 74f, opaca(PRETO))
            }
        }
        c.restore()
    }

    private fun manobra(c: Canvas, m: Manobra, cor: Int) {
        val traco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cor; style = Paint.Style.STROKE; strokeWidth = 32f; strokeJoin = Paint.Join.ROUND
        }
        val cheio = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor }
        fun ponta(x: Float, y: Float, graus: Float, t: Float = 1f) {
            c.save(); c.translate(x, y); c.rotate(graus); c.scale(t, t)
            c.drawPath(Path().apply { moveTo(0f, -54f); lineTo(46f, 4f); lineTo(-46f, 4f); close() }, cheio)
            c.restore()
        }
        if (m == Manobra.ESQUERDA || m == Manobra.LEVE_ESQUERDA || m == Manobra.RETORNO) c.scale(-1f, 1f, L / 2, 0f)
        when (m) {
            Manobra.ESQUERDA, Manobra.DIREITA -> {
                c.drawPath(Path().apply { moveTo(26f, 184f); lineTo(26f, 90f); quadTo(26f, 58f, 58f, 58f); lineTo(72f, 58f) }, traco)
                ponta(70f, 58f, 90f)
            }
            Manobra.LEVE_ESQUERDA, Manobra.LEVE_DIREITA -> {
                c.drawPath(Path().apply { moveTo(34f, 184f); lineTo(34f, 118f); lineTo(82f, 62f) }, traco)
                ponta(80f, 64f, 40f)
            }
            Manobra.FRENTE -> {
                c.drawLine(L / 2, 184f, L / 2, 66f, traco)
                ponta(L / 2, 66f, 0f, 1.15f)
            }
            Manobra.RETORNO -> {
                traco.strokeWidth = 26f
                c.drawPath(Path().apply { moveTo(20f, 184f); lineTo(20f, 58f); arcTo(RectF(20f, 20f, 86f, 86f), 180f, 180f); lineTo(86f, 112f) }, traco)
                ponta(86f, 110f, 180f, 0.8f)
            }
            Manobra.ROTATORIA -> {
                traco.strokeWidth = 22f
                c.drawCircle(L / 2, 114f, 36f, traco)
                c.drawLine(L / 2, 148f, L / 2, 184f, traco)
                ponta(L / 2, 66f, 0f, 1f)
            }
            Manobra.DESTINO -> {
                c.drawPath(Path().apply {
                    addCircle(L / 2, 66f, 54f, Path.Direction.CW)
                    addCircle(L / 2, 66f, 22f, Path.Direction.CCW)
                }, cheio)
                c.drawPath(Path().apply { moveTo(20f, 98f); lineTo(106f, 98f); lineTo(L / 2, 184f); close() }, cheio)
            }
            Manobra.PERIGO -> {
                c.drawPath(Path().apply { moveTo(L / 2, 20f); lineTo(124f, 170f); lineTo(2f, 170f); close() }, cheio)
                texto(c, "!", 160f, 120f, opaca(PRETO))
            }
            Manobra.DESCONHECIDA -> texto(c, "?", 172f, 200f, cor)
        }
    }
}
