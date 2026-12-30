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
import android.os.SystemClock
import android.util.Log
import java.util.UUID

/** Conexao com a Mi Band 5: autentica, envia um pedaco por vez e reconecta sozinha. */
@SuppressLint("MissingPermission") // Painel so cria esta classe com a permissao concedida.
class Pulseira(private val ctx: Context, private val conf: Config, private val aoMudar: (String, Boolean) -> Unit,
    private val aoLerBateria: (Int) -> Unit = {}) {
    private val h = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var mtu = 23
    private var ligada = false
    private var ocupado = false
    private var falhas = 0
    private var procurouServicos = false
    private var preparou = false
    private val fila = ArrayDeque<Pair<UUID, ByteArray>>()
    private var proxima: ByteArray? = null
    private var mostrador: ByteArray? = null
    private var proximoMostrador: ByteArray? = null
    var pronta = false
        private set

    fun ligar() { ligada = true; conectar() }

    fun desligar() {
        ligada = false
        h.removeCallbacksAndMessages(null)
        fechar()
        if (!mudo) aoMudar("Desligado", false)
    }

    /** Deixa o relogio comum na pulseira, com a hora certa, e so entao desconecta. */
    fun encerrar(relogio: ByteArray) {
        mudo = true
        enfileirar(Protocolo.fimChamada())
        if (mostrador == null) enviarHora(java.time.ZonedDateTime.now())
        enviarMostrador(relogio)
        acertarRelogio(java.time.ZonedDateTime.now())
        h.postDelayed({ desligar() }, 6_000)
    }
    private var mudo = false

    /** Se ainda houver um envio em curso, so a mensagem mais nova fica esperando. */
    fun enviar(dados: ByteArray) {
        if (!pronta) return
        if (ocupado || fila.isNotEmpty() || mostrador != null) proxima = dados else { enfileirar(dados); escrever() }
    }

    private fun enfileirar(d: ByteArray) { Protocolo.pedacos(d, 0, mtu).forEach { fila.add(CHUNK to it) } }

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
        pronta = false; ocupado = false; procurouServicos = false; preparou = false; fila.clear(); proxima = null; mostrador = null; proximoMostrador = null; horaPendente = null; mtu = 23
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
        if (mudo) return desligar()
        aoMudar("$motivo. Tentando de novo…", false)
        h.removeCallbacks(reconectar)
        h.postDelayed(reconectar, minOf(2_000L * falhas, 15_000L))
    }
    private val reconectar = Runnable { conectar() }

    /** Troca a tela inteira. Se ja houver uma indo, so a mais nova espera a vez. */
    fun enviarMostrador(b: ByteArray) {
        if (!pronta) return
        if (mostrador != null) { proximoMostrador = b; return }
        mostrador = b
        fila.add(CONFIG to Mostrador.pacoteConfig(b))
        fila.add(CONTROLE to Mostrador.pacoteInicio(b))
        inicioEnvio = SystemClock.elapsedRealtime()
        vigiar(20_000)
        escrever()
    }
    private var inicioEnvio = 0L

    fun acertarRelogio(t: java.time.ZonedDateTime) {
        // Durante o envio de uma imagem, espera: so vale a hora mais nova, e so depois dela pronta.
        if (mostrador != null) { horaPendente = t; return }
        Log.i("SobreVia", "relogio %02d:%02d".format(t.hour, t.minute))
        enviarHora(t)
    }
    private var horaPendente: java.time.ZonedDateTime? = null

    private fun enviarHora(t: java.time.ZonedDateTime) = direto(RELOGIO, byteArrayOf(
        t.year.toByte(), (t.year shr 8).toByte(), t.monthValue.toByte(), t.dayOfMonth.toByte(), t.hour.toByte(),
        t.minute.toByte(), t.second.toByte(), t.dayOfWeek.value.toByte(), 0, 0, (t.offset.totalSeconds / 900).toByte()))

    /** Chamada rapidissima: acende a tela por 10 s e, ao sumir, faz a pulseira redesenhar os numeros. */
    fun acender(texto: String, ms: Long = 150) {
        if (!pronta) return
        enfileirar(Protocolo.chamada(texto)); escrever()
        h.postDelayed({ if (pronta) { enfileirar(Protocolo.fimChamada()); escrever() } }, ms)
    }

    private fun direto(id: UUID, v: ByteArray) {
        if (!pronta || car(id) == null) { Log.w("SobreVia", "sem $id"); return }
        fila.add(id to v)
        escrever()
    }

    private fun respostaMostrador(v: ByteArray) {
        val b = mostrador ?: return
        if (v.size < 3 || v[0] != 0x10.toByte()) return
        if (v[2].toInt() != 1) { Log.w("SobreVia", "mostrador recusado: ${v.joinToString(" ") { "%02x".format(it) }}")
            // Recusa passageira (por exemplo, logo depois de outra imagem): tenta de novo, se nao houver uma mais nova.
            val repetir = recusas < 3 && proximoMostrador == null
            fimMostrador(liberarHora = !repetir)
            if (repetir) { recusas++; h.postDelayed({ if (mostrador == null) enviarMostrador(b) }, 1_500) }
            return
        }
        when (v[1].toInt()) {
            1 -> {
                fila.add(CONTROLE to byteArrayOf(3, 1))
                val jaTem = v.size >= 11 && v.copyOfRange(3, 11).contentEquals(Mostrador.tamanhoECrc(b))
                if (!jaTem) {
                    b.toList().chunked(mtu - 3).forEachIndexed { n, p ->
                        fila.add(DADOS to p.toByteArray())
                        if (n % 100 == 99) fila.add(CONTROLE to byteArrayOf(0))
                    }
                    fila.add(CONTROLE to byteArrayOf(0))
                }
            }
            3 -> fila.add(CONTROLE to byteArrayOf(4))
            4 -> { Log.i("SobreVia", "mostrador em ${SystemClock.elapsedRealtime() - inicioEnvio} ms, mtu $mtu"); recusas = 0; return fimMostrador() }
        }
        vigiar(20_000)
        escrever()
    }

    private var recusas = 0

    /** Pede o nivel da bateria, so quando nao ha imagem indo. Devolve se conseguiu pedir. */
    fun lerBateria(): Boolean {
        if (!pronta || mostrador != null || fila.isNotEmpty() || car(BATERIA) == null) return false
        fila.add(BATERIA to ByteArray(0)); escrever()
        return true
    }

    private fun fimMostrador(liberarHora: Boolean = true) {
        h.removeCallbacks(estourou)
        mostrador = null
        fila.removeAll { it.first == CONFIG || it.first == CONTROLE || it.first == DADOS }
        proximoMostrador?.let { proximoMostrador = null; enviarMostrador(it); return }
        if (liberarHora) horaPendente?.let { horaPendente = null; h.postDelayed({ if (pronta) acertarRelogio(if (mudo) java.time.ZonedDateTime.now() else it) }, 700) }
        escrever()
    }

    private fun car(id: UUID) = gatt?.services?.firstNotNullOfOrNull { it.getCharacteristic(id) }

    /** O Android recusa se outra operacao estiver em curso; por isso tenta algumas vezes. */
    private fun ouvir(id: UUID, tentativas: Int = 8, falhou: () -> Unit) {
        val g = gatt ?: return
        val c = car(id) ?: return falhou()
        val d = c.getDescriptor(CCCD) ?: return falhou()
        g.setCharacteristicNotification(c, true)
        val r = g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        if (r == BluetoothStatusCodes.SUCCESS) return
        Log.w("SobreVia", "ouvir $id: $r")
        if (tentativas <= 1) falhou()
        else h.postDelayed({ if (g === gatt) ouvir(id, tentativas - 1, falhou) }, 250)
    }

    private fun autenticar(valor: ByteArray): Boolean {
        val c = car(AUTH) ?: return false
        return gatt?.writeCharacteristic(c, valor, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) ==
            BluetoothStatusCodes.SUCCESS
    }

    private fun escrever() {
        if (ocupado || !pronta) return
        val parte = fila.removeFirstOrNull() ?: proxima?.takeIf { mostrador == null }?.let { proxima = null; enfileirar(it); fila.removeFirst() } ?: return
        if (parte.first == RELOGIO) Log.d("SobreVia", "hora na fila -> escrita")
        val c = car(parte.first) ?: return tentarDepois("Canal da pulseira ausente")
        if (parte.first == BATERIA) { // leitura: se falhar, segue sem ela
            if (gatt?.readCharacteristic(c) == true) { ocupado = true; vigiar(6_000) } else escrever()
            return
        }
        val tipo = if (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        ocupado = true
        val r = gatt?.writeCharacteristic(c, parte.second, tipo)
        if (r != BluetoothStatusCodes.SUCCESS) return tentarDepois("Falha no envio")
        if (mostrador == null) vigiar(6_000)
    }

    private fun liberar() {
        h.removeCallbacks(estourou)
        falhas = 0; pronta = true
        aoMudar("Pulseira conectada", true)
    }

    private val retorno = object : BluetoothGattCallback() {
        // O aviso de MTU pode chegar duas vezes (a pulseira tambem negocia).
        private fun procurarServicos(g: BluetoothGatt) {
            if (procurouServicos) return
            procurouServicos = true
            if (!g.discoverServices()) tentarDepois("Falha ao preparar a conexão")
        }

        private fun noPrincipal(g: BluetoothGatt, acao: () -> Unit) { h.post { if (g === gatt) acao() } }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, estado: Int) = noPrincipal(g) {
            if (estado == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                aoMudar("Conectando…", false)
                if (!g.requestMtu(247)) procurarServicos(g)
            } else if (estado == BluetoothProfile.STATE_DISCONNECTED || status != 0) {
                tentarDepois("Conexão perdida")
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, novo: Int, status: Int) = noPrincipal(g) {
            if (status == BluetoothGatt.GATT_SUCCESS) mtu = novo
            procurarServicos(g)
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = noPrincipal(g) {
            if (preparou) return@noPrincipal
            preparou = true
            if (status != BluetoothGatt.GATT_SUCCESS || car(AUTH) == null) tentarDepois("A pulseira não mostrou seus serviços")
            else ouvir(AUTH) { tentarDepois("Falha ao preparar a conexão") }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = noPrincipal(g) {
            if (d.characteristic.uuid == CONTROLE) liberar()
            else if (!autenticar(byteArrayOf(2, 0))) tentarDepois("Falha ao autenticar")
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, v: ByteArray) = noPrincipal(g) {
            if (c.uuid == CONTROLE) { respostaMostrador(v); return@noPrincipal }
            if (c.uuid != AUTH || v.size < 3 || v[0] != 0x10.toByte()) return@noPrincipal
            when (v[1].toInt()) {
                2 -> if (v.size < 19 || !autenticar(Protocolo.responderDesafio(conf.chave, v))) tentarDepois("Falha ao autenticar")
                3 -> if (v[2].toInt() == 1) {
                    g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                    ouvir(CONTROLE) { liberar() }
                } else {
                    ligada = false
                    h.removeCallbacks(estourou)
                    fechar()
                    aoMudar("Chave recusada pela pulseira", false)
                }
            }
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, v: ByteArray, status: Int) = noPrincipal(g) {
            if (c.uuid != BATERIA) return@noPrincipal
            if (mostrador == null) h.removeCallbacks(estourou) else vigiar(20_000)
            ocupado = false
            if (status == BluetoothGatt.GATT_SUCCESS && v.size > 1 && v[1] in 0..100) aoLerBateria(v[1].toInt())
            escrever()
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) = noPrincipal(g) {
            if (c.uuid == AUTH) return@noPrincipal
            if (mostrador == null) h.removeCallbacks(estourou) else vigiar(20_000)
            ocupado = false
            if (c.uuid == RELOGIO) Log.d("SobreVia", "hora escrita, status $status")
            if (status != BluetoothGatt.GATT_SUCCESS) { tentarDepois("Falha no envio"); return@noPrincipal }
            escrever()
        }
    }

    companion object {
        private fun h16(s: String) = UUID.fromString("0000$s-0000-1000-8000-00805f9b34fb")
        private fun huami(s: String) = UUID.fromString("0000$s-0000-3512-2118-0009af100700")
        private val CCCD = h16("2902")
        private val RELOGIO = h16("2a2b")
        private val BATERIA = huami("0006")
        private val AUTH = huami("0009")
        private val CHUNK = huami("0020")
        private val CONFIG = huami("0003")
        private val CONTROLE = huami("1531")
        private val DADOS = huami("1532")
    }
}
