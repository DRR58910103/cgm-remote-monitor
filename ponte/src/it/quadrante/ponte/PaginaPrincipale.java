package it.quadrante.ponte;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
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
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.VistaQuadrante;
import it.quadrante.orologio.Diario;
import it.quadrante.orologio.InoltroNotifiche;
import it.quadrante.orologio.ServizioOrologio;

/**
 * Guida un passo alla volta: mostra solo la prossima cosa da fare e avanza da sola appena si accorge che è fatta.
 * Finita la guida, la stessa pagina diventa il pannello di controllo.
 */
public final class PaginaPrincipale extends Activity {

    private static final String HUAWEI_HEALTH = "com.huawei.health";

    private enum Passo {
        PERMESSI, BATTERIA, AVVIO, GLICEMIA, BOLI, OROLOGIO, PROVA, GALLERIA, HEALTH, FINITO
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable aggiorna = this::aggiorna;
    private final Runnable inviaStile = () -> {
        if (ServizioOrologio.scelte(this).getLong("inviata", 0) > 0) ServizioOrologio.prova(this);
    };
    private Passo mostrato;
    private VistaQuadrante polso, vista;
    private TextView titolo, testo, stato, dettagli;
    private Button primo, secondo, stile, adesso, allenamento, vivo, codice, altro;
    private Button modo, turno, uso, inoltro, orologio, batteria, cadenza, avvisi, agenda;
    private LinearLayout pannello, opzioni;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int m = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout l = colonna();
        l.setPadding(m, 2 * m, m, 2 * m);

        titolo = scritta(l, 24, 0);
        testo = scritta(l, 17, m / 2);
        stato = scritta(l, 15, m / 2);
        codice = pulsante(l, "Scrivi il codice dell'orologio", this::chiediCodice);
        primo = pulsante(l, "", () -> premi(true));
        secondo = pulsante(l, "", () -> premi(false));

        polso = new VistaQuadrante(this);
        polso.polso(true);
        polso.stile(Notifiche.stile(this));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = m;
        l.addView(polso, p);
        stile = pulsante(l, "Stile: " + polso.nomeStile(), this::cambiaStile);

        pannello = colonna();
        l.addView(pannello);
        adesso = pulsante(pannello, "Aggiorna l'orologio adesso", () -> ServizioOrologio.prova(this));
        allenamento = pulsante(pannello, "", () -> ServizioOrologio.pausa(this, ServizioOrologio.pausa(this) == 0));
        vivo = pulsante(pannello, "", () -> ServizioOrologio.attiva(this, !ServizioOrologio.attivo(this)));

