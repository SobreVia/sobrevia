package io.github.sobrevia

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log

/** Liga, testa e desliga o painel pelo cabo: am start -n .../.Controle -a ligar|testar|desligar|estado */
class Controle : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val i = Intent(this, Painel::class.java)
        when (intent.action) {
            "ligar" -> startForegroundService(i)
            "testar" -> startService(i.setAction(Painel.TESTAR))
            "desligar" -> stopService(i)
        }
        Log.i("SobreVia", "controle ${intent.action}: ${Estado.texto}")
        finish()
    }
}
