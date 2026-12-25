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
import android.os.SystemClock;
import android.text.format.DateFormat;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Calendar;

import io.github.escosis.hwtfaceswap.protocol.ConnectionRecovery;
import io.github.escosis.hwtfaceswap.protocol.Core;
import io.github.escosis.hwtfaceswap.protocol.LinkCapabilities;
import io.github.escosis.hwtfaceswap.protocol.TlvView;
import io.github.escosis.hwtfaceswap.protocol.RebindPolicy;
import io.github.escosis.hwtfaceswap.store.SafeLog;
import io.github.escosis.hwtfaceswap.store.SecureStore;
import io.github.escosis.hwtfaceswap.transport.WatchConnection;
import it.quadrante.comune.Archivio;
import it.quadrante.comune.Aspetto;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Ritmo;
import it.quadrante.comune.Stile;
import it.quadrante.ponte.Deposito;
import it.quadrante.ponte.Notifiche;
import it.quadrante.ponte.PaginaPrincipale;

/**
 * Rimanda all'orologio il quadrante a ogni lettura. L'orologio accetta un solo collegamento, quindi:
 * <ul>
 * <li>convivenza (predefinita): a ogni lettura l'app prende l'orologio per pochi secondi, cambia il quadrante
 * e lo lascia; Huawei Health si ricollega da sola. Ognuna delle due rinnova l'abbinamento quando tocca a lei;</li>
 * <li>esclusiva: l'app tiene l'orologio e lo cede a Huawei Health solo quando l'utente la apre.</li>
 * </ul>
 * Tutto lo stato è toccato solo dal thread del protocollo ({@link WatchConnection#execute}).
 */
public final class ServizioOrologio extends Service implements WatchConnection.Listener {

    private static final String DATO = "dato", PROVA = "prova", FERMA = "ferma", CODICE = "codice", MODO = "modo",
            CEDI = "cedi", RIPRENDI = "riprendi", NOTIFICA = "notifica", PAUSA = "pausa", FINE_PAUSA = "finePausa";
    private static final long DURATA_PAUSA = 60 * Archivio.MINUTO;
    private static final String CANALE = "vivo", CANALE_AVVISI = "vivo-avvisi";
    /** Attesa dopo un collegamento non riuscito, in secondi. */
    private static final int[] ATTESE = {15, 30, 60, 120, 300};
    /** AAPS manda glicemia, IOB e boli in messaggi separati: si aspetta che arrivino tutti. */
    private static final long ASSESTAMENTO = 8_000;
    /** Dopo aver ceduto l'orologio, tempo lasciato a Huawei Health per collegarsi. */
    public static volatile long respiro = 3 * Archivio.MINUTO;

    // Lette dalla pagina principale
    public static volatile String stato = "";
    public static volatile String problema = "";
    public static volatile boolean chiedeCodice, alLavoro;

    private WatchConnection filo;
    private SafeLog registro;
    private InvioFoto foto;
    private Guardia guardia;
    private PowerManager.WakeLock sveglia;
    private boolean passiPossibili, passiDaChiedere, aspettaPassi;
    private boolean prova, collegando, inAttesa, cedendo, rinnova, avvisato;
    private int falliti, interni, rinnovi, turno, segnali;
    /** Riparte ogni volta da un numero diverso: uno già usato potrebbe passare per una notifica vecchia. */
    private int numeroNotifica = (int) (System.currentTimeMillis() / 1000) & 0x7FFF;
    private long inizio, ultimaNotifica;
    private final ArrayDeque<byte[]> daNotificare = new ArrayDeque<>();
    private String inviata = "", aspettoPolso = "";
    /** Dati dell'immagine che è sull'orologio, null se non si sa. */
    private Dati alPolso;

    // ---- comandi ----

    public static SharedPreferences scelte(Context c) {
        return c.getSharedPreferences("orologio", Context.MODE_PRIVATE);
    }

    public static boolean attivo(Context c) {
        return scelte(c).getBoolean("attivo", false);
    }

    public static boolean insieme(Context c) {
        return scelte(c).getBoolean("convivenza", true);
    }

    /** Vero mentre, in modo esclusivo, l'orologio è lasciato a Huawei Health. */
    public static boolean ceduto(Context c) {
        return !insieme(c) && scelte(c).getLong("ceduto", 0) > 0;
    }

    /** Vero mentre Huawei Health è scollegata dall'orologio: gli avvisi di glicemia può portarli solo questa app. */
    public static boolean esclusivo(Context c) {
        return attivo(c) && !insieme(c) && !ceduto(c);
    }