        scritta(l, 17, m).setText("Qualcosa non va?");
        pulsante(l, "Copia il registro", this::copiaRegistro);
        pulsante(l, "Invia il registro", this::inviaRegistro);
        altro = pulsante(l, "Altre opzioni", () -> {
            opzioni.setVisibility(opzioni.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            aggiorna();
        });

        opzioni = colonna();
        opzioni.setVisibility(View.GONE);
        l.addView(opzioni);
        dettagli = scritta(opzioni, 15, m / 2);
        orologio = pulsante(opzioni, "", this::scegliOrologio);
        batteria = pulsante(opzioni, "Togli le restrizioni batteria", this::chiediBatteria);
        modo = pulsante(opzioni, "", this::cambiaModo);
        turno = pulsante(opzioni, "", () -> {
            if (ServizioOrologio.ceduto(this)) ServizioOrologio.riprendi(this);
            else passaAHuaweiHealth();
        });
        uso = pulsante(opzioni, "Accorgiti da sola quando apro Huawei Health", this::chiediUso);
        inoltro = pulsante(opzioni, "Porta sull'orologio le notifiche del telefono", this::chiediInoltro);
        avvisi = pulsante(opzioni, "", () -> {
            Notifiche.scelte(this).edit().putBoolean("attive", !accese()).apply();
            aggiorna();
        });
        cadenza = pulsante(opzioni, "", () -> {
            int ora = Notifiche.cadenza(this), i = 0;
            while (i < Messaggio.CADENZE.length && Messaggio.CADENZE[i] != ora) i++;
            Notifiche.scelte(this).edit().putInt("cadenza", Messaggio.CADENZE[(i + 1) % Messaggio.CADENZE.length]).apply();
            aggiorna();
        });
        pulsante(opzioni, "Invia una notifica di prova", () -> Notifiche.invia(this, "Prova", "Se la leggi al polso, funziona"));
        agenda = pulsante(opzioni, "", this::cambiaAgenda);
        pulsante(opzioni, "Ricomincia la guida", () -> {
            ServizioOrologio.scelte(this).edit().remove("vista").remove("health").remove("consenso").remove("inviata").apply();
            Notifiche.scelte(this).edit().remove("avvio").remove("senzaBoli").apply();
            aggiorna();
        });
        scritta(opzioni, 15, m / 2).setText("Quadrante sul telefono\nTocca il grafico per 3, 6 o 1 ora. I due pulsanti piccoli aprono AAPS.");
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
        opzioni.addView(vista, new LinearLayout.LayoutParams(-1, -2));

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

    // ---- guida ----

    private Passo passo() {
        SharedPreferences n = Notifiche.scelte(this), o = ServizioOrologio.scelte(this);
        Archivio a = Deposito.apri(this);
        boolean guidaFinita = o.contains("health");
        if (!notifiche() || !ServizioOrologio.consentito(this)) return Passo.PERMESSI;
        if (guidaFinita) return Passo.FINITO; // da qui in poi un dato mancante è un problema, non un passo
        if (!batteriaLibera()) return Passo.BATTERIA;
        if (xiaomi() && !n.getBoolean("avvio", false)) return Passo.AVVIO;
        if (a.ricevutoStato == 0) return Passo.GLICEMIA;
        if (a.ricevutoBoli == 0 && !n.getBoolean("senzaBoli", false)) return Passo.BOLI;
        if (o.getString("mac", "").isEmpty() && !scegliDaSola()) return Passo.OROLOGIO;
        if (!o.getBoolean("consenso", false) || o.getLong("inviata", 0) == 0) return Passo.PROVA;
        if (!o.getBoolean("vista", false)) return Passo.GALLERIA;
        return Passo.HEALTH;
    }

    private void mostra(Passo p) {
        if (p != mostrato) {
            Diario.scrivi(this, "Guida: " + p);
            mostrato = p;
        }
        boolean lavoro = ServizioOrologio.alLavoro;
        String t = "", x = "", uno = "", due = "";
        switch (p) {
            case PERMESSI:
                t = "Permessi";
                x = "Servono le notifiche e il Bluetooth. Tocca il pulsante e scegli Consenti a ogni domanda.";
                uno = "Consenti";
                break;
            case BATTERIA:
                t = "Batteria";
                x = "Senza questa autorizzazione il telefono ferma l'app dopo pochi minuti. Tocca il pulsante e scegli Consenti.";
                uno = "Togli le restrizioni batteria";
                break;
            case AVVIO:
                t = "Avvio automatico";
                x = "Il tuo telefono chiude le app che non hanno questo permesso. Nell'elenco che si apre attiva Ponte Quadrante, poi torna qui.";
                uno = "Apri l'elenco";
                due = "Fatto, è attivo";
                break;
            case GLICEMIA:
                t = "Glicemia da AAPS";
                x = "In AAPS apri Configurazione, poi Sincronizzazione, e attiva \"App companion esterne\".\n\n"
                        + "Torna qui: vado avanti da sola alla prossima lettura, entro 5 minuti.";
                uno = "Apri AAPS";
                break;
            case BOLI:
                t = "Boli e SMB da AAPS";
                x = "Nello stesso elenco di AAPS attiva \"xDrip+\". Poi apri la sua scheda e lancia \"Sincronizzazione completa\".";
                uno = "Apri AAPS";
                due = "Vai avanti senza SMB";
                break;
            case OROLOGIO:
                t = "Orologio";
                x = "Non trovo un orologio Huawei tra i dispositivi associati. Accendi il Bluetooth e controlla che compaia nell'elenco.";
                uno = "Apri il Bluetooth";
                due = "Scegli dall'elenco";
                break;
            case PROVA:
                t = "Primo quadrante";
                x = lavoro ? "Sto parlando con l'orologio, ci vogliono circa 10 secondi. Tienilo vicino."
                        : "Mando il quadrante all'orologio. Huawei Health può restare aperta.";
                uno = ServizioOrologio.problema.isEmpty() ? "Manda il quadrante" : "Riprova";
                break;
            case GALLERIA:
                t = "Guarda l'orologio";
                x = "Tieni premuto il dito sul quadrante, scorri fino a Galleria e toccalo.\n\nVedi il quadrante disegnato qui sotto?";
                uno = "Sì, lo vedo";
                due = "No, non lo vedo";
                break;
            case HEALTH:
                t = "Controllo con Huawei Health";
                x = "Da ora il quadrante si aggiorna da solo a ogni lettura.\n\nApri Huawei Health e aspetta un minuto: l'orologio torna collegato?";
                uno = "Sì, è collegato";
                due = "No, resta scollegato";
                break;
            default:
                t = !ServizioOrologio.attivo(this) ? "Quadrante sospeso" : ServizioOrologio.pausa(this) > 0 ? "In pausa" : ServizioOrologio.problema.isEmpty() ? "Tutto a posto" : "C'è un problema";
                break;
        }
        titolo.setText(p == Passo.FINITO ? t : "Passo " + (p.ordinal() + 1) + " di " + Passo.FINITO.ordinal() + ". " + t);
        testo.setText(x);
        testo.setVisibility(x.isEmpty() ? View.GONE : View.VISIBLE);
        primo.setText(uno);
        primo.setVisibility(uno.isEmpty() ? View.GONE : View.VISIBLE);
        primo.setEnabled(p != Passo.PROVA || !lavoro);
        secondo.setText(due);
        secondo.setVisibility(due.isEmpty() ? View.GONE : View.VISIBLE);
        boolean orologio = p.ordinal() >= Passo.PROVA.ordinal();
        polso.setVisibility(orologio ? View.VISIBLE : View.GONE);
        stile.setVisibility(orologio ? View.VISIBLE : View.GONE);
        pannello.setVisibility(p == Passo.FINITO ? View.VISIBLE : View.GONE);
    }

    private void premi(boolean si) {
        SharedPreferences.Editor n = Notifiche.scelte(this).edit(), o = ServizioOrologio.scelte(this).edit();
        Diario.scrivi(this, "Guida " + mostrato + ": toccato \"" + (si ? primo : secondo).getText() + "\"");
        switch (mostrato) {
            case PERMESSI:
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.BLUETOOTH_CONNECT}, 1);
                break;
            case BATTERIA:
                chiediBatteria();
                break;
            case AVVIO:
                if (si) apriAvvioAutomatico();
                else n.putBoolean("avvio", true).apply();
                break;
            case GLICEMIA:
                apriAaps();
                break;
            case BOLI:
                if (si) apriAaps();
                else n.putBoolean("senzaBoli", true).apply();
                break;
            case OROLOGIO:
                if (si) startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                else scegliOrologio();
                break;
            case PROVA:
                mandaIlPrimo();
                break;
            case GALLERIA:
                if (si) {
                    o.putBoolean("vista", true).apply();
                    ServizioOrologio.attiva(this, true);
                } else {
                    new AlertDialog.Builder(this).setTitle("Proviamo ancora")
                            .setMessage("Mando di nuovo il quadrante. Quando qui leggi \"Quadrante aggiornato\", passa a un altro quadrante "
                                    + "dell'orologio e poi torna su Galleria.\n\nSe non compare, tocca Copia il registro e incollalo nella chat.")
                            .setPositiveButton("Manda di nuovo", (x, y) -> ServizioOrologio.prova(this))
                            .setNegativeButton("Chiudi", null).show();
                }
                break;
            case HEALTH:
                if (si) {
                    o.putString("health", "insieme").apply();
                } else {
                    new AlertDialog.Builder(this).setTitle("Huawei Health non torna collegata")
                            .setMessage("Se nella scheda dell'orologio c'è un pulsante per riconnettere, toccalo e aspetta un altro minuto.\n\n"
                                    + "Se non basta uso il modo a turni: l'app tiene l'orologio e lo lascia a Huawei Health solo quando vuoi sincronizzare.")
                            .setPositiveButton("Ora è collegato", (x, y) -> o.putString("health", "insieme").apply())
                            .setNegativeButton("Usa i turni", (x, y) -> {
                                o.putString("health", "turni").apply();
                                ServizioOrologio.modo(this, false);
                            }).show();
                }
                break;
            default:
                break;
        }
        aggiorna();
    }

