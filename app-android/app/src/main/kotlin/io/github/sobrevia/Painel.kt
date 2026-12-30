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
import android.util.Log
import java.time.ZonedDateTime

/** Fica ligado durante a viagem: junta Maps + radares e manda para a pulseira. */
class Painel : Service() {
    private val h = Handler(Looper.getMainLooper())
    private var pulseira: Pulseira? = null
    private var radares: Radares? = null
    private var radar: RadarAFrente? = null
    private var radarEm = 0L
    private var acordado: PowerManager.WakeLock? = null
    private val vivo = PainelVivo()
    private var velocidade = 0f
    private var testando = false
    private var bateriaEm = 0L
    private lateinit var decisor: Decisor
    private val modelo by lazy { assets.open("modelo.bin").use { it.readBytes() } }
    private val aoPasso: () -> Unit = { atualizar() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) {
            DESLIGAR -> { stopSelf(); return START_NOT_STICKY }
            TESTAR -> { if (pulseira?.pronta == true) testar(); return START_NOT_STICKY }
        }
        if (pulseira != null) { decisor.modo = modo(this); vivo.sempreAcesa = sempreAcesa(this); reiniciar(); return START_NOT_STICKY }
        val conf = Config.ler(this)
        val gps = tem(Manifest.permission.ACCESS_FINE_LOCATION)
        if (conf == null || !tem(Manifest.permission.BLUETOOTH_CONNECT)) { stopSelf(); return START_NOT_STICKY }
        val tipo = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
            if (gps) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        startForeground(1, aviso("Iniciando…"), tipo)
        decisor = Decisor(modo(this))
        vivo.sempreAcesa = sempreAcesa(this)
        h.postDelayed(relogio, 1_000)
        Estado.ouvir(aoPasso)
        pulseira = Pulseira(this, conf, { texto, ok ->
            Estado.situacao(texto, ok)
            getSystemService(NotificationManager::class.java).notify(1, aviso(texto))
            if (ok) { bateriaEm = 0; reiniciar(); atualizar() }
        }, { Log.i("SobreVia", "bateria $it%"); Estado.bateria = it }).also { it.ligar() }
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

    private val relogio = object : Runnable {
        override fun run() {
            atualizar()
            val agora = SystemClock.elapsedRealtime()
            if ((bateriaEm == 0L || agora - bateriaEm > 300_000) && pulseira?.lerBateria() == true) bateriaEm = agora
            h.postDelayed(this, 1_000)
        }
    }

    private fun atualizar() {
        if (testando) return
        val recente = SystemClock.elapsedRealtime() - radarEm < 5_000
        executar(Estado.atual, radar.takeIf { recente }, if (recente) velocidade else 0f)
    }

    private fun executar(p: Passo?, r: RadarAFrente?, v: Float = 0f) {
        val b = pulseira?.takeIf { it.pronta } ?: return
        val agora = SystemClock.elapsedRealtime()
        if (decisor.modo == Modo.SETA) {
            vivo.decidir(p, r, agora, v).forEach {
                when (it) {
                    is Comando.Imagem -> b.enviarMostrador(Desenho.mostrador(modelo, it.quadro))
                    is Comando.Relogio -> b.acertarRelogio(ZonedDateTime.now().withHour(it.hora).withMinute(it.minuto).withSecond(0))
                    Comando.Encerrar -> { b.acertarRelogio(ZonedDateTime.now()); b.enviarMostrador(Desenho.relogio(modelo)); b.acertarRelogio(ZonedDateTime.now()) }
                    is Comando.Acender -> b.acender(it.texto)
                }
            }
            if (Estado.quadro != vivo.quadro) Estado.quadro = vivo.quadro
            return
        }
        when (val a = decisor.decidir(p, r, agora)) {
            is Acao.Mostrar -> b.enviar(
                if (decisor.modo == Modo.CHAMADA) Protocolo.chamada("${a.titulo} ${a.texto}")
                else Protocolo.notificacao(a.titulo, a.texto))
            Acao.Apagar -> b.enviar(Protocolo.fimChamada())
            null -> {}
        }
    }

    private fun reiniciar() { decisor.reiniciar(); vivo.reiniciar() }

    /** Uma viagem simulada, segundo a segundo, pelo mesmo caminho de uma rota real. */
    private fun testar() {
        if (testando) return
        testando = true
        reiniciar()
        fun em(s: Int, acao: () -> Unit) = h.postDelayed(acao, s * 1_000L)
        fun passo(m: Int) = Passo("$m m", m, Manobra.ESQUERDA, "Vire à esquerda", "Rua Teste", "")
        for (s in 0..45) em(s) { executar(passo(900 - s * 20), null, 20f) }
        for (s in 0..19) em(46 + s) { executar(null, RadarAFrente(1, 400 - s * 20, 60), 20f) }
        em(66) { testando = false; reiniciar(); atualizar() }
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
        when {
            p?.pronta != true || decisor.modo == Modo.AVISO -> p?.desligar()
            decisor.modo == Modo.SETA -> p.encerrar(Desenho.relogio(modelo))
            else -> { p.enviar(Protocolo.fimChamada()); Handler(Looper.getMainLooper()).postDelayed({ p.desligar() }, 500) }
        }
        Estado.situacao("Desligado", false)
        super.onDestroy()
    }

    companion object {
        const val DESLIGAR = "desligar"
        const val TESTAR = "testar"
        private fun prefs(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
        fun modo(c: Context) = Modo.entries.firstOrNull { it.name == prefs(c).getString("modo", null) } ?: Modo.SETA
        fun sempreAcesa(c: Context) = prefs(c).getBoolean("sempreAcesa", false)
        fun mudarTela(c: Context, sempre: Boolean) = prefs(c).edit().putBoolean("sempreAcesa", sempre).apply()
        fun mudarModo(c: Context, m: Modo) = prefs(c).edit().putString("modo", m.name).apply()
    }
}