    public static boolean consentito(Context c) {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean vedeHuaweiHealth(Context c) {
        return Guardia.concessa(c);
    }

    /** Da chiamare a ogni dato di AAPS. */
    public static void dato(Context c) {
        if (attivo(c)) avvia(c, DATO, null);
    }

    /** Aggiorna subito l'orologio, anche se il quadrante dal vivo è sospeso. */
    public static void prova(Context c) {
        avvia(c, PROVA, null);
    }

    public static void attiva(Context c, boolean si) {
        scelte(c).edit().putBoolean("attivo", si).remove("ceduto").apply();
        avvia(c, si ? DATO : FERMA, null);
    }

    public static void modo(Context c, boolean insieme) {
        scelte(c).edit().putBoolean("convivenza", insieme).remove("ceduto").apply();
        Diario.scrivi(c, "Modo scelto: " + (insieme ? "convivenza" : "esclusivo"));
        if (attivo(c)) avvia(c, MODO, null);
    }

    /** Ora a cui finisce la pausa chiesta dall'utente, 0 se non è in pausa. */
    public static long pausa(Context c) {
        long fino = scelte(c).getLong("pausa", 0);
        return fino > System.currentTimeMillis() ? fino : 0;
    }

    /** Per gli allenamenti: per un'ora l'app non tocca l'orologio, poi riprende da sola. */
    public static void pausa(Context c, boolean si) {
        avvia(c, si ? PAUSA : FINE_PAUSA, null);
    }

    public static void cedi(Context c) {
        avvia(c, CEDI, null);
    }

    public static void riprendi(Context c) {
        avvia(c, RIPRENDI, null);
    }

    public static void codice(Context c, String testo) {
        avvia(c, CODICE, testo);
    }

    public static void notifica(Context c, String titolo, String mittente, String testo, String pacchetto) {
        avvia(c, new Intent(c, ServizioOrologio.class).setAction(NOTIFICA).putExtra("titolo", titolo)
                .putExtra("mittente", mittente).putExtra("testo", testo).putExtra("pacchetto", pacchetto));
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
            problema = "Android ha bloccato l'avvio in secondo piano: togli le restrizioni batteria";
            Diario.scrivi(c, "Servizio non avviato: " + e);
        }
    }

