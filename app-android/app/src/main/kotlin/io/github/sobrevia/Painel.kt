package io.github.sobrevia

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

/** Fica ligado durante a viagem: junta Maps + radares e manda para a pulseira. */
class Painel : Service() {
    private val h = Handler(Looper.getMainLooper())
    private var pulseira: Pulseira? = null
    private var radares: Radares? = null
    private var radar: RadarAFrente? = null
    private var radarEm = 0L
    private var acordado: PowerManager.WakeLock? = null
    private var velocidade = 0f
    private var testando = false
    private lateinit var decisor: Decisor
    private val modelo by lazy { assets.open("modelo.bin").use { it.readBytes() } }
    private val aoPasso: () -> Unit = { atualizar() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) {
            DESLIGAR -> { stopSelf(); return START_NOT_STICKY }
            TESTAR -> { if (pulseira?.pronta == true) testar(); return START_NOT_STICKY }
        }
        if (pulseira != null) { decisor.modo = modo(this); decisor.reiniciar(); return START_NOT_STICKY }
        val conf = Config.ler(this)
        val gps = tem(Manifest.permission.ACCESS_FINE_LOCATION)
        if (conf == null || !tem(Manifest.permission.BLUETOOTH_CONNECT)) { stopSelf(); return START_NOT_STICKY }
        val tipo = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
            if (gps) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        startForeground(1, aviso("Iniciando…"), tipo)
        decisor = Decisor(modo(this))
        Estado.ouvir(aoPasso)
        pulseira = Pulseira(this, conf) { texto, ok ->
            Estado.situacao(texto, ok)
            getSystemService(NotificationManager::class.java).notify(1, aviso(texto))
            if (ok) { decisor.reiniciar(); atualizar() }
        }.also { it.ligar() }
        // Com o celular no bolso e a tela apagada, o Bluetooth precisa continuar. Limite: 14 horas.
        acordado = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sobrevia:painel").apply { acquire(14 * 3_600_000L) }
        if (gps) ligarRadares()
        return START_NOT_STICKY
    }

    private fun ligarRadares() {
        val lm = getSystemService(LocationManager::class.java)
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) return
        Thread {
            val r = assets.open("radares_br.csv").bufferedReader().useLines { a ->
                assets.open("alertas_br.csv").bufferedReader().useLines { b -> Radares(a, b) }
            }
            h.post { radares = r }
        }.start()
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, local, Looper.getMainLooper())
        } catch (_: SecurityException) { /* permissao retirada: segue sem radares */ }
    }

    private val local = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            // Parado ou muito devagar, o rumo do GPS nao e confiavel.
            radar = if (l.hasBearing() && l.speed > 4f) radares?.aFrente(l.latitude, l.longitude, l.bearing, l.speed) else null
            velocidade = if (l.hasSpeed()) l.speed else 0f
            radarEm = SystemClock.elapsedRealtime()
            atualizar()
        }
        override fun onProviderDisabled(p: String) { radar = null }
        override fun onProviderEnabled(p: String) {}
    }

    private fun atualizar() {
        if (testando) return
        val recente = SystemClock.elapsedRealtime() - radarEm < 5_000
        executar(Estado.atual, radar.takeIf { recente }, if (recente) velocidade else 0f)
    }

    private fun executar(p: Passo?, r: RadarAFrente?, v: Float = 0f) {
        val b = pulseira?.takeIf { it.pronta } ?: return
        when (val a = decisor.decidir(p, r, SystemClock.elapsedRealtime(), v)) {
            is Acao.Mostrar -> {
                Estado.quadro = a.quadro
                when (decisor.modo) {
                    Modo.SETA -> b.enviarMostrador(Desenho.mostrador(modelo, a.quadro))
                    Modo.CHAMADA -> b.enviar(Protocolo.chamada("${a.titulo} ${a.texto}"))
                    Modo.AVISO -> b.enviar(Protocolo.notificacao(a.titulo, a.texto))
                }
            }
            Acao.Apagar -> b.enviar(Protocolo.fimChamada())
            null -> {}
        }
    }

    /** Uma viagem simulada, pelo mesmo caminho de uma rota real. */
    private fun testar() {
        if (testando) return
        testando = true
        decisor.reiniciar()
        val roteiro = listOf(1200, 500, 300, 150, 30)
        fun passo(m: Int) = Passo(if (m < 1000) "$m m" else "1,2 km", m, Manobra.ESQUERDA, "Vire à esquerda", "Rua Teste", "")
        roteiro.forEachIndexed { n, m -> h.postDelayed({ executar(passo(m), null) }, n * 5_000L) }
        val fim = roteiro.size * 5_000L
        h.postDelayed({ executar(null, RadarAFrente(1, 400, 40), 10f) }, fim)
        h.postDelayed({ executar(null, RadarAFrente(2, 700, 80), 26f) }, fim + 5_000)
        h.postDelayed({ executar(null, RadarAFrente(3, 900, null, Tipo.POLICIA), 26f) }, fim + 10_000)
        h.postDelayed({ executar(null, null); testando = false; decisor.reiniciar(); atualizar() }, fim + 16_000)
    }

    private fun aviso(texto: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("painel", "Painel ligado", NotificationManager.IMPORTANCE_LOW))
        fun pi(i: PendingIntent) = i
        val abrir = pi(PendingIntent.getActivity(this, 0, Intent(this, TelaPrincipal::class.java), PendingIntent.FLAG_IMMUTABLE))
        val parar = pi(PendingIntent.getService(this, 1, Intent(this, Painel::class.java).setAction(DESLIGAR), PendingIntent.FLAG_IMMUTABLE))
        return Notification.Builder(this, "painel").setSmallIcon(R.drawable.icone_frente).setContentTitle("SobreVia")
            .setContentText(texto).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(abrir)
            .addAction(Notification.Action.Builder(null, "Desligar", parar).build()).build()
    }

    private fun tem(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        acordado?.let { if (it.isHeld) it.release() }
        Estado.parar(aoPasso)
        getSystemService(LocationManager::class.java).removeUpdates(local)
        val p = pulseira
        pulseira = null
        if (p?.pronta == true && decisor.modo == Modo.CHAMADA) {
            p.enviar(Protocolo.fimChamada())
            Handler(Looper.getMainLooper()).postDelayed({ p.desligar() }, 500)
        } else p?.desligar()
        Estado.situacao("Desligado", false)
        super.onDestroy()
    }

    companion object {
        const val DESLIGAR = "desligar"
        const val TESTAR = "testar"
        private fun prefs(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        fun modo(c: Context) = Modo.entries.firstOrNull { it.name == prefs(c).getString("modo", null) } ?: Modo.SETA
        fun mudarModo(c: Context, m: Modo) = prefs(c).edit().putString("modo", m.name).apply()
    }
}
