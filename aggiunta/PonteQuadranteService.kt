package app.aaps.plugins.sync.wear.wearintegration

import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.SystemClock
import app.aaps.core.interfaces.db.PersistenceLayer
import app.aaps.core.interfaces.di.injectMetroMembers
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.interfaces.rx.bus.RxBus
import app.aaps.core.interfaces.rx.collectResilient
import app.aaps.core.interfaces.rx.events.EventMobileToWear
import app.aaps.core.interfaces.rx.weardata.EventData
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

/**
 * Lets the app "Ponte Quadrante" on the same phone ask for what a Wear OS watch can ask: a temporary target, and the
 * result of the bolus calculator to read.
 *
 * It adds no therapy logic. A request becomes the same [EventData] a Wear OS watch sends, so AAPS checks the
 * "Wear control" switch, the limits and the loop state, and writes the text to confirm.
 *
 * What it must never do is deliver insulin or record carbs. So:
 *  - only [CHIEDI_TARGET], [CHIEDI_FINE] and [CHIEDI_CALCOLO] are accepted, one at a time;
 *  - only a prepared temporary target can be confirmed. The calculator's answer is text, its return command is dropped;
 *  - a confirmation needs the token created here for that one answer; it works once and for [VALIDITA] ms;
 *  - the caller is recognised by the certificate it is signed with, not by its name.
 */
class PonteQuadranteService : Service() {

    @Inject lateinit var aapsLogger: AAPSLogger
    @Inject lateinit var rxBus: RxBus
    @Inject lateinit var persistenceLayer: PersistenceLayer

    private class Richiesta(val id: Int, val cosa: Int, val a: Messenger, val bersaglio: Double, val minuti: Int)
    private class Proposta(val gettone: String, val comando: EventData.ActionTempTargetConfirmed, val richiesta: Richiesta, val nata: Long)

    // Everything below runs on the main thread: the Messenger's handler and the scope both use it.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var inCorso: Richiesta? = null
    private var proposta: Proposta? = null
    private var attesa: Job? = null
    private var errore: String? = null

    /** Until then a late answer to a request already given up could be taken for the answer to a new one. */
    private var sospesoFino = 0L

