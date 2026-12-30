package io.github.sobrevia

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalTime

/** Tela unica: a pulseira em destaque, o botao de ligar e os ajustes. Cores e letra em marca/README.md. */
class TelaPrincipal : Activity() {
    private lateinit var previa: TextView
    private lateinit var detalhe: TextView
    private lateinit var chegada: TextView
    private lateinit var situacao: TextView
    private lateinit var ponto: View
    private lateinit var bateria: TextView
    private lateinit var imagem: ImageView
    private lateinit var cadastro: View
    private lateinit var mac: EditText
    private lateinit var chave: EditText
    private lateinit var ligar: TextView
    private lateinit var testar: TextView
    private lateinit var cartaoTela: View
    private lateinit var cartaoModo: View
    private val opcoesTela = mutableListOf<TextView>()
    private val opcoesModo = mutableListOf<TextView>()
    private lateinit var itemMaps: TextView
    private lateinit var itemLocal: TextView
    private lateinit var itemBateria: TextView
    private val aoMudar: () -> Unit = { mostrar() }
    private val letra by lazy { resources.getFont(R.font.overpass) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun cor(id: Int) = getColor(id)
    private fun fundo(cor: Int, raio: Int, borda: Int? = null) = GradientDrawable().apply {
        setColor(cor); cornerRadius = dp(raio).toFloat(); if (borda != null) setStroke(dp(2), borda)
    }
    private fun medidas(l: Int, a: Int, topo: Int = 0, peso: Float = 0f) = LinearLayout.LayoutParams(l, a, peso).apply { topMargin = dp(topo) }

    private fun texto(t: String, tam: Float, cor: Int, peso: Int = 500) = TextView(this).apply {
        text = t; textSize = tam; setTextColor(cor); typeface = letra; fontVariationSettings = "'wght' $peso"
    }
    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun linha() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }

    private fun botao(rotulo: String, acao: () -> Unit) = texto(rotulo, 18f, cor(R.color.asfalto), 800).apply {
        gravity = Gravity.CENTER; minHeight = dp(60); setPadding(dp(16), dp(8), dp(16), dp(8))
        setOnClickListener { acao() }
        vestir(this, true)
    }
    /** Cheio: acao principal. So a borda: acao secundaria. */
    private fun vestir(b: TextView, cheio: Boolean) {
        val f = if (cheio) fundo(cor(R.color.placa), 20) else fundo(Color.TRANSPARENT, 20, cor(R.color.placa))
        b.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), f, fundo(Color.WHITE, 20))
        b.setTextColor(cor(if (cheio) R.color.asfalto else R.color.placa))
    }

    private fun cartao(titulo: String, conteudo: LinearLayout.() -> Unit) = coluna().apply {
        background = fundo(cor(R.color.cartao), 24); setPadding(dp(18), dp(16), dp(18), dp(16))
        addView(texto(titulo, 14f, cor(R.color.apagado), 700).apply { isAccessibilityHeading = true })
        conteudo()
    }

    private fun escolha(guardar: MutableList<TextView>, rotulos: List<String>, acao: (Int) -> Unit) = linha().apply {
        background = fundo(cor(R.color.asfalto), 16); setPadding(dp(4), dp(4), dp(4), dp(4))
        rotulos.forEachIndexed { i, r ->
            val o = texto(r, 15f, cor(R.color.faixa), 700).apply {
                gravity = Gravity.CENTER; minHeight = dp(48); setPadding(dp(4), 0, dp(4), 0)
                setOnClickListener { acao(i); if (ligado()) startService(Intent(this@TelaPrincipal, Painel::class.java)); mostrar() }
            }
            guardar += o; addView(o, medidas(0, -2, peso = 1f))
        }
    }
    private fun marcar(opcoes: List<TextView>, n: Int) = opcoes.forEachIndexed { i, o ->
        o.isSelected = i == n
        o.background = if (i == n) fundo(cor(R.color.placa), 12) else null
        o.setTextColor(cor(if (i == n) R.color.asfalto else R.color.faixa))
    }

    private fun item(acao: () -> Unit) = texto("", 16f, cor(R.color.faixa)).apply {
        minHeight = dp(48); gravity = Gravity.CENTER_VERTICAL; setOnClickListener { acao() }
    }
    private fun conferir(v: TextView, ok: Boolean, certo: String, falta: String) {
        v.text = if (ok) "✓  $certo" else "!  $falta"
        v.setTextColor(cor(if (ok) R.color.certo else R.color.placa))
        v.isEnabled = !ok
    }

    private fun campo(dica: String, tipo: Int) = EditText(this).apply {
        hint = dica; inputType = tipo; typeface = letra; setTextColor(cor(R.color.faixa)); setHintTextColor(cor(R.color.apagado)); minHeight = dp(52)
    }

    private fun ajustesDoApp() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        val caixa = coluna().apply { setPadding(dp(20), dp(12), dp(20), dp(24)) }

        // Marca e bateria da pulseira
        caixa.addView(linha().apply {
            addView(ImageView(context).apply {
                setImageResource(R.drawable.icone_frente); background = fundo(cor(R.color.placa), 14)
                scaleX = 1f; clipToOutline = true; scaleType = ImageView.ScaleType.CENTER_CROP
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(texto("SobreVia", 28f, cor(R.color.faixa), 800).apply { setPadding(dp(12), dp(4), 0, 0) }, medidas(0, -2, peso = 1f))
            bateria = texto("", 15f, cor(R.color.faixa), 700).apply {
                background = fundo(cor(R.color.cartao), 16); setPadding(dp(12), dp(9), dp(12), dp(7))
            }
            addView(bateria)
        })

        // Destaque: placa amarela com a pulseira
        caixa.addView(linha().apply {
            background = fundo(cor(R.color.placa), 28); setPadding(dp(18), dp(18), dp(18), dp(18))
            addView(FrameLayout(context).apply {
                background = fundo(cor(R.color.asfalto), 40); setPadding(dp(9), dp(24), dp(9), dp(24))
                imagem = ImageView(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
                addView(imagem, FrameLayout.LayoutParams(dp(96), dp(224)))
            })
            addView(coluna().apply {
                setPadding(dp(18), 0, 0, 0)
                previa = texto("", 34f, cor(R.color.asfalto), 800)
                detalhe = texto("", 17f, cor(R.color.asfalto), 600).apply { maxLines = 5; ellipsize = TextUtils.TruncateAt.END }
                chegada = texto("", 15f, cor(R.color.asfalto), 700)
                addView(previa); addView(detalhe, medidas(-1, -2, 4)); addView(chegada, medidas(-1, -2, 12))
            }, medidas(0, -2, peso = 1f))
        }, medidas(-1, -2, 18))

        caixa.addView(linha().apply {
            ponto = View(context); addView(ponto, LinearLayout.LayoutParams(dp(12), dp(12)))
            situacao = texto("", 16f, cor(R.color.faixa), 600).apply {
                setPadding(dp(10), dp(3), 0, 0); accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            addView(situacao, medidas(0, -2, peso = 1f))
        }, medidas(-1, -2, 18))

        cadastro = cartao("Sua pulseira") {
            mac = campo("Endereço (AA:BB:…)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            chave = campo("Chave (32 caracteres)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            addView(mac, medidas(-1, -2, 6)); addView(chave, medidas(-1, -2))
            addView(botao("Salvar pulseira") {
                if (Config.salvar(context, mac.text.toString(), chave.text.toString())) { chave.setText(""); mostrar() }
                else chave.error = "Confira o endereço e a chave"
            }, medidas(-1, -2, 10))
        }
        caixa.addView(cadastro, medidas(-1, -2, 14))

        ligar = botao("Ligar painel") { alternar() }
        caixa.addView(ligar, medidas(-1, -2, 14))
        testar = botao("Testar na pulseira") { startService(Intent(this, Painel::class.java).setAction(Painel.TESTAR)) }.also { vestir(it, false) }
        caixa.addView(testar, medidas(-1, -2, 10))

        caixa.addView(cartao("Antes de sair") {
            itemMaps = item { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            itemLocal = item { ajustesDoApp() }
            itemBateria = item { ajustesDoApp() }
            addView(itemMaps, medidas(-1, -2, 4)); addView(itemLocal); addView(itemBateria)
        }, medidas(-1, -2, 18))

        cartaoTela = cartao("Tela da pulseira") {
            addView(escolha(opcoesTela, listOf("Perto da curva", "Sempre acesa")) { Painel.mudarTela(context, it == 1) }, medidas(-1, -2, 10))
        }
        caixa.addView(cartaoTela, medidas(-1, -2, 12))
        cartaoModo = cartao("Tipo de aviso") {
            addView(escolha(opcoesModo, Modo.entries.map { it.nome.replaceFirstChar(Char::uppercase) }) { Painel.mudarModo(context, Modo.entries[it]) }, medidas(-1, -2, 10))
        }
        caixa.addView(cartaoModo, medidas(-1, -2, 12))

        val versao = packageManager.getPackageInfo(packageName, 0).versionName
        caixa.addView(texto("Sua pulseira velha, de volta à estrada.\nVersão $versao", 13f, cor(R.color.apagado)).apply { gravity = Gravity.CENTER }, medidas(-1, -2, 24))

        setContentView(ScrollView(this).apply {
            isFillViewport = true; setBackgroundColor(cor(R.color.asfalto)); clipToPadding = false
            addView(caixa, ViewGroup.LayoutParams(-1, -2))
            setOnApplyWindowInsetsListener { v, i ->
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom); i
            }
        })
    }

    private fun ligado() = Estado.texto != "Desligado"

    private fun alternar() {
        if (ligado()) { stopService(Intent(this, Painel::class.java)); return }
        val faltam = PERMISSOES.filter { !tem(it) }
        if (faltam.isEmpty()) iniciar() else requestPermissions(faltam.toTypedArray(), 1)
    }
    private fun tem(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(codigo: Int, p: Array<out String>, r: IntArray) = iniciar()

    private fun iniciar() {
        if (!tem(Manifest.permission.BLUETOOTH_CONNECT)) {
            situacao.text = "Sem a permissão de dispositivos próximos não dá para falar com a pulseira"
            return
        }
        startForegroundService(Intent(this, Painel::class.java))
    }

    override fun onStart() { super.onStart(); Estado.ouvir(aoMudar); mostrar() }
    override fun onStop() { Estado.parar(aoMudar); super.onStop() }

    private fun mostrar() {
        val p = Estado.atual
        val modo = Painel.modo(this)
        val leitura = getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, LeitorMaps::class.java))
        val configurada = Config.ler(this) != null
        fun ver(v: View, sim: Boolean) { v.visibility = if (sim) View.VISIBLE else View.GONE }
        ver(cadastro, !configurada); ver(ligar, configurada); ver(testar, Estado.conectada)
        ver(cartaoTela, modo == Modo.SETA)
        ligar.text = if (ligado()) "Desligar painel" else "Ligar painel"
        vestir(ligar, !ligado())
        marcar(opcoesTela, if (Painel.sempreAcesa(this)) 1 else 0)
        marcar(opcoesModo, modo.ordinal)

        ver(bateria, Estado.bateria != null)
        bateria.text = "Pulseira ${Estado.bateria}%"
        bateria.setTextColor(cor(if ((Estado.bateria ?: 100) <= 20) R.color.placa else R.color.faixa))
        situacao.text = if (ligado()) Estado.texto else "Painel desligado"
        ponto.background = fundo(cor(if (Estado.conectada) R.color.certo else if (ligado()) R.color.placa else R.color.apagado), 6)

        val q = Estado.quadro.takeIf { ligado() && modo == Modo.SETA }
        val agora = LocalTime.now()
        imagem.setImageBitmap(if (q != null) Desenho.imagem(q, Estado.bateria) else Desenho.imagemRelogio(agora.hour, agora.minute, Estado.bateria))
        previa.text = p?.distancia?.ifBlank { null } ?: if (p == null) "Pronto para rodar" else "Em rota"
        previa.textSize = if (p == null) 26f else 34f
        detalhe.text = when {
            !leitura -> "Falta permitir a leitura do Maps"
            p == null && ligado() -> "Inicie uma rota no Google Maps"
            p == null -> "Ligue o painel e inicie uma rota no Google Maps"
            else -> p.instrucao
        }
        chegada.text = p?.chegada?.takeIf { it.isNotBlank() }?.let { "Chegada $it" } ?: ""
        ver(chegada, chegada.text.isNotEmpty())

        conferir(itemMaps, leitura, "Leitura do Maps", "Toque para permitir a leitura do Maps")
        conferir(itemLocal, tem(Manifest.permission.ACCESS_FINE_LOCATION), "Localização para os radares", "Toque e permita a localização precisa")
        conferir(itemBateria, getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
            "Bateria sem restrição", "Toque e deixe a bateria sem restrição")
    }

    companion object {
        private val PERMISSOES = listOf(Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS)
    }
}
