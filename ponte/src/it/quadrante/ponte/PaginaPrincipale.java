package it.quadrante.ponte;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.VistaQuadrante;
import it.quadrante.orologio.InoltroNotifiche;
import it.quadrante.orologio.ServizioOrologio;

/** Guida a passi con verifica dal vivo, anteprima per l'orologio e quadrante completo per il telefono. */
public final class PaginaPrincipale extends Activity {

    private static final String HUAWEI_HEALTH = "com.huawei.health";

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable aggiorna = this::aggiorna;
    private VistaQuadrante polso, vista;
    private TextView passo1, passo2, passo3, passo4;
    private Button permessi, batteria, aaps, orologio, prova, vivo, turno, automatici, insieme, inoltro, codice, riabbina, cadenza, attive, agenda;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int m = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(m, 2 * m, m, 2 * m);

        passo1 = testo(l, m);
        permessi = pulsante(l, "Consenti notifiche e Bluetooth", () -> requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.BLUETOOTH_CONNECT}, 1));
        batteria = pulsante(l, "Togli le restrizioni batteria", this::chiediBatteria);

        passo2 = testo(l, m);
        aaps = pulsante(l, "Apri AAPS", this::apriAaps);

        passo3 = testo(l, m);
        codice = pulsante(l, "Scrivi il codice dell'orologio", this::chiediCodice);
        riabbina = pulsante(l, "Abbina di nuovo", this::chiediRiabbina);
        orologio = pulsante(l, "", this::scegliOrologio);
        pulsante(l, "Chiudi Huawei Health", () -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + HUAWEI_HEALTH))));
        prova = pulsante(l, "Prova il quadrante", this::provaQuadrante);
        vivo = pulsante(l, "", () -> {
            ServizioOrologio.attiva(this, !ServizioOrologio.attivo(this));
            aggiorna();
        });
        turno = pulsante(l, "", () -> {
            if (ServizioOrologio.ceduto(this)) ServizioOrologio.riprendi(this);
            else passaAHuaweiHealth();
        });
        automatici = pulsante(l, "Rendi i turni automatici", this::chiediTurni);
        insieme = pulsante(l, "", this::provaInsieme);
        inoltro = pulsante(l, "Porta sull'orologio le notifiche del telefono", this::chiediInoltro);
        polso = new VistaQuadrante(this);
        polso.polso(true);
        polso.stile(Notifiche.stile(this));
        l.addView(polso, new LinearLayout.LayoutParams(-1, -2));
        Button stile = new Button(this);
        stile.setAllCaps(false);
        stile.setText("Stile: " + polso.nomeStile());
        stile.setOnClickListener(v -> {
            polso.stile(polso.stile() + 1);
            vista.stile(polso.stile());
            Notifiche.scelte(this).edit().putInt("stile", polso.stile()).apply();
            stile.setText("Stile: " + polso.nomeStile());
            ServizioOrologio.dato(this);
        });
        l.addView(stile);
        pulsante(l, "Condividi la diagnosi", () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, ServizioOrologio.diagnosi(this)), "Diagnosi")));

        passo4 = testo(l, m);
        pulsante(l, "Invia una prova all'orologio", () -> Notifiche.invia(this, "Prova", "Se la leggi al polso, funziona"));
        cadenza = pulsante(l, "", () -> {
            int ora = Notifiche.cadenza(this), i = 0;
            while (i < Messaggio.CADENZE.length && Messaggio.CADENZE[i] != ora) i++;
            Notifiche.scelte(this).edit().putInt("cadenza", Messaggio.CADENZE[(i + 1) % Messaggio.CADENZE.length]).apply();
            aggiorna();
        });
        attive = pulsante(l, "", () -> {
            Notifiche.scelte(this).edit().putBoolean("attive", !accese()).apply();
            aggiorna();
        });
        agenda = pulsante(l, "", this::cambiaAgenda);

        testo(l, m).setText("Quadrante sul telefono\nTocca il grafico per 3, 6 o 1 ora. I due pulsanti piccoli aprono AAPS.");
        vista = new VistaQuadrante(this);
        vista.stile(Notifiche.stile(this));
        vista.comandi(new VistaQuadrante.Comandi() {
            @Override
            public void calcolatore() {
                apriAaps();
            }

            @Override
            public void target() {
                apriAaps();
            }
        });
        l.addView(vista, new LinearLayout.LayoutParams(-1, -2));

        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(l);
        setContentView(s);
        esegui(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        esegui(i);
    }

    /** Comandi dei pulsanti nella notifica. */
    private void esegui(Intent i) {
        if ("cedi".equals(i.getAction())) passaAHuaweiHealth();
        else if ("riprendi".equals(i.getAction())) ServizioOrologio.riprendi(this);
        i.setAction(null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        aggiorna();
    }

    @Override
    protected void onPause() {
        h.removeCallbacks(aggiorna);
        super.onPause();
    }

    private TextView testo(LinearLayout l, int m) {
        TextView t = new TextView(this);
        t.setTextSize(16);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(0, m, 0, m / 3);
        l.addView(t);
        return t;
    }

    private Button pulsante(LinearLayout l, String nome, Runnable r) {
        Button b = new Button(this);
        b.setText(nome);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        l.addView(b);
        return b;
    }

    private void apriAaps() {
        Intent i = ApriAaps.avvio(this);
        if (i != null) startActivity(i);
    }

    private boolean accese() {
        return Notifiche.scelte(this).getBoolean("attive", true);
    }

    @SuppressLint("BatteryLife")
    private void chiediBatteria() {
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())));
    }

    // ---- orologio ----

    @SuppressLint("MissingPermission")
    private void scegliOrologio() {
        BluetoothManager bm = getSystemService(BluetoothManager.class);
        BluetoothAdapter a = bm == null ? null : bm.getAdapter();
        List<BluetoothDevice> trovati = new ArrayList<>();
        if (a != null && a.isEnabled()) {
            for (BluetoothDevice d : a.getBondedDevices()) if (nome(d).contains("HUAWEI WATCH")) trovati.add(d);
            if (trovati.isEmpty()) trovati.addAll(a.getBondedDevices());
        }
        if (trovati.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Nessun orologio trovato")
                    .setMessage("Attiva il Bluetooth. L'orologio deve comparire tra i dispositivi associati nelle impostazioni Bluetooth del telefono.")
                    .setPositiveButton("Apri Bluetooth", (x, y) -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
                    .setNegativeButton("Chiudi", null).show();
            return;
        }
        CharSequence[] nomi = new CharSequence[trovati.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = trovati.get(i).getName() == null ? "Senza nome" : trovati.get(i).getName();
        new AlertDialog.Builder(this).setTitle("Qual è il tuo orologio?").setItems(nomi, (x, i) -> {
            ServizioOrologio.scelte(this).edit().putString("mac", trovati.get(i).getAddress())
                    .putString("nome", nomi[i].toString()).apply();
            aggiorna();
        }).show();
    }

    @SuppressLint("MissingPermission")
    private static String nome(BluetoothDevice d) {
        return d.getName() == null ? "" : d.getName().toUpperCase(Locale.ROOT);
    }

    private void provaQuadrante() {
        if (ServizioOrologio.scelte(this).getBoolean("avvisato", false)) {
            ServizioOrologio.prova(this);
            return;
        }
        new AlertDialog.Builder(this).setTitle("Prima di provare")
                .setMessage("L'app parla con l'orologio al posto di Huawei Health, con un metodo non ufficiale.\n\n"
                        + "• Finché è collegata, Huawei Health non riceve dati e non inoltra notifiche.\n"
                        + "• L'orologio può chiedere di confermare l'abbinamento. Nel caso peggiore va riassociato a Huawei Health o ripristinato.\n"
                        + "• L'immagine sostituisce la foto del quadrante Galleria.\n"
                        + "• Se il telefono si allontana, al polso resta l'ultima glicemia: confronta sempre \"vale fino alle\" con l'ora. "
                        + "Non usare il quadrante per decidere le dosi.")
                .setPositiveButton("Ho capito, prova", (x, y) -> {
                    ServizioOrologio.scelte(this).edit().putBoolean("avvisato", true).apply();
                    ServizioOrologio.prova(this);
                }).setNegativeButton("Annulla", null).show();
    }

    /** Libera l'orologio e, appena è libero, apre Huawei Health. */
    private void passaAHuaweiHealth() {
        ServizioOrologio.cedi(this);
        long limite = System.currentTimeMillis() + 15_000;
        h.post(new Runnable() {
            @Override
            public void run() {
                if (!ServizioOrologio.stato.startsWith("In pausa") && System.currentTimeMillis() < limite) {
                    h.postDelayed(this, 300);
                    return;
                }
                Intent i = getPackageManager().getLaunchIntentForPackage(HUAWEI_HEALTH);
                if (i != null) startActivity(i);
            }
        });
    }

    private void provaInsieme() {
        if (ServizioOrologio.insieme(this)) {
            ServizioOrologio.soloTurni(this);
            aggiorna();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Prova di convivenza")
                .setMessage("Apri Huawei Health e aspetta che l'orologio risulti collegato. Poi torna qui e avvia la prova: l'app tenta di "
                        + "entrare in Bluetooth LE senza far uscire Huawei Health.\n\nNon è detto che il tuo orologio lo accetti. Se rifiuta, restano i turni.")
                .setPositiveButton("Avvia la prova", (x, y) -> ServizioOrologio.provaInsieme(this))
                .setNeutralButton("Apri Huawei Health", (x, y) -> passaAHuaweiHealth())
                .setNegativeButton("Annulla", null).show();
    }

    private void cambiaAgenda() {
        if (Agenda.attiva(this)) {
            Agenda.attiva(this, false);
            aggiorna();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Glicemia nel calendario")
                .setMessage("L'app tiene la glicemia in un evento del calendario \"Glicemia\", solo sul telefono e non sincronizzato in rete. "
                        + "App come EasyCalendarGT possono portarlo sull'orologio lasciando collegata Huawei Health: vedrai testo, non i nostri quadranti.\n\n"
                        + "Le app che possono leggere il calendario vedranno anche la glicemia.")
                .setPositiveButton("Attiva", (x, y) -> requestPermissions(
                        new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 2))
                .setNegativeButton("Annulla", null).show();
    }

    @Override
    public void onRequestPermissionsResult(int richiesta, String[] nomi, int[] esiti) {
        super.onRequestPermissionsResult(richiesta, nomi, esiti);
        if (richiesta != 2 || !Agenda.permessa(this)) return;
        Agenda.attiva(this, true);
        Agenda.scrivi(this, Deposito.apri(this).istantanea(System.currentTimeMillis()));
        aggiorna();
    }

    private void chiediTurni() {
        new AlertDialog.Builder(this).setTitle("Turni automatici")
                .setMessage("Concedi a Ponte Quadrante l'accesso ai dati di utilizzo: quando apri Huawei Health l'orologio passa a lei da solo.\n\n"
                        + "Per farlo tornare al quadrante da solo, in Impostazioni, App, Huawei Health imposta Risparmio batteria su "
                        + "\"Limita app in background\" e togli Avvio automatico: così si chiude quando non la usi.\n\n"
                        + "Se l'interruttore è bloccato: Impostazioni, App, Ponte Quadrante, menu con i tre puntini, Consenti impostazioni con limitazioni.")
                .setPositiveButton("Continua", (x, y) -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
                .setNegativeButton("Annulla", null).show();
    }

    private void chiediInoltro() {
        new AlertDialog.Builder(this).setTitle("Notifiche sull'orologio")
                .setMessage("Mentre Huawei Health è scollegata, l'app passa all'orologio le notifiche del telefono. Android chiede di "
                        + "concederle l'accesso alle notifiche; l'app non va in rete e non le salva.\n\nSe l'interruttore è bloccato: "
                        + "Impostazioni, App, Ponte Quadrante, menu con i tre puntini, Consenti impostazioni con limitazioni.")
                .setPositiveButton("Continua", (x, y) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNegativeButton("Annulla", null).show();
    }

    private void chiediCodice() {
        EditText campo = new EditText(this);
        campo.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Codice sull'orologio").setView(campo)
                .setPositiveButton("Conferma", (x, y) -> ServizioOrologio.codice(this, campo.getText().toString().trim()))
                .setNegativeButton("Annulla", null).show();
    }

    private void chiediRiabbina() {
        new AlertDialog.Builder(this).setTitle("Abbinare di nuovo?")
                .setMessage("L'orologio non riconosce più la chiave di questa app. Creandone una nuova, Huawei Health potrebbe chiederti di riassociare l'orologio.")
                .setPositiveButton("Abbina", (x, y) -> ServizioOrologio.riabbina(this))
                .setNegativeButton("Annulla", null).show();
    }

    // ---- stato ----

    private void aggiorna() {
        h.removeCallbacks(aggiorna);
        long adesso = System.currentTimeMillis();
        Archivio a = Deposito.apri(this);
        Dati d = a.istantanea(adesso);
        vista.mostra(d, 0);
        polso.mostra(d, 0);

        // Prima di Android 13 il permesso non esiste e le notifiche sono già consentite.
        boolean notifiche = android.os.Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean bluetooth = ServizioOrologio.consentito(this);
        boolean libero = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        permessi.setVisibility(notifiche && bluetooth ? View.GONE : View.VISIBLE);
        batteria.setVisibility(libero ? View.GONE : View.VISIBLE);
        passo1.setText(titolo(1, "Permessi", notifiche && bluetooth && libero)
                + "Su Xiaomi e Poco attiva anche Avvio automatico per questa app.");

        boolean stato = a.ricevutoStato > 0 && adesso - a.ricevutoStato < 15 * Archivio.MINUTO, boli = a.ricevutoBoli > 0;
        aaps.setVisibility(stato && boli ? View.GONE : View.VISIBLE);
        passo2.setText(titolo(2, "Dati da AAPS", stato && boli)
                + (stato ? "✓ " : "✗ ") + "Glicemia e IOB: " + quando(a.ricevutoStato, adesso) + "\n"
                + (boli ? "✓ " : "✗ ") + "Boli e SMB: " + quando(a.ricevutoBoli, adesso)
                + (stato ? "" : "\nIn AAPS apri Configurazione, Sincronizzazione e attiva \"App companion esterne\".")
                + (boli ? "" : "\nNello stesso elenco attiva \"xDrip+\", poi nella sua scheda lancia Sincronizzazione completa."));

        String mac = ServizioOrologio.scelte(this).getString("mac", ""), problema = ServizioOrologio.problema;
        boolean attivo = ServizioOrologio.attivo(this);
        passo3.setText("3. Quadrante sull'orologio\n"
                + (attivo && !ServizioOrologio.insieme(this) ? "Orologio a turni: " + (ServizioOrologio.turniAutomatici(this) ? "quando apri Huawei Health passa a lei da solo. "
                : "\"Passa a Huawei Health\" lo libera per la sincronizzazione. ")
                + "Quando Huawei Health viene chiusa, il quadrante riparte alla lettura successiva.\n"
                : attivo ? "Huawei Health resta collegata; l'app entra solo per inviare il quadrante.\n"
                : "Scegli l'orologio, chiudi Huawei Health (Termina), poi fai la prova. "
                + "Sull'orologio tieni premuto il quadrante e scegli Galleria.\n")
                + (ServizioOrologio.stato.isEmpty() ? "" : "Stato: " + ServizioOrologio.stato + "\n")
                + (problema.isEmpty() ? "" : "Problema: " + problema + "\n")
                + "Ultimo aggiornamento al polso: " + quando(ServizioOrologio.scelte(this).getLong("inviata", 0), adesso));
        codice.setVisibility(ServizioOrologio.chiedeCodice ? View.VISIBLE : View.GONE);
        riabbina.setVisibility(ServizioOrologio.chiedeRiabbina ? View.VISIBLE : View.GONE);
        orologio.setText(mac.isEmpty() ? "Scegli l'orologio" : "Orologio: " + ServizioOrologio.scelte(this).getString("nome", ""));
        orologio.setEnabled(bluetooth && !attivo);
        prova.setEnabled(bluetooth && !mac.isEmpty());
        // Il quadrante dal vivo si attiva solo dopo una prova arrivata al polso.
        vivo.setEnabled(attivo || ServizioOrologio.scelte(this).getLong("inviata", 0) > 0);
        vivo.setText(attivo ? "Disattiva il quadrante dal vivo" : "Attiva il quadrante dal vivo");

        boolean conviventi = ServizioOrologio.insieme(this), ceduto = ServizioOrologio.ceduto(this);
        turno.setVisibility(attivo && !conviventi ? View.VISIBLE : View.GONE);
        turno.setText(ceduto ? "Riprendi il quadrante" : "Passa a Huawei Health");
        automatici.setVisibility(attivo && !conviventi && !ServizioOrologio.turniAutomatici(this) ? View.VISIBLE : View.GONE);
        insieme.setVisibility(vivo.isEnabled() ? View.VISIBLE : View.GONE);
        insieme.setText(conviventi ? "Convivenza attiva: torna ai turni" : "Prova insieme a Huawei Health");
        inoltro.setVisibility(attivo && !conviventi && !InoltroNotifiche.concesso(this) ? View.VISIBLE : View.GONE);

        passo4.setText("4. Avvisi di glicemia\n" + (attivo && !ceduto ? "Con il quadrante dal vivo l'orologio avvisa solo quando esci o rientri dalle soglie."
                : "In Huawei Health apri il tuo orologio, poi Notifiche, e attiva Ponte Quadrante. "
                + "Tieni bloccato lo schermo del telefono durante la prova.\nUltima glicemia inviata: "
                + quando(Notifiche.scelte(this).getLong("inviata", 0), adesso)));
        cadenza.setText("Invio: " + Messaggio.nomeCadenza(Notifiche.cadenza(this)));
        agenda.setText(Agenda.attiva(this) ? "Togli la glicemia dal calendario" : "Scrivi la glicemia nel calendario");
        attive.setText(accese() ? "Sospendi le notifiche" : "Riprendi le notifiche");
        h.postDelayed(aggiorna, 2_000);
    }

    private static String titolo(int n, String nome, boolean fatto) {
        return n + ". " + nome + (fatto ? ": fatto\n" : "\n");
    }

    private static String quando(long t, long adesso) {
        long minuti = (adesso - t) / Archivio.MINUTO;
        return t == 0 ? "mai" : minuti < 1 ? "ora" : minuti + " min fa";
    }
}