    private val messenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (!conosciuto(msg.sendingUid)) {
                aapsLogger.error(LTag.WEAR, "Ponte Quadrante: caller ${msg.sendingUid} refused")
                return
            }
            val a = msg.replyTo ?: return
            when (msg.what) {
                CHIEDI_TARGET, CHIEDI_FINE, CHIEDI_CALCOLO -> chiedi(Richiesta(msg.arg1, msg.what, a, msg.data.getDouble(BERSAGLIO, 0.0), msg.data.getInt(MINUTI, 0)), msg.data.getInt(GRAMMI, 0))
                CONFERMA                                   -> conferma(msg.arg1, a, msg.data.getString(GETTONE))
                PRESENTE                                   -> rispondi(a, PRESENTE, msg.arg1, Bundle())
            }
        }
    })

    override fun onCreate() {
        injectMetroMembers(this)
        super.onCreate()
        rxBus.toFlow(EventMobileToWear::class)
            .collectResilient(scope, aapsLogger, LTag.WEAR, start = CoroutineStart.UNDISPATCHED) { arrivata(it.payload) }
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun conosciuto(uid: Int): Boolean =
        packageManager.getPackagesForUid(uid)?.contains(PONTE) == true &&
            packageManager.hasSigningCertificate(uid, CERTIFICATO, PackageManager.CERT_INPUT_SHA256)

    private fun chiedi(r: Richiesta, grammi: Int) {
        if (inCorso != null) {
            esito(r, false, "Un'altra richiesta è in corso")
            return
        }
        if (SystemClock.elapsedRealtime() < sospesoFino) {
            esito(r, false, "AAPS non ha risposto alla richiesta di prima: riprova fra un minuto")
            return
        }
        val comando: EventData = when (r.cosa) {
            CHIEDI_TARGET -> {
                if (r.bersaglio !in 80.0..200.0 || r.minuti !in 5..480) {
                    esito(r, false, "Valori fuori dai limiti")
                    return
                }
                EventData.ActionTempTargetPreCheck(EventData.ActionTempTargetPreCheck.TempTargetCommand.MANUAL, true, r.minuti, r.bersaglio, r.bersaglio)
            }

            CHIEDI_FINE   -> EventData.ActionTempTargetPreCheck(EventData.ActionTempTargetPreCheck.TempTargetCommand.CANCEL)

            else          -> {
                if (grammi !in 1..150) {
                    esito(r, false, "Valori fuori dai limiti")
                    return
                }
                EventData.ActionWizardPreCheck(grammi, 100)
            }
        }
        proposta = null
        inCorso = r
        attesa = scope.launch {
            delay(ATTESA_RISPOSTA)
            if (inCorso === r) {
                inCorso = null
                sospesoFino = SystemClock.elapsedRealtime() + VALIDITA
                esito(r, false, "AAPS non ha risposto. Non è stato cambiato niente.")
            }
        }
        aapsLogger.debug(LTag.WEAR, "Ponte Quadrante: request ${r.cosa}")
        rxBus.send(comando.also { it.sourceNodeId = PONTE })
    }

    /** What AAPS sends to the watch: the answer to our request is the first [EventData.ConfirmAction] after it. */
    private fun arrivata(e: EventData) {
        if (e !is EventData.ConfirmAction) return
        val testo = (listOf(e.message) + e.lines.map { it.text }).filter { it.isNotBlank() }.joinToString("\n")
        val r = inCorso
        if (r == null) {
            if (e.returnCommand is EventData.Error) errore = testo
            return
        }
        val ritorno = e.returnCommand
        // An answer to something else, for instance a real Wear OS watch used at the same time.
        val nostra = ritorno is EventData.Error || when (r.cosa) {
            CHIEDI_CALCOLO -> ritorno is EventData.ActionWizardConfirmed
            else           -> ritorno is EventData.ActionTempTargetConfirmed
        }
        if (!nostra) return
        attesa?.cancel()
        inCorso = null
        if (ritorno is EventData.ActionTempTargetConfirmed) {
            val p = Proposta(UUID.randomUUID().toString(), ritorno, r, System.currentTimeMillis())
            proposta = p
            rispondi(r.a, PROPOSTA, r.id, Bundle().apply {
                putString(TITOLO, e.title)
                putString(TESTO, testo)
                putString(GETTONE, p.gettone)
                putInt(SECONDI, (VALIDITA / 1000).toInt())
            })
        } else if (ritorno is EventData.Error) {
            esito(r, false, testo)
        } else {
            // The calculator: text only. The prepared bolus is dropped here and nobody can confirm it.
            rispondi(r.a, PROPOSTA, r.id, Bundle().apply {
                putString(TITOLO, e.title)
                putString(TESTO, testo)
            })
        }
    }

    private fun conferma(id: Int, a: Messenger, gettone: String?) {
        val p = proposta
        proposta = null // once, whatever happens next
        val r = Richiesta(id, CONFERMA, a, p?.richiesta?.bersaglio ?: 0.0, p?.richiesta?.minuti ?: 0)
        if (p == null || gettone != p.gettone || System.currentTimeMillis() - p.nata !in 0..VALIDITA) {
            esito(r, false, "Proposta scaduta. Non è stato cambiato niente.")
            return
        }
        errore = null
        rxBus.send(p.comando.also { it.sourceNodeId = PONTE })
        // AAPS answers only when it fails, so success is read back from its database.
        scope.launch {
            repeat(20) {
                delay(500)
                errore?.let {
                    esito(r, false, it)
                    return@launch
                }
                val tt = persistenceLayer.getTemporaryTargetActiveAt(System.currentTimeMillis())
                val fatto = if (p.richiesta.cosa == CHIEDI_FINE) tt == null
                else tt != null && tt.timestamp >= p.nata && abs(tt.lowTarget - r.bersaglio) < 1.0 && abs(tt.duration / 60_000 - r.minuti) <= 1
                if (fatto) {
                    esito(r, true, if (tt == null) "Target temporaneo annullato" else "Target ${r.bersaglio.toInt()} per ${r.minuti} minuti")
                    return@launch
                }
            }
            esito(r, false, "Non so se è stato applicato: controlla in AAPS")
        }
    }

    private fun esito(r: Richiesta, riuscito: Boolean, testo: String) =
        rispondi(r.a, ESITO, r.id, Bundle().apply {
            putBoolean(RIUSCITO, riuscito)
            putString(TESTO, testo)
        })

    private fun rispondi(a: Messenger, cosa: Int, id: Int, dati: Bundle) {
        try {
            a.send(Message.obtain(null, cosa, id, 0).apply { data = dati })
        } catch (e: RemoteException) {
            aapsLogger.debug(LTag.WEAR, "Ponte Quadrante is gone: $e")
        }
    }

    companion object {

        private const val PONTE = "it.quadrante.ponte"

        /** SHA-256 of the certificate Ponte Quadrante is signed with. */
        private val CERTIFICATO = "bed5f06f6b9a0a3781cedeab96841c4c5dca9fcc5a1f090d31415ff7cda560cf".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        const val CHIEDI_TARGET = 1
        const val CHIEDI_FINE = 2
        const val CHIEDI_CALCOLO = 3
        const val CONFERMA = 4
        const val PRESENTE = 5
        const val PROPOSTA = 10
        const val ESITO = 11

        const val BERSAGLIO = "bersaglio"
        const val MINUTI = "minuti"
        const val GRAMMI = "grammi"
        const val GETTONE = "gettone"
        const val TITOLO = "titolo"
        const val TESTO = "testo"
        const val SECONDI = "secondi"
        const val RIUSCITO = "riuscito"

        private const val VALIDITA = 60_000L
        private const val ATTESA_RISPOSTA = 12_000L
    }
}
