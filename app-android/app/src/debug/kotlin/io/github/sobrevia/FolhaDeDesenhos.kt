package io.github.sobrevia

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.widget.ImageView
import java.io.File

/** Todos os desenhos lado a lado, para conferir sem a pulseira. */
class FolhaDeDesenhos : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val q = Manobra.entries.mapIndexed { i, m -> Quadro(m, listOf(1200, 200, 250, 90, 3400, 300, 100, 60, 800, 12000)[i]) } +
            Quadro(Manobra.ESQUERDA, 20) + Quadro(Manobra.DIREITA, 72_000) + Quadro(Manobra.FRENTE, 300, true, 60) + Quadro(Manobra.PERIGO, 200) + Quadro(Manobra.FRENTE, 900, true, tipo = Tipo.POLICIA) + Quadro(Manobra.FRENTE, 1100, true, tipo = Tipo.PEDAGIO) +
            listOf(20, 30, 40, 50, 60, 70, 80, 90, 100, 110, 120, null).mapIndexed { i, l -> Quadro(Manobra.FRENTE, 100 * (i + 1), true, l, excesso = i % 3 == 2) }
        val folha = Bitmap.createBitmap(6 * 136, 5 * 304, Bitmap.Config.ARGB_8888)
        Canvas(folha).run {
            drawColor(0xFF666666.toInt())
            q.forEachIndexed { i, x -> drawBitmap(Desenho.imagem(x, i * 100 / 27), i % 6 * 136f + 5, i / 6 * 304f + 5, null) }
        }
        Canvas(folha).drawBitmap(Desenho.imagemRelogio(19, 45, 100, 128), 5 * 136f + 5, 4 * 304f + 5, null)
        File(filesDir, "folha.png").outputStream().use { folha.compress(Bitmap.CompressFormat.PNG, 100, it) }
        setContentView(ImageView(this).apply { setImageBitmap(folha) })
    }
}