    private void mandaIlPrimo() {
        if (ServizioOrologio.scelte(this).getBoolean("consenso", false)) {
            ServizioOrologio.prova(this);
            return;
        }
        new AlertDialog.Builder(this).setTitle("Prima di cominciare")
                .setMessage("L'app parla con l'orologio con un metodo non ufficiale.\n\n"
                        + "• A ogni lettura prende l'orologio per pochi secondi e lo restituisce a Huawei Health. In quei secondi non arrivano notifiche.\n"
                        + "• Ogni volta rinnova da sola l'abbinamento. Nel caso peggiore l'orologio va riassociato a Huawei Health o ripristinato.\n"
                        + "• Prima di aggiornare il firmware dell'orologio tocca Sospendi.\n"
                        + "• L'immagine sostituisce la foto del quadrante Galleria.\n"
                        + "• Se il telefono si allontana, al polso resta l'ultima glicemia: confronta sempre \"vale fino alle\" con l'ora. "
                        + "Non usare il quadrante per decidere le dosi.")
                .setPositiveButton("Ho capito, vai", (x, y) -> {
                    ServizioOrologio.scelte(this).edit().putBoolean("consenso", true).apply();
                    Diario.scrivi(this, "Consenso dato");
                    ServizioOrologio.prova(this);
                    aggiorna();
                }).setNegativeButton("Annulla", null).show();
    }