    /** Stile, pagina, ore, soglie e colori: se cambiano l'immagine va rifatta. */
    static String aspetto(Context c) {
        return Notifiche.aspetto(c).firma() + "/" + Galleria.ora(c, true) + "/" + Galleria.ora(c, false);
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
            Diario.scrivi(this, "Huawei Health aperta dall'utente");
            cedi();
        }));
        guardia.avvia();
        Diario.scrivi(this, "Servizio avviato");
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        try {
            startForeground(2, notifica(stato.isEmpty() ? "Avvio" : stato), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (IllegalStateException | SecurityException e) {
            // Riavvio in secondo piano senza esenzione batteria, o permesso revocato: riproverà al prossimo dato.
            Diario.scrivi(this, "Servizio non avviabile ora: " + e);
            stopSelf();
            return START_NOT_STICKY;
        }
        String azione = i == null || i.getAction() == null ? DATO : i.getAction();
        if (azione.equals(NOTIFICA)) {
            if (!sveglia.isHeld()) sveglia.acquire(10_000);
            byte[] m = componi(i);
            filo.execute(() -> accoda(m));
        } else {
            sveglia.acquire(120_000);
            String testo = i == null ? null : i.getStringExtra("testo");
            filo.execute(() -> esegui(azione, testo));
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        guardia.ferma();
        filo.termina();
        alLavoro = false;
        if (sveglia.isHeld()) sveglia.release();
        Diario.scrivi(this, "Servizio chiuso");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    private void esegui(String azione, String testo) {
        switch (azione) {
            case FERMA:
                spegni("Sospeso");
                break;
            case PROVA:
                Diario.scrivi(this, "Aggiornamento richiesto dall'utente");
                scelte(this).edit().remove("ceduto").apply();
                prova = true;
                falliti = rinnovi = 0;
                problema = "";
                avanza();
                break;
            case MODO:
                filo.disconnect();
                filo.post(() -> { // dopo la chiusura del collegamento, già in coda
                    collegando = cedendo = false;
                    falliti = rinnovi = 0;
                    inviata = problema = "";
                    alPolso = null;
                    avanza();
                });
                break;
            case CODICE:
                filo.submitPin(filo.epoch(), testo);
                break;
            case CEDI:
                cedi();
                break;
            case PAUSA:
                scelte(this).edit().putLong("pausa", System.currentTimeMillis() + DURATA_PAUSA).apply();
                Diario.scrivi(this, "Pausa di un'ora");
                avanza();
                break;
            case FINE_PAUSA:
                scelte(this).edit().remove("pausa").apply();
                Diario.scrivi(this, "Pausa finita");
                avanza();
                break;
            case RIPRENDI:
                scelte(this).edit().remove("ceduto").apply();
                falliti = 0;
                problema = "";
                avanza();
                break;
            default:
                if (cedendo || ceduto(this) && (guardia.davanti
                        || System.currentTimeMillis() - scelte(this).getLong("ceduto", 0) < respiro)) return;
                if (inAttesa) return;
                inAttesa = true;
                filo.delay(() -> {
                    inAttesa = false;
                    avanza();
                }, inviata.isEmpty() ? 500 : ASSESTAMENTO);
                break;
        }
    }

    /** Fa il passo successivo possibile: collegarsi, inviare o programmare la scadenza. */
    private void avanza() {
        if (!attivo(this) && !prova) {
            spegni(stato);
            return;
        }
        if (chiedeCodice || cedendo || ceduto(this) && guardia.davanti) return;
        long adesso = System.currentTimeMillis();
        Dati d = Deposito.apri(this).istantanea(adesso);
        if (!prova && insieme(this) && d.previste.length > 0 && d.previste[0].t < d.bgTempo && adesso - d.bgTempo < 35_000) {
            riprova(10_000); // il loop di AAPS sta ancora calcolando la previsione di questa lettura
            return;
        }
        String aspetto = aspetto(this);
        long fino = prova ? 0 : pausa(this);
        String orario = fino == 0 ? null : DateFormat.format("HH:mm", fino).toString();
        String firma = fino > 0 ? "pausa " + fino : Quadro.firma(d, aspetto, adesso, !insieme(this));
        if (adesso - ultimaNotifica > 10 * Archivio.MINUTO) daNotificare.clear(); // un avviso vecchio confonde
        boolean invariato = !prova && daNotificare.isEmpty() && firma.equals(inviata);
        if (invariato && fino > 0) {
            mostra("In pausa fino alle " + orario);
            programma(fino, adesso);
            return;
        }
        if (!prova && !invariato && daNotificare.isEmpty() && fino == 0 && alPolso != null && aspetto.equals(aspettoPolso)) {
            String motivo = Ritmo.motivo(d, alPolso, Notifiche.soglie(this), Consumo.ritmo(this), adesso, Calendar.getInstance().get(Calendar.HOUR_OF_DAY), Consumo.carica(this));
            if (motivo == null) {
                Diario.scrivi(this, "Lettura saltata: glicemia ferma");
                programma(alPolso.bgTempo + Ritmo.LIMITE + 90_000, adesso);
                return;
            }
        }
        if (!filo.ready()) {
            if (invariato && insieme(this)) {
                programmaScadenza(d, adesso);
            } else if (insieme(this) && guardia.davanti && !prova) {
                mostra("Huawei Health è sullo schermo: aggiorno appena la chiudi");
                riprova(20_000);
            } else if (!collegando) {
                collega();
            }
            return;
        }
        if (foto.occupato()) return; // a fine invio si ripassa di qui
        smaltisci();
        if (!prova && firma.equals(inviata)) { // c'era solo un avviso da consegnare
            programmaScadenza(d, adesso);
            return;
        }
        Aspetto a = Notifiche.aspetto(this);
        if (passiDaChiedere && !a.passiOrologio && fino == 0 && chiediPassi()) return; // si ripassa di qui con la risposta
        aspettaPassi = false;
        mostra("Invio del quadrante…");
        String pausa = fino > 0 ? "in pausa fino alle " + orario : null;
        Quadro q = new Quadro(this, a, d, adesso, pausa);
        prepara(a);
        foto.invia(q, Galleria.pulisci(this), Galleria.modo(this), (riuscito, messaggio) -> {
            if (!riuscito) {
                nonInviato(messaggio);
                return;
            }
            alPolso = fino > 0 ? null : d;
            aspettoPolso = aspetto;
            inviato(firma, d);
        });
    }

    private void prepara(Aspetto a) {
        foto.senzaDato = !a.passiOrologio;
        foto.posto = Galleria.ora(this, true);
        foto.aspettoOra = Galleria.ora(this, false);
    }

    /** I passi li conta l'orologio: si chiedono a ogni collegamento, per scriverli grandi nell'immagine. */
    private boolean chiediPassi() {
        passiDaChiedere = false;
        try {
            filo.sendControl(0x07, 0x03, new byte[]{1, 0});
        } catch (IOException x) {
            return false;
        }
        aspettaPassi = true;
        int mio = turno;
        filo.delay(() -> {
            if (!aspettaPassi || mio != turno) return;
            Diario.scrivi(this, "Passi: nessuna risposta");
            avanza();
        }, 1_000);
        return true;
    }

    /** Totali di oggi, uno per tipo di attività: si sommano. */
    private void leggiPassi(byte[] corpo) {
        int passi = -1;
        try {
            TlvView.Part tutti = TlvView.first(TlvView.decode(corpo), 0x81);
            for (TlvView.Part t : TlvView.decode(tutti == null ? new byte[0] : tutti.value)) {
                TlvView.Part n = t.tag == 0x83 ? TlvView.first(TlvView.decode(t.value), 5) : null;
                if (n != null) passi = Math.max(0, passi) + (int) Core.number(n.value);
            }
        } catch (IOException x) {
            passi = -1;
        }
        if (passi >= 0 && passi < 200_000) Deposito.apri(this).passi(passi, System.currentTimeMillis());
        else Diario.scrivi(this, "Passi non leggibili: " + Core.hex(java.util.Arrays.copyOf(corpo, Math.min(corpo.length, 80))));
    }

    private void collega() {
        collegando = alLavoro = true;
        interni = segnali = 0;
        inizio = SystemClock.elapsedRealtime();
        mostra("Collegamento all'orologio…");
        // In convivenza Huawei Health ha di sicuro rinnovato l'abbinamento: la chiave salvata non vale più.
        if (insieme(this) || rinnova) {
            rinnova = false;
            filo.rebind(mac(), false);
        } else {
            filo.connect(mac(), false, null);
        }
    }

    /** Un solo tentativo programmato alla volta: il più recente sostituisce i precedenti. */
    private void riprova(long ms) {
        int mio = ++turno;
        filo.delay(() -> {
            if (mio == turno) avanza();
        }, ms);
    }

    private String secondi() {
        return String.format(java.util.Locale.ITALY, "%.1f s", (SystemClock.elapsedRealtime() - inizio) / 1000f);
    }

    private void inviato(String firma, Dati d) {
        inviata = firma;
        falliti = 0;
        problema = "";
        avvisato = prova = alLavoro = false;
        passiDaChiedere = passiPossibili;
        long adesso = System.currentTimeMillis();
        scelte(this).edit().putLong("inviata", adesso).apply();
        Consumo.invio(this);
        Galleria.ricorda(this, foto);
        Diario.scrivi(this, "Quadrante cambiato in " + secondi() + " | Galleria " + foto.descrizione + ", " + foto.galleria + " | conferma " + foto.conferma);
        mostra("Quadrante aggiornato alle " + DateFormat.format("HH:mm", adesso));
        if (!attivo(this)) {
            spegni(stato);
        } else if (insieme(this)) {
            filo.disconnect(); // l'orologio torna a Huawei Health
            if (firma.startsWith("pausa")) avanza();
            else programmaScadenza(d, adesso);
        } else {
            avanza();
        }
    }

    private void nonInviato(String messaggio) {
        Galleria.ricorda(this, foto);
        Diario.scrivi(this, "Quadrante non cambiato dopo " + secondi() + ": " + messaggio);
        if (messaggio.startsWith("Spazio") || messaggio.startsWith("Troppi")) {
            // Insistere riempirebbe la memoria dell'orologio.
            scelte(this).edit().putBoolean("attivo", false).apply();
            avvisa(messaggio + ". Aggiornamento del quadrante sospeso.");
            spegni("Sospeso");
            problema = messaggio;
            return;
        }
        if (!filo.ready()) return; // se è caduto il collegamento, se ne occupa chi lo segue
        riprovaPiuTardi(messaggio);
    }

    private void riprovaPiuTardi(String motivo) {
        problema = motivo;
        alLavoro = false;
        if (insieme(this)) filo.disconnect();
        if (!attivo(this) && falliti >= 1) {
            spegni("Aggiornamento non riuscito");
            problema = motivo;
            return;
        }
        int attesa = ATTESE[Math.min(falliti++, ATTESE.length - 1)];
        mostra("Aggiornamento non riuscito, riprovo fra " + attesa + " secondi");
        riprova(attesa * 1000L);
        if (falliti == 4 && !avvisato) {
            avvisato = true;
            avvisa("Il quadrante non si aggiorna: " + motivo);
        }
    }

    /** Alla scadenza della lettura l'immagine al polso va barrata anche se non arrivano altri dati. */
    private void programmaScadenza(Dati d, long adesso) {
        programma(d.bgTempo + Stile.SCADENZA + 1_000, adesso);
    }

    private void programma(long quando, long adesso) {
        PendingIntent p = PendingIntent.getForegroundService(this, 3,
                new Intent(this, ServizioOrologio.class).setAction(DATO), PendingIntent.FLAG_IMMUTABLE);
        AlarmManager a = getSystemService(AlarmManager.class);
        if (quando <= adesso) a.cancel(p);
        // La sveglia precisa è concessa alle app senza restrizioni batteria.
        else if (a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        if (sveglia.isHeld()) sveglia.release();
    }

    private void spegni(String messaggio) {
        prova = cedendo = collegando = chiedeCodice = alLavoro = false;
        inviata = "";
        alPolso = null;
        stato = messaggio;
        filo.disconnect();
        stopSelf();
    }

    private String mac() {
        return scelte(this).getString("mac", "");
    }

    // ---- modo esclusivo: l'orologio passa a Huawei Health e torna ----

    /** Prima di lasciare l'orologio toglie la glicemia: con Huawei Health al comando nessuno la aggiornerebbe. */
    private void cedi() {
        scelte(this).edit().putLong("ceduto", System.currentTimeMillis()).apply();
        problema = "";
        if (!filo.ready() || foto.occupato()) {
            lasciato();
            return;
        }
        cedendo = true;
        inizio = SystemClock.elapsedRealtime();
        long adesso = System.currentTimeMillis();
        prepara(Notifiche.aspetto(this));
        foto.invia(new Quadro(this, Notifiche.aspetto(this), Dati.vuoti(adesso), adesso, "quadrante in pausa"),
                Galleria.pulisci(this), Galleria.modo(this), (r, t) -> {
                    if (r) Galleria.ricorda(this, foto);
                    lasciato();
                });
    }

    private void lasciato() {
        cedendo = collegando = alLavoro = false;
        inviata = "";
        alPolso = null;
        filo.disconnect();
        mostra("In pausa: l'orologio è di Huawei Health");
        Diario.scrivi(this, "Orologio ceduto a Huawei Health");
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
        ultimaNotifica = System.currentTimeMillis();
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
            Diario.scrivi(this, "Notifica mandata direttamente all'orologio");
        }
    }

    // ---- collegamento ----

    @Override
    public void onConnection(String codice, String dettaglio, boolean pronto, boolean inCorso, int riabbinamenti, long epoca) {
        collegando = inCorso;
        switch (codice) {
            case "AGREEMENT_CONFIRM":
                // Dichiarerebbe all'orologio l'accettazione di condizioni Huawei: non spetta all'app.
                filo.respondAgreements(epoca, false);
                break;
            case "FAILED":
                fallito(dettaglio);
                break;
            case "PIN_REQUEST":
                mostra("Rinnovo dell'abbinamento…");
                break;
            default:
                break;
        }
    }

    private void fallito(String codice) {
        chiedeCodice = false;
        // Il primo tentativo cade quasi sempre se Huawei Health ha l'orologio; il collegamento ne fa altri due da solo.
        if (ConnectionRecovery.retryable(codice) && interni < ConnectionRecovery.MAX_ATTEMPTS) {
            interni++;
            collegando = true;
            Diario.scrivi(this, "Tentativo " + interni + " respinto dopo " + secondi() + ": " + codice.split(" ")[0]);
            return;
        }
        Diario.scrivi(this, "Collegamento non riuscito dopo " + secondi() + ": " + codice);
        if (!attivo(this) && !prova) return;
        if (RebindPolicy.savedKeyRejection(codice) && rinnovi++ < 2) {
            rinnova = true;
            riprova(1_000);
            return;
        }
        if (ceduto(this)) {
            // Huawei Health è ancora collegata: si riprova alla prossima lettura, senza allarmare.
            alLavoro = false;
            filo.disconnect();
            mostra("In pausa: l'orologio è di Huawei Health");
            return;
        }
        riprovaPiuTardi(spiega(codice));
    }

    @Override
    public void onReady(long epoca, LinkCapabilities c) {
        collegando = false;
        rinnovi = 0;
        problema = "";
        Diario.scrivi(this, "Collegato in " + secondi() + ", galleria leggi=" + c.hasCommand(0x27, 8) + " scrivi=" + c.hasCommand(0x27, 9) + " passi=" + c.hasCommand(7, 3));
        passiDaChiedere = passiPossibili = c.hasCommand(7, 3);
        if (!WatchConnection.codiceOrologio.isEmpty()) scelte(this).edit().putString("codiceHuawei", WatchConnection.codiceOrologio).apply();
        if (ceduto(this)) {
            scelte(this).edit().remove("ceduto").apply();
            Diario.scrivi(this, "Orologio ripreso");
        }
        // Mentre il collegamento mancava, Huawei Health può aver cambiato quadrante o foto.
        inviata = "";
        alPolso = null;
        avanza();
    }

    @Override
    public void onPacket(long epoca, int servizio, int comando, byte[] corpo, boolean cifrato) {
        if (servizio == 0x27 || servizio == 0x28) foto.ricevi(servizio, comando, corpo);
        else if (servizio == 0x07) {
            if (!aspettaPassi) return;
            aspettaPassi = false;
            leggiPassi(corpo);
            avanza();
        }
        else if ((servizio == 0x17 || servizio == 0x18) && segnali++ < 12) {
            // Non è documentato come l'orologio annunci un allenamento: lo si annota per poterlo riconoscere.
            Diario.scrivi(this, String.format("Segnale allenamento %02X/%02X: %s", servizio, comando,
                    Core.hex(java.util.Arrays.copyOf(corpo, Math.min(corpo.length, 80)))));
        }
    }

    @Override
    public void onDeviceStats(long epoca, String matricola, Integer carica, Long memoria) {
        if (carica != null) Consumo.carica(this, carica);
    }

    @Override
    public boolean expectsClassicWatchfacePacket(long epoca, int servizio, int comando) {
        return true;
    }

    @Override
    public void onClosed(long epoca, String motivo) {
        aspettaPassi = false;
        foto.interrotto("Collegamento interrotto");
    }

    @Override
    public void onPin(boolean serve, String messaggio) {
        chiedeCodice = serve;
        if (!serve) return;
        Diario.scrivi(this, "L'orologio chiede un codice da scrivere a mano");
        avvisa("Scrivi nell'app il codice mostrato dall'orologio");
    }

    /** L'orologio non conosce più la chiave salvata: Huawei Health l'ha sostituita. La si rinnova da soli. */
    @Override
    public void onRebind(String messaggio) {
        Diario.scrivi(this, "Chiave sostituita da Huawei Health, rinnovo");
        filo.disconnect();
        if (rinnovi++ < 2) {
            rinnova = true;
            riprova(500);
        } else {
            riprovaPiuTardi("L'orologio non accetta un nuovo abbinamento");
        }
    }

    private static String spiega(String codice) {
        if (codice.startsWith("BLUETOOTH_DISABLED")) return "Il Bluetooth del telefono è spento";
        if (codice.startsWith("BLUETOOTH_PERMISSION")) return "Manca il permesso Bluetooth";
        if (codice.startsWith("RFCOMM_CONNECT") || codice.startsWith("CONNECTION_STAGE_TIMEOUT_CONNECTING"))
            return "L'orologio non lascia entrare l'app: è lontano, oppure Huawei Health lo sta usando";
        if (codice.startsWith("CONNECTION_STAGE_TIMEOUT"))
            return "L'orologio ha smesso di rispondere (" + codice.substring(25) + ")";
        if (codice.startsWith("RFCOMM")) return "Collegamento interrotto";
        if (codice.startsWith("SYSTEM_PAIRING")) return "Abbinamento Bluetooth non completato";
        return "Collegamento rifiutato (" + codice + ")";
    }

    // ---- notifiche sul telefono ----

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
                .addAction(!attivo(this) ? null : new Notification.Action.Builder(null, pausa(this) > 0 ? "Riprendi ora" : "Pausa 1 ora",
                        PendingIntent.getForegroundService(this, pausa(this) > 0 ? 5 : 4, new Intent(this, ServizioOrologio.class)
                                .setAction(pausa(this) > 0 ? FINE_PAUSA : PAUSA), PendingIntent.FLAG_IMMUTABLE)).build())
                .addAction(esclusivo(this) ? azione("Passa a Huawei Health", CEDI)
                        : ceduto(this) ? azione("Riprendi il quadrante", RIPRENDI) : null)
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
}
