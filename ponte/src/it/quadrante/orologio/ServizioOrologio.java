package it.quadrante.orologio;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.IOException;

import io.github.escosis.hwtfaceswap.protocol.LinkCapabilities;
import io.github.escosis.hwtfaceswap.protocol.RebindPolicy;
import io.github.escosis.hwtfaceswap.store.SafeLog;
import io.github.escosis.hwtfaceswap.store.SecureStore;
import io.github.escosis.hwtfaceswap.transport.WatchConnection;
import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Stile;
import it.quadrante.ponte.Deposito;
import it.quadrante.ponte.Notifiche;
import it.quadrante.ponte.PaginaPrincipale;

/**
 * Rimanda all'orologio il quadrante a ogni lettura, dividendo l'orologio con Huawei Health in uno di due modi:
 * <ul>
 * <li>da solo: tiene il collegamento e, quando l'utente vuole Huawei Health, glielo cede; lo riprende appena
 * Huawei Health lo lascia;</li>
 * <li>insieme: Huawei Health resta collegata e l'app entra in Bluetooth LE solo per i secondi dell'invio.
 * Si attiva soltanto se la prova sull'orologio dell'utente è riuscita.</li>
 * </ul>
 * Tutto lo stato è toccato solo dal thread del protocollo ({@link WatchConnection#execute}).
 */
public final class ServizioOrologio extends Service implements WatchConnection.Listener {

    private static final String TAG = "PonteQuadrante";
    private static final String DATO = "dato", PROVA = "prova", FERMA = "ferma", RIABBINA = "riabbina", CODICE = "codice",
            INSIEME = "insieme", CEDI = "cedi", RIPRENDI = "riprendi", NOTIFICA = "notifica";
    private static final String CANALE = "vivo", CANALE_AVVISI = "vivo-avvisi";
    /** Attesa fra un tentativo di collegamento fallito e il successivo, in secondi. */
    private static final int[] ATTESE = {15, 30, 60, 120, 300};
    /** AAPS manda glicemia, IOB e boli in messaggi separati: si aspetta che arrivino tutti. */
    private static final long ASSESTAMENTO = 8_000;

    /** Dopo aver ceduto l'orologio, tempo lasciato a Huawei Health per collegarsi. */
    public static volatile long respiro = 3 * Archivio.MINUTO;

    // Lette dalla pagina principale
    public static volatile String stato = "";
    public static volatile String problema = "";
    public static volatile boolean chiedeCodice, chiedeRiabbina;

    private WatchConnection filo;
    private SafeLog registro;
    private InvioFoto foto;
    private Guardia guardia;
    private PowerManager.WakeLock sveglia;
    private boolean prova, collegando, inAttesa, provaInsieme, cedendo;
    private int falliti, inviiFalliti, chiaviRifiutate, turno, numeroNotifica;
    private final java.util.ArrayDeque<byte[]> daNotificare = new java.util.ArrayDeque<>();
    private String inviata = "";

    // ---- comandi ----

    public static SharedPreferences scelte(Context c) {
        return c.getSharedPreferences("orologio", Context.MODE_PRIVATE);
    }

    public static boolean attivo(Context c) {
        return scelte(c).getBoolean("attivo", false);
    }

