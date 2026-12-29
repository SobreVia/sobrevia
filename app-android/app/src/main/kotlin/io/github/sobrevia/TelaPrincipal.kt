package io.github.sobrevia

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class TelaPrincipal : Activity() {
    private lateinit var previa: TextView
    private lateinit var detalhe: TextView
    private lateinit var situacao: TextView
    private lateinit var imagem: ImageView
    private lateinit var mac: EditText
    private lateinit var chave: EditText
    private lateinit var salvar: Button
    private lateinit var permitir: Button
    private lateinit var ligar: Button
    private lateinit var testar: Button
    private lateinit var modo: Button
    private lateinit var tela: Button
    private val aoMudar: () -> Unit = { mostrar() }

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        val caixa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(56, 120, 56, 120)
        }
        fun texto(tam: Float, cor: Int) = TextView(this).apply {
            textSize = tam; setTextColor(getColor(cor)); gravity = Gravity.CENTER; setPadding(0, 8, 0, 24)
            caixa.addView(this)
        }
        fun botao(rotulo: String, acao: () -> Unit) = Button(this).apply {
            text = rotulo; isAllCaps = false; textSize = 18f; setTextColor(getColor(R.color.asfalto))
            backgroundTintList = ColorStateList.valueOf(getColor(R.color.placa))
            setOnClickListener { acao() }
            caixa.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        fun campo(dica: String, tipo: Int) = EditText(this).apply {
            hint = dica; inputType = tipo; setTextColor(getColor(R.color.faixa)); caixa.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        previa = texto(40f, R.color.placa)
        detalhe = texto(16f, R.color.faixa)
        imagem = ImageView(this).apply { caixa.addView(this, LinearLayout.LayoutParams(-1, 620)) }
        situacao = texto(18f, R.color.faixa)
        mac = campo("Endereço da pulseira (AA:BB:…)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        chave = campo("Chave (32 caracteres)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        salvar = botao("Salvar pulseira") {
            if (Config.salvar(this, mac.text.toString(), chave.text.toString())) { chave.setText(""); mostrar() }
            else chave.error = "Confira o endereço e a chave"
        }
        permitir = botao("Permitir leitura do Maps") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        ligar = botao("Ligar painel") { alternar() }
        testar = botao("Testar na pulseira") { startService(Intent(this, Painel::class.java).setAction(Painel.TESTAR)) }
        modo = botao("") {
            Painel.mudarModo(this, Modo.entries[(Painel.modo(this).ordinal + 1) % Modo.entries.size])
            if (ligado()) startService(Intent(this, Painel::class.java))
            mostrar()
        }
        tela = botao("") {
            Painel.mudarTela(this, !Painel.sempreAcesa(this))
            if (ligado()) startService(Intent(this, Painel::class.java))
            mostrar()
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true; setBackgroundColor(getColor(R.color.asfalto)); addView(caixa)
        })
    }

    private fun ligado() = Estado.texto != "Desligado"

    private fun alternar() {
        if (ligado()) { stopService(Intent(this, Painel::class.java)); return }
        val faltam = PERMISSOES.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (faltam.isEmpty()) iniciar() else requestPermissions(faltam.toTypedArray(), 1)
    }

    override fun onRequestPermissionsResult(codigo: Int, p: Array<out String>, r: IntArray) = iniciar()

    private fun iniciar() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            situacao.text = "Sem a permissão de dispositivos próximos não dá para falar com a pulseira"
            return
        }
        startForegroundService(Intent(this, Painel::class.java))
    }

    override fun onStart() { super.onStart(); Estado.ouvir(aoMudar); mostrar() }
    override fun onStop() { Estado.parar(aoMudar); super.onStop() }

    private fun mostrar() {
        val p = Estado.atual
        val leitura = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, LeitorMaps::class.java))
        val configurada = Config.ler(this) != null
        fun ver(v: View, sim: Boolean) { v.visibility = if (sim) View.VISIBLE else View.GONE }
        listOf(mac, chave, salvar).forEach { ver(it, !configurada) }
        ver(permitir, !leitura)
        listOf(ligar, modo).forEach { ver(it, configurada) }
        ver(testar, Estado.conectada)
        ligar.text = if (ligado()) "Desligar painel" else "Ligar painel"
        ver(tela, configurada && Painel.modo(this) == Modo.SETA)
        tela.text = if (Painel.sempreAcesa(this)) "Tela: sempre acesa" else "Tela: acesa perto da curva"
        modo.text = "Modo: ${Painel.modo(this).nome}"
        previa.text = p?.texto() ?: "SobreVia"
        situacao.text = Estado.texto
        val q = Estado.quadro.takeIf { ligado() && Painel.modo(this) == Modo.SETA }
        ver(imagem, q != null)
        if (q != null) imagem.setImageBitmap(Desenho.imagem(q))
        detalhe.text = when {
            !leitura -> "Falta permitir a leitura do Maps"
            p == null -> "Inicie uma rota no Google Maps"
            p.chegada.isBlank() -> p.instrucao
            else -> "${p.instrucao}\nChegada ${p.chegada}"
        }
    }

    companion object {
        private val PERMISSOES = listOf(Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS)
    }
}
