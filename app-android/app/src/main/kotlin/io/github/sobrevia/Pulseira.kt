package io.github.sobrevia

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.UUID

/** Conexao com a Mi Band 5: autentica, envia um pedaco por vez e reconecta sozinha. */
@SuppressLint("MissingPermission") // Painel so cria esta classe com a permissao concedida.
class Pulseira(private val ctx: Context, private val conf: Config, private val aoMudar: (String, Boolean) -> Unit) {
    private val h = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var mtu = 23
    private var ligada = false
    private var ocupado = false
    private var falhas = 0
    private val fila = ArrayDeque<ByteArray>()
    private var proxima: ByteArray? = null
    var pronta = false
        private set

    fun ligar() { ligada = true; conectar() }

    fun desligar() {
        ligada = false
        h.removeCallbacksAndMessages(null)
        fechar()
        aoMudar("Desligado", false)
    }

    /** Se ainda houver um envio em curso, so a mensagem mais nova fica esperando. */
    fun enviar(dados: ByteArray) {
        if (!pronta) return
        if (ocupado || fila.isNotEmpty()) proxima = dados else { enfileirar(dados); escrever() }
    }

    private fun enfileirar(d: ByteArray) { fila.addAll(Protocolo.pedacos(d, 0, mtu)) }

    private fun conectar() {
        if (!ligada) return
        fechar()
        val adaptador = ctx.getSystemService(BluetoothManager::class.java).adapter
        if (adaptador == null || !adaptador.isEnabled) return tentarDepois("Ligue o Bluetooth")
        aoMudar("Procurando a pulseira…", false)
        gatt = adaptador.getRemoteDevice(conf.mac).connectGatt(ctx, false, retorno, BluetoothDevice.TRANSPORT_LE)
        vigiar(25_000)
    }

    private fun fechar() {
        pronta = false; ocupado = false; fila.clear(); proxima = null; mtu = 23
        gatt?.let { it.disconnect(); it.close() }
        gatt = null
    }

    private val estourou = Runnable { tentarDepois("A pulseira não respondeu") }
    private fun vigiar(ms: Long) { h.removeCallbacks(estourou); h.postDelayed(estourou, ms) }

    private fun tentarDepois(motivo: String) {
        h.removeCallbacks(estourou)
        fechar()
        if (!ligada) return
        falhas++
        aoMudar("$motivo. Tentando de novo…", false)
        h.removeCallbacks(reconectar)
        h.postDelayed(reconectar, minOf(2_000L * falhas, 15_000L))
    }
    private val reconectar = Runnable { conectar() }

    private fun car(servico: UUID, id: UUID) = gatt?.getService(servico)?.getCharacteristic(id)

    private fun autenticar(valor: ByteArray): Boolean {
        val c = car(S_AUTH, AUTH) ?: return false
        return gatt?.writeCharacteristic(c, valor, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) ==
            BluetoothStatusCodes.SUCCESS
    }

    private fun escrever() {
        if (ocupado || !pronta) return
        val parte = fila.firstOrNull() ?: proxima?.let { proxima = null; enfileirar(it); fila.first() } ?: return
        val c = car(S_PRINCIPAL, CHUNK) ?: return tentarDepois("Canal de texto ausente")
        ocupado = true
        val r = gatt?.writeCharacteristic(c, parte, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
        if (r != BluetoothStatusCodes.SUCCESS) return tentarDepois("Falha no envio")
        vigiar(6_000)
    }

    private val retorno = object : BluetoothGattCallback() {
        private fun noPrincipal(g: BluetoothGatt, acao: () -> Unit) { h.post { if (g === gatt) acao() } }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, estado: Int) = noPrincipal(g) {
            if (estado == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                aoMudar("Conectando…", false)
                if (!g.requestMtu(247)) g.discoverServices()
            } else if (estado == BluetoothProfile.STATE_DISCONNECTED || status != 0) {
                tentarDepois("Conexão perdida")
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, novo: Int, status: Int) = noPrincipal(g) {
            if (status == BluetoothGatt.GATT_SUCCESS) mtu = novo
            if (!pronta && g.services.isEmpty()) g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = noPrincipal(g) {
            val c = car(S_AUTH, AUTH)
            val d = c?.getDescriptor(CCCD)
            if (c == null || d == null) { tentarDepois("Pulseira incompatível"); return@noPrincipal }
            g.setCharacteristicNotification(c, true)
            g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = noPrincipal(g) {
            if (!autenticar(byteArrayOf(2, 0))) tentarDepois("Falha ao autenticar")
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, v: ByteArray) = noPrincipal(g) {
            if (c.uuid != AUTH || v.size < 3 || v[0] != 0x10.toByte()) return@noPrincipal
            when (v[1].toInt()) {
                2 -> if (v.size < 19 || !autenticar(Protocolo.responderDesafio(conf.chave, v))) tentarDepois("Falha ao autenticar")
                3 -> if (v[2].toInt() == 1) {
                    h.removeCallbacks(estourou)
                    falhas = 0; pronta = true
                    aoMudar("Pulseira conectada", true)
                } else {
                    ligada = false
                    h.removeCallbacks(estourou)
                    fechar()
                    aoMudar("Chave recusada pela pulseira", false)
                }
            }
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) = noPrincipal(g) {
            if (c.uuid != CHUNK) return@noPrincipal
            h.removeCallbacks(estourou)
            ocupado = false
            if (status != BluetoothGatt.GATT_SUCCESS) { tentarDepois("Falha no envio"); return@noPrincipal }
            fila.removeFirstOrNull()
            escrever()
        }
    }

    companion object {
        private fun h16(s: String) = UUID.fromString("0000$s-0000-1000-8000-00805f9b34fb")
        private fun huami(s: String) = UUID.fromString("0000$s-0000-3512-2118-0009af100700")
        private val S_PRINCIPAL = h16("fee0")
        private val S_AUTH = h16("fee1")
        private val CCCD = h16("2902")
        private val AUTH = huami("0009")
        private val CHUNK = huami("0020")
    }
}