    public static boolean consentito(Context c) {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    /** Da chiamare a ogni dato di AAPS. */
    public static void dato(Context c) {
        if (attivo(c)) avvia(c, DATO, null);
    }

    public static void prova(Context c) {
        avvia(c, PROVA, null);
    }

    public static void attiva(Context c, boolean si) {
        scelte(c).edit().putBoolean("attivo", si).apply();
        avvia(c, si ? DATO : FERMA, null);
    }

    /** Vero se la prova con Huawei Health aperta è riuscita su questo orologio. */
    public static boolean insieme(Context c) {
        return scelte(c).getBoolean("insieme", false);
    }

    /** Vero mentre l'orologio è lasciato a Huawei Health. */
    public static boolean ceduto(Context c) {
        return scelte(c).getLong("ceduto", 0) > 0;
    }

    /** Vero se l'orologio può ricevere notifiche solo da questa app. */
    public static boolean esclusivo(Context c) {
        return attivo(c) && !insieme(c) && !ceduto(c);
    }

    public static void soloTurni(Context c) {
        scelte(c).edit().remove("insieme").apply();
        dato(c);
    }

    /** Vero se l'app può accorgersi da sola che Huawei Health è stata aperta. */
    public static boolean turniAutomatici(Context c) {
        return Guardia.concessa(c);
    }

    public static void provaInsieme(Context c) {
        avvia(c, INSIEME, null);
    }

    public static void cedi(Context c) {
        avvia(c, CEDI, null);
    }

    public static void riprendi(Context c) {
        avvia(c, RIPRENDI, null);
    }

    public static void notifica(Context c, String titolo, String mittente, String testo, String pacchetto) {
        avvia(c, new Intent(c, ServizioOrologio.class).setAction(NOTIFICA).putExtra("titolo", titolo)
                .putExtra("mittente", mittente).putExtra("testo", testo).putExtra("pacchetto", pacchetto));
    }

    public static void riabbina(Context c) {
        avvia(c, RIABBINA, null);
    }

    public static void codice(Context c, String testo) {
        avvia(c, CODICE, testo);
    }

    private static void avvia(Context c, String azione, String testo) {
        avvia(c, new Intent(c, ServizioOrologio.class).setAction(azione).putExtra("testo", testo));
    }

    private static void avvia(Context c, Intent i) {
        if (!consentito(c) || scelte(c).getString("mac", "").isEmpty()) return;
        try {
            c.startForegroundService(i);
        } catch (IllegalStateException | SecurityException e) {
            // Succede in secondo piano se la batteria non è "senza restrizioni".
            problema = "Android ha bloccato l'avvio: togli le restrizioni batteria";
            Log.w(TAG, "Servizio non avviato", e);
        }
    }

    // ---- ciclo di vita ----

    @Override
    public void onCreate() {
        super.onCreate();
        registro = new SafeLog(this);
        filo = new WatchConnection(this, new SecureStore(this), registro);
        filo.setListener(this);
        foto = new InvioFoto(new InvioFoto.Filo() {
            @Override
            public void controllo(int servizio, int comando, byte[] corpo) throws IOException {
                filo.sendControl(servizio, comando, corpo);
            }

            @Override
            public void pezzo(byte[] corpo, boolean cifrato) throws IOException {
                filo.sendFile(0x06, corpo, cifrato);
            }

            @Override
            public void dopo(Runnable r, long ms) {
                filo.delay(r, ms);
            }
        });
        sveglia = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ponte:orologio");
        sveglia.setReferenceCounted(false);
        guardia = new Guardia(this, () -> filo.execute(() -> {
            if (!esclusivo(this) || cedendo) return;
            Log.i(TAG, "Huawei Health aperta dall'utente");
            cedi();
        }));
        guardia.avvia();
        InoltroNotifiche.assicura(this);
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        try {
            startForeground(2, notifica(stato.isEmpty() ? "Avvio" : stato), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (IllegalStateException | SecurityException e) {
            // Riavvio in secondo piano senza esenzione batteria, o permesso Bluetooth revocato: riproverà al prossimo dato.
            Log.w(TAG, "Servizio non avviabile ora", e);
            stopSelf();
            return START_NOT_STICKY;
        }
        String azione = i == null || i.getAction() == null ? DATO : i.getAction();
        if (!azione.equals(NOTIFICA)) sveglia.acquire(120_000);
        else if (!sveglia.isHeld()) sveglia.acquire(10_000);
        String testo = i == null ? null : i.getStringExtra("testo");
        if (azione.equals(NOTIFICA)) {
            byte[] m = componi(i);
            filo.execute(() -> accoda(m));
        } else {
            filo.execute(() -> esegui(azione, testo));
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        guardia.ferma();
        filo.termina();
        if (sveglia.isHeld()) sveglia.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    private void esegui(String azione, String testo) {
        switch (azione) {
            case FERMA:
                scelte(this).edit().remove("ceduto").apply();
                spegni("Quadrante dal vivo disattivato");
                break;
            case INSIEME:
                scelte(this).edit().remove("insieme").remove("ceduto").apply();
                filo.disconnect();
                filo.post(() -> { // dopo la chiusura del collegamento esclusivo, già in coda
                    provaInsieme = prova = true;
                    collegando = false;
                    falliti = inviiFalliti = 0;
                    inviata = problema = "";
                    mostra("Prova di convivenza…");
                    avanza();
                });
                break;
            case CEDI:
                cedi();
                break;
            case RIPRENDI:
                scelte(this).edit().remove("ceduto").apply();
                falliti = 0;
                problema = "";
                avanza();
                break;
            case PROVA:
                scelte(this).edit().remove("ceduto").apply();
                prova = true;
                falliti = inviiFalliti = 0;
                problema = "";
                avanza();
                break;
            case CODICE:
                filo.submitPin(filo.epoch(), testo);
                break;
            case RIABBINA:
                chiedeRiabbina = false;
                problema = "";
                prova = true;
                falliti = chiaviRifiutate = 0;
                filo.rebind(mac(), provaInsieme || insieme(this));
                break;
            default:
                if (ceduto(this) && (guardia.davanti
                        || System.currentTimeMillis() - scelte(this).getLong("ceduto", 0) < respiro)) return;
                if (cedendo) return;
                if (!filo.ready() && !insieme(this)) {
                    avanza();
                } else if (!inAttesa) {
                    inAttesa = true;
                    filo.delay(() -> {
                        inAttesa = false;
                        avanza();
                    }, ASSESTAMENTO);
                }
                break;
        }
    }

    /** Fa il passo successivo possibile: collegarsi, inviare o programmare la scadenza. */
    private void avanza() {
        if (!attivo(this) && !prova) {
            spegni(stato);
            return;
        }
        if (chiedeRiabbina || chiedeCodice || cedendo) return;
        long adesso = System.currentTimeMillis();
        Dati d = Deposito.apri(this).istantanea(adesso);
        int stile = Notifiche.stile(this);
        String firma = Quadro.firma(d, stile, adesso);
        boolean invariato = !prova && firma.equals(inviata);
        if (!filo.ready()) {
            if (insieme(this) && invariato) {
                programmaScadenza(d, adesso);
            } else if (!collegando) {
                collegando = true;
                filo.connect(mac(), provaInsieme || insieme(this), null);
            }
            return;
        }
        if (foto.occupato()) return; // a fine invio si ripassa di qui
        smaltisci();
        if (invariato) {
            programmaScadenza(d, adesso);
            if (insieme(this)) filo.disconnect(); // l'orologio torna a Huawei Health
            return;
        }
        mostra("Invio del quadrante…");
        foto.invia(new Quadro(this, stile, d, adesso, null), (riuscito, messaggio) -> {
            if (riuscito) inviato(firma, d);
            else nonInviato(messaggio);
        });
    }

    /** Un solo tentativo programmato alla volta: il più recente sostituisce i precedenti. */
    private void riprova(long ms) {
        int mio = ++turno;
        filo.delay(() -> {
            if (mio == turno) avanza();
        }, ms);
    }

    private void inviato(String firma, Dati d) {
        inviata = firma;
        inviiFalliti = 0;
        problema = "";
        long adesso = System.currentTimeMillis();
        scelte(this).edit().putLong("inviata", adesso).apply();
        mostra("Quadrante aggiornato alle " + android.text.format.DateFormat.format("HH:mm", adesso));
        Log.i(TAG, "Quadrante inviato: " + firma);
        prova = false;
        registro.record("GALLERIA_IMPOSTAZIONI", foto.descrizione);
        if (provaInsieme) {
            provaInsieme = false;
            scelte(this).edit().putBoolean("insieme", true).apply();
            stato = "Convivenza riuscita: Huawei Health può restare aperta";
        }
        if (attivo(this)) avanza();
        else if (insieme(this)) spegni(stato);
        else spegni("Prova inviata alle " + android.text.format.DateFormat.format("HH:mm", adesso));
    }

    private void nonInviato(String messaggio) {
        if (provaInsieme) {
            // Se è caduto il collegamento, ci pensa l'avviso di collegamento fallito.
            if (filo.ready()) fallito("CONVIVENZA_INVIO " + messaggio);
            return;
        }
        problema = messaggio;
        registro.record("FOTO_NON_INVIATA", messaggio);
        Log.w(TAG, "Quadrante non inviato: " + messaggio);
        if (messaggio.startsWith("Spazio") || messaggio.startsWith("Troppi")) {
            // Insistere riempirebbe la memoria dell'orologio.
            scelte(this).edit().putBoolean("attivo", false).apply();
            avvisa(messaggio + ". Quadrante dal vivo sospeso.");
            spegni("Sospeso");
        } else if (++inviiFalliti >= 3 && prova && !attivo(this)) {
            spegni("Prova non riuscita");
        } else if (filo.ready()) {
            mostra("Invio non riuscito, riprovo");
            riprova(inviiFalliti < 3 ? 15_000 : 5 * Archivio.MINUTO);
        }
    }

    /** Alla scadenza della lettura l'immagine al polso va barrata anche se non arrivano altri dati. */
    private void programmaScadenza(Dati d, long adesso) {
        PendingIntent p = PendingIntent.getForegroundService(this, 3,
                new Intent(this, ServizioOrologio.class).setAction(DATO), PendingIntent.FLAG_IMMUTABLE);
        AlarmManager a = getSystemService(AlarmManager.class);
        long quando = d.bgTempo + Stile.SCADENZA + 1_000;
        if (quando <= adesso) a.cancel(p);
        // La sveglia precisa è concessa alle app senza restrizioni batteria.
        else if (a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        if (sveglia.isHeld()) sveglia.release();
    }

    /** Prima di lasciare l'orologio toglie la glicemia: con Huawei Health al comando nessuno la aggiornerebbe. */
    private void cedi() {
        scelte(this).edit().putLong("ceduto", System.currentTimeMillis()).apply();
        problema = "";
        if (!filo.ready() || foto.occupato()) {
            ceduto();
            return;
        }
        cedendo = true;
        long adesso = System.currentTimeMillis();
        foto.invia(new Quadro(this, Notifiche.stile(this), Dati.vuoti(adesso), adesso, "quadrante in pausa"), (r, t) -> ceduto());
    }

    private void ceduto() {
        cedendo = false;
        collegando = false;
        inviata = "";
        filo.disconnect();
        mostra("In pausa: l'orologio è di Huawei Health");
        Log.i(TAG, "Orologio ceduto a Huawei Health");
    }

    // ---- notifiche verso l'orologio ----

    private byte[] componi(Intent i) {
        try {
            return Messaggi.notifica(++numeroNotifica, i.getStringExtra("titolo"), i.getStringExtra("mittente"),
                    i.getStringExtra("testo"), i.getStringExtra("pacchetto"), System.currentTimeMillis());
        } catch (IOException e) {
            return null;
        }
    }

    private void accoda(byte[] m) {
        if (m == null) return;
        if (daNotificare.size() >= 10) daNotificare.poll();
        daNotificare.add(m);
        if (filo.ready() && !foto.occupato()) smaltisci();
        else avanza();
    }

    /** Mai durante l'invio dell'immagine: le due cose non si mescolano. */
    private void smaltisci() {
        while (!daNotificare.isEmpty()) {
            try {
                filo.sendControl(Messaggi.SERVIZIO, Messaggi.COMANDO, daNotificare.peek());
            } catch (IOException e) {
                return;
            }
            daNotificare.poll();
        }
    }

    private void spegni(String messaggio) {
        prova = provaInsieme = cedendo = collegando = chiedeCodice = chiedeRiabbina = false;
        inviata = "";
        stato = messaggio;
        filo.disconnect();
        stopSelf();
    }

    private String mac() {
        return scelte(this).getString("mac", "");
    }

    // ---- collegamento ----

    @Override
    public void onConnection(String codice, String dettaglio, boolean pronto, boolean inCorso, int riabbinamenti, long epoca) {
        collegando = inCorso;
        switch (codice) {
            case "IDLE":
                return;
            case "AGREEMENT_CONFIRM":
                // Dichiarerebbe all'orologio l'accettazione di condizioni Huawei: non spetta all'app.
                filo.respondAgreements(epoca, false);
                return;
            case "CONNECTING":
            case "SYSTEM_PAIRING":
                mostra("Collegamento all'orologio…");
                return;
            case "PIN_INPUT":
            case "REBIND_CONFIRM":
                return;
            case "FAILED":
                fallito(dettaglio);
                return;
            default:
                if (!pronto) mostra("Collegato, controllo le chiavi…");
        }
    }

    private void fallito(String codice) {
        if (provaInsieme) {
            if (falliti++ < 2) {
                riprova(2_000);
                return;
            }
            Log.w(TAG, "Convivenza non riuscita: " + codice);
            registro.record("CONVIVENZA", "riuscita=false codice=" + codice);
            provaInsieme = prova = false;
            falliti = 0;
            filo.disconnect();
            problema = "Con Huawei Health aperta il tuo orologio rifiuta un secondo collegamento. Usa i turni";
            if (attivo(this)) {
                // Huawei Health è aperta: l'orologio è suo finché non lo lascia.
                scelte(this).edit().putLong("ceduto", System.currentTimeMillis()).apply();
                mostra("In pausa: l'orologio è di Huawei Health");
            } else {
                spegni("Convivenza non riuscita");
            }
            return;
        }
        if (ceduto(this)) {
            // Huawei Health è ancora collegata: si riprova alla prossima lettura, senza allarmare.
            collegando = false;
            filo.disconnect();
            mostra("In pausa: l'orologio è di Huawei Health");
            return;
        }
        problema = spiega(codice);
        chiedeCodice = false;
        Log.w(TAG, "Collegamento fallito: " + codice);
        if (!attivo(this) && !prova) return;
        if (RebindPolicy.savedKeyRejection(codice) && ++chiaviRifiutate >= 2) {
            onRebind("");
            return;
        }
        if (!attivo(this) && falliti >= 2) {
            spegni("Prova non riuscita");
            return;
        }
        int attesa = ATTESE[Math.min(falliti++, ATTESE.length - 1)];
        mostra("Orologio non collegato, riprovo");
        riprova(attesa * 1000L);
    }

    @Override
    public void onReady(long epoca, LinkCapabilities c) {
        collegando = false;
        falliti = chiaviRifiutate = 0;
        problema = "";
        if (ceduto(this)) {
            scelte(this).edit().remove("ceduto").apply();
            Log.i(TAG, "Orologio ripreso");
        }
        registro.record("GALLERIA", "leggi=" + c.hasCommand(0x27, 8) + " scrivi=" + c.hasCommand(0x27, 9));
        // Mentre il collegamento mancava, Huawei Health può aver cambiato quadrante o foto.
        if (!insieme(this)) inviata = "";
        avanza();
    }

    @Override
    public void onPacket(long epoca, int servizio, int comando, byte[] corpo, boolean cifrato) {
        if (servizio == 0x27 || servizio == 0x28) foto.ricevi(servizio, comando, corpo);
    }

    @Override
    public boolean expectsClassicWatchfacePacket(long epoca, int servizio, int comando) {
        return true;
    }

    @Override
    public void onClosed(long epoca, String motivo) {
        foto.interrotto("Collegamento interrotto");
    }

    @Override
    public void onPin(boolean serve, String messaggio) {
        chiedeCodice = serve;
        if (serve) avvisa("Scrivi nell'app il codice mostrato dall'orologio");
    }

    @Override
    public void onRebind(String messaggio) {
        chiedeRiabbina = true;
        collegando = false;
        problema = "L'orologio non riconosce più la chiave di questa app: tocca Abbina di nuovo";
        avvisa("L'orologio chiede un nuovo abbinamento: apri l'app");
        filo.disconnect(); // aspetta la scelta senza insistere
    }

    private static String spiega(String codice) {
        if (codice.startsWith("BLUETOOTH_DISABLED")) return "Il Bluetooth del telefono è spento";
        if (codice.startsWith("BLUETOOTH_PERMISSION")) return "Manca il permesso Bluetooth";
        if (codice.startsWith("RFCOMM_CONNECT") || codice.startsWith("CONNECTION_STAGE_TIMEOUT_CONNECTING"))
            return "L'orologio non accetta il collegamento: di solito è ancora occupato da Huawei Health, oppure è lontano";
        if (codice.startsWith("CONNECTION_STAGE_TIMEOUT"))
            return "L'orologio non risponde: chiudi Huawei Health e riavvia l'orologio (" + codice.substring(25) + ")";
        if (codice.startsWith("GATT_"))
            return "L'orologio non si è fatto trovare in Bluetooth LE (" + codice + ")";
        if (codice.startsWith("RFCOMM")) return "Collegamento interrotto";
        if (codice.startsWith("SYSTEM_PAIRING")) return "Abbinamento Bluetooth non completato";
        return "Collegamento rifiutato (" + codice + ")";
    }

    // ---- notifiche ----

    private void mostra(String testo) {
        if (testo.equals(stato)) return;
        stato = testo;
        getSystemService(NotificationManager.class).notify(2, notifica(testo));
    }

    private Notification notifica(String testo) {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANALE,
                "Quadrante dal vivo", NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(this, CANALE)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Quadrante dal vivo")
                .setContentText(testo)
                .setContentIntent(apri())
                .setOngoing(true)
                .addAction(esclusivo(this) ? azione("Passa a Huawei Health", "cedi")
                        : ceduto(this) ? azione("Riprendi il quadrante", "riprendi") : null)
                .build();
    }

    private void avvisa(String testo) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE_AVVISI,
                "Quadrante dal vivo: serve il tuo intervento", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(3, new Notification.Builder(this, CANALE_AVVISI)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Quadrante dal vivo")
                .setContentText(testo)
                .setStyle(new Notification.BigTextStyle().bigText(testo))
                .setContentIntent(apri())
                .setAutoCancel(true)
                .build());
    }

    /** Passa dalla pagina principale perché solo lei può aprire Huawei Health. */
    private Notification.Action azione(String nome, String comando) {
        return new Notification.Action.Builder(null, nome, PendingIntent.getActivity(this, comando.hashCode(),
                new Intent(this, PaginaPrincipale.class).setAction(comando).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE)).build();
    }

    private PendingIntent apri() {
        return PendingIntent.getActivity(this, 0, new Intent(this, PaginaPrincipale.class), PendingIntent.FLAG_IMMUTABLE);
    }

    /** Diario tecnico senza indirizzi, chiavi o glicemie, da condividere se qualcosa non va. */
    public static String diagnosi(Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), "diagnostics/connection.log");
            return "Ponte Quadrante, " + stato + " " + problema + "\n"
                    + (f.exists() ? new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8") : "nessun collegamento");
        } catch (IOException e) {
            return "Diario illeggibile: " + e;
        }
    }
}