    private boolean notifiche() {
        // Prima di Android 13 il permesso non esiste e le notifiche sono già consentite.
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean batteriaLibera() {
        return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }

    private static boolean xiaomi() {
        String s = Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        return s.contains("xiaomi") || s.contains("redmi") || s.contains("poco");
    }

    @SuppressLint("BatteryLife")
    private void chiediBatteria() {
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
    }

    private void apriAvvioAutomatico() {
        try {
            startActivity(new Intent().setClassName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        } catch (ActivityNotFoundException | SecurityException e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
    }

    private void apriAaps() {
        Intent i = ApriAaps.avvio(this);
        if (i != null) startActivity(i);
    }

    // ---- orologio ----

    @SuppressLint("MissingPermission")
    private List<BluetoothDevice> associati() {
        BluetoothManager bm = getSystemService(BluetoothManager.class);
        BluetoothAdapter a = bm == null ? null : bm.getAdapter();
        return a == null || !a.isEnabled() || a.getBondedDevices() == null ? new ArrayList<>() : new ArrayList<>(a.getBondedDevices());
    }

    /** Se c'è un solo orologio Huawei associato non serve chiedere. */
    private boolean scegliDaSola() {
        BluetoothDevice trovato = null;
        for (BluetoothDevice d : associati()) {
            if (!nome(d).toUpperCase(Locale.ROOT).contains("HUAWEI WATCH")) continue;
            if (trovato != null) return false;
            trovato = d;
        }
        if (trovato == null) return false;
        ricorda(trovato);
        return true;
    }

    private void ricorda(BluetoothDevice d) {
        ServizioOrologio.scelte(this).edit().putString("mac", d.getAddress()).putString("nome", nome(d)).apply();
        Diario.scrivi(this, "Orologio scelto: " + nome(d));
    }

    private void scegliOrologio() {
        List<BluetoothDevice> trovati = associati();
        if (trovati.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Nessun orologio trovato")
                    .setMessage("Il Bluetooth è spento oppure non ci sono dispositivi associati.")
                    .setPositiveButton("Apri il Bluetooth", (x, y) -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
                    .setNegativeButton("Chiudi", null).show();
            return;
        }
        CharSequence[] nomi = new CharSequence[trovati.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = nome(trovati.get(i));
        new AlertDialog.Builder(this).setTitle("Qual è il tuo orologio?").setItems(nomi, (x, i) -> {
            ricorda(trovati.get(i));
            aggiorna();
        }).show();
    }

    @SuppressLint("MissingPermission")
    private static String nome(BluetoothDevice d) {
        return d.getName() == null ? "Senza nome" : d.getName();
    }

    private void cambiaStile() {
        polso.stile(polso.stile() + 1);
        vista.stile(polso.stile());
        Notifiche.scelte(this).edit().putInt("stile", polso.stile()).apply();
        stile.setText("Stile: " + polso.nomeStile());
        // Un solo invio anche se si scorrono più stili di fila.
        h.removeCallbacks(inviaStile);
        h.postDelayed(inviaStile, 2_000);
    }

    private void chiediCodice() {
        EditText campo = new EditText(this);
        campo.setInputType(InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Codice sull'orologio").setView(campo)
                .setPositiveButton("Conferma", (x, y) -> ServizioOrologio.codice(this, campo.getText().toString().trim()))
                .setNegativeButton("Annulla", null).show();
    }

    // ---- registro ----

    private String registro() {
        return Diario.completo(this, mostrato == Passo.FINITO ? "finita" : "passo " + mostrato);
    }

    private void copiaRegistro() {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Registro", registro()));
        Toast.makeText(this, "Registro copiato: incollalo nella chat", Toast.LENGTH_LONG).show();
    }

    private void inviaRegistro() {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Registro Ponte Quadrante").putExtra(Intent.EXTRA_TEXT, registro()), "Invia il registro"));
    }

    // ---- altre opzioni ----

    private boolean accese() {
        return Notifiche.scelte(this).getBoolean("attive", true);
    }

    private void cambiaModo() {
        boolean insieme = !ServizioOrologio.insieme(this);
        new AlertDialog.Builder(this).setTitle(insieme ? "Convivenza" : "Modo a turni")
                .setMessage(insieme ? "A ogni lettura l'app prende l'orologio per pochi secondi e lo restituisce a Huawei Health."
                        : "L'app tiene sempre l'orologio e lo lascia a Huawei Health solo quando la apri. "
                        + "Finché lo tiene, le notifiche del telefono può portarle lei.")
                .setPositiveButton("Usa questo", (x, y) -> {
                    ServizioOrologio.modo(this, insieme);
                    aggiorna();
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

    private void chiediUso() {
        new AlertDialog.Builder(this).setTitle("Accesso ai dati di utilizzo")
                .setMessage("Con questo permesso l'app non interrompe Huawei Health mentre la stai guardando, e nel modo a turni le lascia l'orologio da sola."
                        + LIMITATE)
                .setPositiveButton("Continua", (x, y) -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
                .setNegativeButton("Annulla", null).show();
    }

    private void chiediInoltro() {
        new AlertDialog.Builder(this).setTitle("Notifiche sull'orologio")
                .setMessage("Mentre tiene l'orologio, l'app gli passa le notifiche del telefono. Non va in rete e non le salva." + LIMITATE)
                .setPositiveButton("Continua", (x, y) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNegativeButton("Annulla", null).show();
    }

    private static final String LIMITATE = "\n\nSe l'interruttore è bloccato: Impostazioni, App, Ponte Quadrante, menu con i tre puntini, "
            + "Consenti impostazioni con limitazioni.";

    private void cambiaAgenda() {
        if (Agenda.attiva(this)) {
            Agenda.attiva(this, false);
            aggiorna();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Glicemia nel calendario")
                .setMessage("L'app tiene la glicemia in un evento del calendario \"Glicemia\", solo sul telefono e non sincronizzato in rete. "
                        + "App come EasyCalendarGT possono portarlo sull'orologio: vedrai testo, non i nostri quadranti.\n\n"
                        + "Le app che possono leggere il calendario vedranno anche la glicemia.")
                .setPositiveButton("Attiva", (x, y) -> requestPermissions(
                        new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 2))
                .setNegativeButton("Annulla", null).show();
    }

    @Override
    public void onRequestPermissionsResult(int richiesta, String[] nomi, int[] esiti) {
        super.onRequestPermissionsResult(richiesta, nomi, esiti);
        if (richiesta == 2 && Agenda.permessa(this)) {
            Agenda.attiva(this, true);
            Agenda.scrivi(this, Deposito.apri(this).istantanea(System.currentTimeMillis()));
        } else if (richiesta == 1 && !(notifiche() && ServizioOrologio.consentito(this))
                && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)
                && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            // Dopo due rifiuti Android non mostra più la domanda: resta solo la pagina delle impostazioni.
            Toast.makeText(this, "Apri Autorizzazioni e consenti Notifiche e Dispositivi nelle vicinanze", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
        aggiorna();
    }

    // ---- aggiornamento della pagina ----

    private void aggiorna() {
        h.removeCallbacks(aggiorna);
        long adesso = System.currentTimeMillis();
        Archivio a = Deposito.apri(this);
        Dati d = a.istantanea(adesso);
        polso.mostra(d, 0);
        vista.mostra(d, 0);
        Passo p = passo();
        mostra(p);

        boolean attivo = ServizioOrologio.attivo(this), insieme = ServizioOrologio.insieme(this), ceduto = ServizioOrologio.ceduto(this);
        long inviata = ServizioOrologio.scelte(this).getLong("inviata", 0);
        boolean conOrologio = p.ordinal() >= Passo.PROVA.ordinal(), dati = adesso - a.ricevutoStato < 15 * Archivio.MINUTO;
        stato.setVisibility(conOrologio ? View.VISIBLE : View.GONE);
        stato.setText((ServizioOrologio.stato.isEmpty() ? "" : ServizioOrologio.stato + "\n")
                + (ServizioOrologio.problema.isEmpty() ? "" : "Problema: " + ServizioOrologio.problema + "\n")
                + (dati ? "" : "AAPS non manda dati da " + quando(a.ricevutoStato, adesso) + ": aprilo e controlla\n")
                + "Ultimo quadrante mandato: " + quando(inviata, adesso));
        codice.setVisibility(ServizioOrologio.chiedeCodice ? View.VISIBLE : View.GONE);
        this.adesso.setEnabled(!ServizioOrologio.alLavoro);
        long pausa = ServizioOrologio.pausa(this);
        allenamento.setVisibility(attivo ? View.VISIBLE : View.GONE);
        allenamento.setText(pausa > 0 ? "Riprendi ora" : "Pausa per allenamento (1 ora)");
        vivo.setText(attivo ? "Sospendi" : "Riprendi gli aggiornamenti");
        altro.setText(opzioni.getVisibility() == View.VISIBLE ? "Nascondi le altre opzioni" : "Altre opzioni");

        dettagli.setText("Glicemia e IOB da AAPS: " + quando(a.ricevutoStato, adesso)
                + "\nBoli e SMB da AAPS: " + quando(a.ricevutoBoli, adesso)
                + "\nUltimo avviso di glicemia: " + quando(Notifiche.scelte(this).getLong("inviata", 0), adesso));
        String nome = ServizioOrologio.scelte(this).getString("nome", "");
        orologio.setText(nome.isEmpty() ? "Scegli l'orologio" : "Orologio: " + nome);
        orologio.setEnabled(ServizioOrologio.consentito(this) && !attivo);
        batteria.setVisibility(batteriaLibera() ? View.GONE : View.VISIBLE);
        modo.setText(insieme ? "Modo: convivenza con Huawei Health" : "Modo: a turni con Huawei Health");
        turno.setVisibility(attivo && !insieme ? View.VISIBLE : View.GONE);
        turno.setText(ceduto ? "Riprendi il quadrante" : "Passa a Huawei Health");
        uso.setVisibility(ServizioOrologio.vedeHuaweiHealth(this) ? View.GONE : View.VISIBLE);
        inoltro.setVisibility(attivo && !insieme && !InoltroNotifiche.concesso(this) ? View.VISIBLE : View.GONE);
        avvisi.setText(accese() ? "Avvisi di glicemia: attivi" : "Avvisi di glicemia: sospesi");
        cadenza.setText(attivo ? "Avvisi: solo se esco o rientro dalle soglie" : "Avvisi: " + Messaggio.nomeCadenza(Notifiche.cadenza(this)));
        cadenza.setEnabled(!attivo);
        agenda.setText(Agenda.attiva(this) ? "Togli la glicemia dal calendario" : "Scrivi la glicemia nel calendario");
        h.postDelayed(aggiorna, 1_000);
    }

    private static String quando(long t, long adesso) {
        long minuti = (adesso - t) / Archivio.MINUTO;
        return t == 0 ? "mai" : minuti < 1 ? "ora" : minuti + " min fa";
    }

    // ---- mattoni della pagina ----

    private LinearLayout colonna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView scritta(LinearLayout l, float corpo, int sopra) {
        TextView t = new TextView(this);
        t.setTextSize(corpo);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(0, sopra, 0, sopra / 2);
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
}
