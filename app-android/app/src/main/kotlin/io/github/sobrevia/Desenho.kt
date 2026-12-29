package io.github.sobrevia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/** Desenha a tela cheia da pulseira: seta enorme e distancia embaixo. */
object Desenho {
    private const val PRETO = 0x000000
    private const val AMARELO = 0xFFC20E
    private const val BRANCO = 0xFFFFFF
    private const val VERMELHO = 0xE3000F
    private const val AZUL = 0x1E6BFF
    private const val L = Mostrador.LARGURA.toFloat()
    private const val A = Mostrador.ALTURA.toFloat()

    private fun cores(q: Quadro) = if (q.radar && q.tipo == Tipo.POLICIA) intArrayOf(PRETO, AZUL, BRANCO, 0x808080)
        else if (q.radar && q.tipo == Tipo.RADAR) intArrayOf(PRETO, VERMELHO, BRANCO, 0x808080)
        else intArrayOf(PRETO, AMARELO, BRANCO, 0x806107)

    fun imagem(q: Quadro): Bitmap {
        val bmp = Bitmap.createBitmap(Mostrador.LARGURA, Mostrador.ALTURA, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Na hora de virar a tela inverte: fundo amarelo, seta preta.
        c.drawColor(opaca(if (q.agora) AMARELO else if (q.excesso) VERMELHO else PRETO))
        if (q.radar) radar(c, q) else if (q.siga) siga(c, q) else {
            c.save()
            if (q.agora) c.translate(0f, 52f)
            manobra(c, q.manobra, opaca(if (q.agora) PRETO else AMARELO))
            c.restore()
            if (!q.agora) distancia(c, q, 256f)
        }
        return bmp
    }

    fun mostrador(modelo: ByteArray, q: Quadro): ByteArray {
        val bmp = imagem(q)
        val px = IntArray(Mostrador.LARGURA * Mostrador.ALTURA)
        bmp.getPixels(px, 0, Mostrador.LARGURA, 0, 0, Mostrador.LARGURA, Mostrador.ALTURA)
        val cores = cores(q)
        return Mostrador.montar(modelo, ByteArray(px.size) { proxima(px[it], cores) }, cores)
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

    private fun distancia(c: Canvas, q: Quadro, base: Float) {
        texto(c, q.numero(), base, 82f, opaca(BRANCO))
        texto(c, q.unidade(), base + 32, 34f, opaca(BRANCO))
    }

    private fun siga(c: Canvas, q: Quadro) {
        c.save()
        c.translate(L * 0.06f, 0f); c.scale(0.88f, 0.88f)
        manobra(c, Manobra.FRENTE, opaca(BRANCO))
        c.restore()
        texto(c, "${q.numero()} ${q.unidade()}", 212f, 50f, opaca(BRANCO))
        c.save()
        c.translate(L * 0.3f, 221f); c.scale(0.4f, 0.38f)
        manobra(c, q.manobra, opaca(AMARELO))
        c.restore()
    }

    private fun radar(c: Canvas, q: Quadro) {
        if (q.tipo != Tipo.RADAR) {
            texto(c, q.tipo.titulo, 34f, 40f, opaca(BRANCO))
            val policia = q.tipo == Tipo.POLICIA
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = opaca(if (policia) AZUL else AMARELO) }
            c.drawPath(Path().apply {
                if (policia) { // escudo
                    moveTo(L / 2, 46f); lineTo(118f, 64f); lineTo(118f, 108f)
                    quadTo(114f, 150f, L / 2, 172f); quadTo(12f, 150f, 8f, 108f); lineTo(8f, 64f)
                } else { moveTo(L / 2, 46f); lineTo(125f, 109f); lineTo(L / 2, 172f); lineTo(1f, 109f) }
                close()
            }, p)
            if (policia) c.drawPath(Path().apply {
                for (i in 0..9) {
                    val r = if (i % 2 == 0) 40.0 else 16.0
                    val a = Math.PI * i / 5
                    val x = (L / 2 + r * Math.sin(a)).toFloat(); val y = (108 - r * Math.cos(a)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }, p.apply { color = opaca(BRANCO) })
            else texto(c, "$", 135f, 74f, opaca(PRETO))
            return distancia(c, q, 256f)
        }
        // Acima do limite: fundo vermelho.
        texto(c, "RADAR", 34f, 40f, opaca(BRANCO))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = opaca(if (q.excesso) PRETO else VERMELHO); c.drawCircle(L / 2, 108f, 61f, p)
        p.color = opaca(BRANCO); c.drawCircle(L / 2, 108f, 46f, p)
        texto(c, q.limite?.toString() ?: "!", 131f, 66f, opaca(PRETO), 82f)
        distancia(c, q, 256f)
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
                texto(c, "!", 160f, 120f, opaca(if (cor == opaca(PRETO)) AMARELO else PRETO))
            }
            Manobra.DESCONHECIDA -> texto(c, "?", 172f, 200f, cor)
        }
    }
}
