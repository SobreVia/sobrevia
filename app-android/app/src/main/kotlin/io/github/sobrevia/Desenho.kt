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
    private const val L = Mostrador.LARGURA.toFloat()
    private const val A = Mostrador.ALTURA.toFloat()

    private fun cores(q: Quadro) = if (q.radar) intArrayOf(PRETO, VERMELHO, BRANCO, 0x808080)
        else intArrayOf(PRETO, AMARELO, BRANCO, 0x806107)

    fun imagem(q: Quadro): Bitmap {
        val bmp = Bitmap.createBitmap(Mostrador.LARGURA, Mostrador.ALTURA, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Na hora de virar a tela inverte: fundo amarelo, seta preta.
        c.drawColor(opaca(if (q.agora) AMARELO else PRETO))
        if (q.radar) radar(c, q) else {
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

    private fun radar(c: Canvas, q: Quadro) {
        texto(c, "RADAR", 34f, 40f, opaca(BRANCO))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = opaca(VERMELHO); c.drawCircle(L / 2, 108f, 61f, p)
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
            Manobra.DESCONHECIDA -> texto(c, "?", 172f, 200f, cor)
        }
    }
}
