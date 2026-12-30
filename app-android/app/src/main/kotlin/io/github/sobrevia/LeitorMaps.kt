package io.github.sobrevia

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Le somente o Google Maps. Nada e gravado nem enviado para fora do celular. */
class LeitorMaps : NotificationListenerService() {
    override fun onListenerConnected() {
        Estado.publicar(null)
        activeNotifications?.forEach(::onNotificationPosted)
    }

    override fun onListenerDisconnected() = Estado.publicar(null)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!navegacao(sbn)) return
        val e = sbn.notification.extras
        fun texto(chave: String) = e.getCharSequence(chave)?.toString()
        Estado.publicar(
            ParserMaps.ler(
                titulo = texto(Notification.EXTRA_TITLE),
                subTexto = texto(Notification.EXTRA_SUB_TEXT),
                distancia = texto("android.ongoingActivityNoti.primaryInfo"),
                rua = texto("android.ongoingActivityNoti.secondaryInfo"),
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (navegacao(sbn)) Estado.publicar(null)
    }

    private fun navegacao(sbn: StatusBarNotification) =
        sbn.packageName == "com.google.android.apps.maps" &&
            sbn.notification.group == "navigation_status_notification_group"
}

/** O que esta acontecendo agora, para o painel e para a tela. Avisos sempre na thread principal. */
object Estado {
    private val principal = Handler(Looper.getMainLooper())
    private val ouvintes = mutableSetOf<() -> Unit>()
    @Volatile var atual: Passo? = null
        private set
    /** Ultima tela mandada para a pulseira. */
    var quadro: Quadro? = null
        set(q) { field = q; principal.post(::avisar) }
    /** Bateria da pulseira, em %. */
    var bateria: Int? = null
        set(b) { field = b; principal.post(::avisar) }
    var texto = "Desligado"
        private set
    var conectada = false
        private set

    fun ouvir(o: () -> Unit) { ouvintes += o }
    fun parar(o: () -> Unit) { ouvintes -= o }

    fun publicar(p: Passo?) { atual = p; principal.post(::avisar) }
    fun situacao(t: String, ok: Boolean) { texto = t; conectada = ok; principal.post(::avisar) }
    private fun avisar() = ouvintes.toList().forEach { it() }
}
