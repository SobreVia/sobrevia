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
        val q = Manobra.entries.mapIndexed { i, m -> Quadro(m, listOf(500, 200, 1200, 90, 3400, 300, 100, 60, 12000)[i]) } +
            Quadro(Manobra.ESQUERDA, 20) + Quadro(Manobra.FRENTE, 300, true, 60) + Quadro(Manobra.FRENTE, 500, true, 110)
        val folha = Bitmap.createBitmap(6 * 136, 2 * 304, Bitmap.Config.ARGB_8888)
        Canvas(folha).run {
            drawColor(0xFF666666.toInt())
            q.forEachIndexed { i, x -> drawBitmap(Desenho.imagem(x), i % 6 * 136f + 5, i / 6 * 304f + 5, null) }
        }
        File(filesDir, "folha.png").outputStream().use { folha.compress(Bitmap.CompressFormat.PNG, 100, it) }
        setContentView(ImageView(this).apply { setImageBitmap(folha) })
    }
}
