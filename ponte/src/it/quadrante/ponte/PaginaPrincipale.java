package it.quadrante.ponte;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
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
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Aspetto;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Formati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.Ritmo;
import it.quadrante.comune.Soglie;
import it.quadrante.comune.Stili;
import it.quadrante.comune.VistaQuadrante;
import it.quadrante.orologio.Consumo;
import it.quadrante.orologio.Diario;
import it.quadrante.orologio.Galleria;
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
    private Mattoni k;
    private VistaQuadrante polso;
    private final VistaQuadrante[] miniature = new VistaQuadrante[Stili.QUANTI];
    private final TextView[] nomi = new TextView[Stili.QUANTI];
    private String disegnato = "";
    private boolean chiestoGalleria;
    private View punto, anteprima, pannello;
    private TextView titolo, testo, stato, primo, secondo, codice, nomeStile, notaRitmo;
    private final Mattoni.Riga[] soglie = new Mattoni.Riga[3], colori = new Mattoni.Riga[4];
    private Mattoni.Riga ora, aspettoOra, codiceHuawei, galleria, passi, terapia, adesso, vivo, allenamento, carica, consumo, invii, glicemia, boli;
    private Mattoni.Riga convivenza, turno, uso, avvisi, cadenza, ultimoAvviso, agenda, orologio, batteria;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        k = new Mattoni(this);
        LinearLayout l = k.colonna();
        l.setPadding(k.px(16), k.px(24), k.px(16), k.px(48));
        k.scritta(l, "Ponte Quadrante", 32, k.forte, k.testo).setPadding(k.px(4), 0, 0, k.px(12));

        LinearLayout s = k.scheda(l, null);
        s.setPadding(k.px(16), k.px(16), k.px(16), k.px(16));
        LinearLayout testa = new LinearLayout(this);
        testa.setGravity(Gravity.CENTER_VERTICAL);
        punto = new View(this);
        punto.setBackground(Mattoni.tondo(k.verde, k.px(6)));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(k.px(11), k.px(11));
        pp.rightMargin = k.px(10);
        testa.addView(punto, pp);
        titolo = k.scritta(testa, "", 20, k.forte, k.testo);
        s.addView(testa);
        testo = k.scritta(s, "", 16, k.normale, k.testo);
        testo.setPadding(0, k.px(8), 0, 0);
        stato = k.scritta(s, "", 14, k.normale, k.tenue);
        stato.setPadding(0, k.px(8), 0, 0);
        codice = k.pulsante(s, "Scrivi il codice dell'orologio", true, this::chiediCodice);
        primo = k.pulsante(s, "", true, () -> premi(true));
        secondo = k.pulsante(s, "", false, () -> premi(false));

        anteprima = quadrante(l);
        LinearLayout q = k.colonna();
        pannello = q;
        l.addView(q);
        soglie(q);
        aggiornamenti(q);
        batteria(q);
        aaps(q);
        health(q);
        avvisi(q);

        LinearLayout aiuto = k.scheda(l, "Aiuto");
        k.riga(aiuto, "Guida alle funzioni", "", this::spiega);
        k.riga(aiuto, "Copia il registro", null, this::copiaRegistro);
        k.riga(aiuto, "Invia il registro", null, this::inviaRegistro);
        orologio = k.riga(aiuto, "Orologio", "", this::scegliOrologio);
        codiceHuawei = k.riga(aiuto, "Codice dell'orologio per Huawei", "", this::copiaCodice);
        batteria = k.riga(aiuto, "Togli le restrizioni batteria", null, this::chiediBatteria);
        k.riga(aiuto, "Ricomincia la guida", null, () -> {
            ServizioOrologio.scelte(this).edit().remove("vista").remove("health").remove("consenso").remove("inviata").apply();
            Notifiche.scelte(this).edit().remove("avvio").remove("senzaBoli").apply();
            aggiorna();
        });
        k.nota(l, "Se qualcosa non va copia il registro e incollalo nella chat. Non contiene glicemie né dosi.");

        ScrollView v = new ScrollView(this);
        v.setBackgroundColor(k.fondo);
        v.setFillViewport(true);
        v.setVerticalScrollBarEnabled(false);
        v.addView(l);
        setContentView(v);
        esegui(getIntent());
    }

    // ---- sezioni ----

    private View quadrante(LinearLayout pagina) {
        LinearLayout l = k.colonna(), s = k.scheda(l, "Quadrante");
        pagina.addView(l);
        polso = new VistaQuadrante(this, Notifiche.aspetto(this));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(k.px(264), k.px(264));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = k.px(20);
        s.addView(polso, p);
        nomeStile = k.scritta(s, polso.nomeStile(), 17, k.medio, k.testo);
        nomeStile.setGravity(Gravity.CENTER);
        nomeStile.setPadding(0, k.px(12), 0, k.px(8));

        LinearLayout fila = new LinearLayout(this);
        fila.setPadding(k.px(12), 0, k.px(12), k.px(12));
        for (int i = 0; i < Stili.QUANTI; i++) {
            int quale = i;
            LinearLayout c = k.colonna();
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(k.px(4), 0, k.px(4), 0);
            miniature[i] = new VistaQuadrante(this, Notifiche.aspetto(this).conStile(i));
            FrameLayout cornice = new FrameLayout(this);
            cornice.setPadding(k.px(3), k.px(3), k.px(3), k.px(3));
            cornice.addView(miniature[i], new FrameLayout.LayoutParams(k.px(72), k.px(72)));
            c.addView(cornice);
            nomi[i] = k.scritta(c, miniature[i].nomeStile(), 12, k.normale, k.tenue);
            nomi[i].setPadding(0, k.px(4), 0, 0);
            nomi[i].setGravity(Gravity.CENTER);
            nomi[i].setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
            c.setOnClickListener(v -> cambiaStile(quale));
            fila.addView(c);
        }
        HorizontalScrollView striscia = new HorizontalScrollView(this);
        striscia.setHorizontalScrollBarEnabled(false);
        striscia.addView(fila);
        s.addView(striscia);
        k.riga(s, "Che cosa mostrare", null, null);
        k.segmenti(s, new String[]{"Colpo d'occhio", "Grafici"}, Notifiche.aspetto(this).pagina, i -> {
            Notifiche.scelte(this).edit().putInt("pagina", i).apply();
            cambiato();
        });
        k.riga(s, "Ore del grafico", null, null);
        int[] ore = {1, 3, 6};
        k.segmenti(s, new String[]{"1 ora", "3 ore", "6 ore"}, Arrays.binarySearch(ore, Notifiche.ore(this)), i -> {
            Notifiche.scelte(this).edit().putInt("ore", ore[i]).apply();
            cambiato();
        });
        passi = k.interruttore(s, "Passi in grande", () -> {
            Notifiche.scelte(this).edit().putBoolean("passiOrologio", !Notifiche.scelte(this).getBoolean("passiOrologio", false)).apply();
            cambiato();
        });
        ora = k.riga(s, "Posizione dell'ora", "", () -> scegliOra(true));
        aspettoOra = k.riga(s, "Aspetto dell'ora", "", () -> scegliOra(false));
        galleria = k.riga(s, "Foto nella Galleria dell'orologio", "", this::galleria);
        k.nota(l, "Il quadrante si cambia solo da qui. Toccando l'orologio non cambia, se nella Galleria c'è una foto sola. "
                + "Se vedi i passi scritti due volte, spegni Passi in grande. Se l'ora copre il quadrante, cambia la sua posizione.");
        return l;
    }

    private void soglie(LinearLayout l) {
        LinearLayout s = k.scheda(l, "Soglie e colori");
        String[] nomi = {"Bassa", "Alta", "Molto alta"};
        for (int i = 0; i < 3; i++) {
            int quale = i;
            soglie[i] = k.riga(s, nomi[i], "", () -> scegliSoglia(quale, nomi[quale]));
        }
        for (int i = 3; i >= 0; i--) {
            int quale = i;
            colori[i] = k.riga(s, "", "", () -> scegliColore(quale));
        }
        k.riga(s, "Torna ai valori iniziali", null, () -> {
            android.content.SharedPreferences.Editor e = Notifiche.scelte(this).edit();
            for (int i = 0; i < 4; i++) e.remove("soglia" + i).remove("colore" + i);
            e.apply();
            cambiato();
        });
        k.nota(l, "Valgono per la linea, il numero, le righe pallide e il ritmo degli aggiornamenti. Non cambiano le soglie, i target né gli allarmi di AAPS.");
    }

    private void scegliSoglia(int quale, String nome) {
        Soglie s = Notifiche.soglie(this);
        boolean mmol = Deposito.apri(this).istantanea(System.currentTimeMillis()).mmol;
        int da = (s.minimo(quale) + 4) / 5 * 5, a = s.massimo(quale) / 5 * 5, n = (a - da) / 5 + 1;
        String[] voci = new String[n];
        for (int i = 0; i < n; i++) voci[i] = Formati.valore(da + i * 5, mmol);
        android.widget.NumberPicker p = new android.widget.NumberPicker(this);
        p.setMinValue(0);
        p.setMaxValue(n - 1);
        p.setDisplayedValues(voci);
        p.setWrapSelectorWheel(false);
        p.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        p.setValue(Math.max(0, Math.min(n - 1, (int) Math.round((s.valori[quale] - da) / 5))));
        new AlertDialog.Builder(this).setTitle("Soglia " + nome.toLowerCase(java.util.Locale.ITALY) + (mmol ? ", mmol/L" : ", mg/dL")).setView(p)
                .setPositiveButton("Imposta", (x, y) -> {
                    Notifiche.scelte(this).edit().putInt("soglia" + quale, da + 5 * p.getValue()).apply();
                    cambiato();
                }).setNegativeButton("Annulla", null).show();
    }

    private static final String[] POSTI = {"in alto", "in basso", "terza"};

    /** L'ora la scrive l'orologio: se copre il quadrante qui si prova un'altra delle sue disposizioni. */
    private void scegliOra(boolean posto) {
        String[] voci = posto ? new String[]{"In alto", "In basso (consigliata)", "Terza disposizione"} : new String[]{"1 (consigliato)", "2", "3", "4", "5"};
        new AlertDialog.Builder(this).setTitle(posto ? "Posizione dell'ora" : "Aspetto dell'ora").setItems(voci, (x, i) -> {
            Galleria.ora(this, posto, i + 1);
            cambiato();
        }).show();
    }

    private void scegliColore(int quale) {
        AlertDialog[] d = new AlertDialog[1];
        View v = k.tavolozza(Soglie.COLORI, Soglie.NOMI_COLORI, Notifiche.soglie(this).colori[quale], i -> {
            Notifiche.scelte(this).edit().putInt("colore" + quale, Soglie.COLORI[i]).apply();
            d[0].dismiss();
            cambiato();
        });
        d[0] = new AlertDialog.Builder(this).setTitle("Colore " + fascia(quale).toLowerCase(java.util.Locale.ITALY)).setView(v)
                .setNegativeButton("Annulla", null).show();
    }

    private String fascia(int quale) {
        double[] v = Notifiche.soglie(this).valori;
        boolean mmol = Deposito.apri(this).istantanea(System.currentTimeMillis()).mmol;
        return quale == 0 ? "Sotto " + Formati.valore(v[0], mmol) : quale == 3 ? "Sopra " + Formati.valore(v[2], mmol)
                : "Da " + Formati.valore(v[quale - 1], mmol) + " a " + Formati.valore(v[quale], mmol);
    }

    private void aggiornamenti(LinearLayout l) {
        LinearLayout s = k.scheda(l, "Aggiornamenti");
        adesso = k.riga(s, "Aggiorna l'orologio adesso", null, () -> ServizioOrologio.prova(this));
        vivo = k.interruttore(s, "Aggiornamento automatico", () -> ServizioOrologio.attiva(this, !ServizioOrologio.attivo(this)));
        allenamento = k.riga(s, "", null, () -> ServizioOrologio.pausa(this, ServizioOrologio.pausa(this) == 0));
        k.riga(s, "Ritmo", null, null);
        k.segmenti(s, Ritmo.NOMI, Consumo.ritmo(this), i -> {
            Consumo.ritmo(this, i);
            aggiorna();
        });
        notaRitmo = k.nota(l, "");
    }

    private void batteria(LinearLayout l) {
        LinearLayout s = k.scheda(l, "Batteria dell'orologio");
        carica = k.riga(s, "Carica", "", null);
        consumo = k.riga(s, "Consumo", "", null);
        invii = k.riga(s, "Invii oggi", "", null);
        k.nota(l, "Il consumo è misurato sull'orologio e comprende tutto il suo uso. Riparte da zero quando cambi ritmo o lo ricarichi.");
    }

    private void aaps(LinearLayout l) {
        LinearLayout s = k.scheda(l, "AAPS");
        k.riga(s, "Calcolatore", null, this::apriAaps);
        k.riga(s, "Target temporaneo", null, this::apriAaps);
        glicemia = k.riga(s, "Glicemia e IOB", "", null);
        boli = k.riga(s, "Boli e SMB", "", null);
        terapia = k.riga(s, "Target e basale", "", null);
        k.nota(l, "Calcolatore e target si aprono in AAPS su questo telefono: scegli e confermi lì.");
    }

    private void health(LinearLayout l) {
        LinearLayout s = k.scheda(l, "Huawei Health");
        convivenza = k.interruttore(s, "Convivenza", this::cambiaModo);
        turno = k.riga(s, "", null, () -> {
            if (ServizioOrologio.ceduto(this)) ServizioOrologio.riprendi(this);
            else passaAHuaweiHealth();
        });
        uso = k.riga(s, "Riconosci quando la apro", null, this::chiediUso);
        k.nota(l, "In convivenza l'app usa l'orologio pochi secondi per volta e Huawei Health conserva tutte le sue funzioni.");
    }

    private void avvisi(LinearLayout l) {
        LinearLayout s = k.scheda(l, "Avvisi");
        avvisi = k.interruttore(s, "Avvisi di glicemia", () -> {
            Notifiche.scelte(this).edit().putBoolean("attive", !accese()).apply();
            aggiorna();
        });
        cadenza = k.riga(s, "Quando", "", () -> {
            int ora = Notifiche.cadenza(this), i = 0;
            while (i < Messaggio.CADENZE.length && Messaggio.CADENZE[i] != ora) i++;
            Notifiche.scelte(this).edit().putInt("cadenza", Messaggio.CADENZE[(i + 1) % Messaggio.CADENZE.length]).apply();
            aggiorna();
        });
        ultimoAvviso = k.riga(s, "Ultimo avviso", "", null);
        k.riga(s, "Invia una notifica di prova", null, () -> {
            Notifiche.prova(this);
            Toast.makeText(this, "Due prove in partenza: \"Prova diretta\" arriva in pochi secondi, l'altra passa da Huawei Health", Toast.LENGTH_LONG).show();
        });
        agenda = k.interruttore(s, "Glicemia nel calendario", this::cambiaAgenda);
        k.nota(l, "Gli avvisi non sostituiscono gli allarmi di AAPS e di BYODA.");
    }

    private void spiega() {
        LinearLayout l = k.colonna();
        l.setPadding(k.px(16), k.px(24), k.px(16), k.px(48));
        Dialog d = new Dialog(this, getApplicationInfo().theme);
        k.pulsante(l, "Chiudi", false, d::dismiss);
        LinearLayout s = null;
        for (String[] v : Spiegazioni.VOCI) {
            if (v.length == 1) {
                s = k.scheda(l, v[0]);
                continue;
            }
            Mattoni.Riga q = k.riga(s, v[0], null, null);
            q.vista.setOrientation(LinearLayout.VERTICAL);
            q.vista.setGravity(Gravity.START);
            q.nome.setTypeface(k.medio);
            q.nome.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
            q.valore.setText(v[1]);
            q.valore.setGravity(Gravity.START);
            q.valore.setPadding(0, k.px(4), 0, k.px(4));
        }
        ScrollView v = new ScrollView(this);
        v.setBackgroundColor(k.fondo);
        v.addView(l);
        d.getWindow().getDecorView().setSystemUiVisibility(getWindow().getDecorView().getSystemUiVisibility());
        d.getWindow().setStatusBarColor(k.fondo);
        d.getWindow().setNavigationBarColor(k.fondo);
        d.setContentView(v);
        d.show();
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
        scrivi(titolo, p == Passo.FINITO ? t : "Passo " + (p.ordinal() + 1) + " di " + Passo.FINITO.ordinal() + ". " + t);
        punto.setVisibility(p == Passo.FINITO ? View.VISIBLE : View.GONE);
        punto.getBackground().setTint(!ServizioOrologio.attivo(this) || ServizioOrologio.pausa(this) > 0 ? k.arancio
                : ServizioOrologio.problema.isEmpty() ? k.verde : k.rosso);
        scrivi(testo, x);
        testo.setVisibility(x.isEmpty() ? View.GONE : View.VISIBLE);
        scrivi(primo, uno);
        primo.setVisibility(uno.isEmpty() ? View.GONE : View.VISIBLE);
        primo.setEnabled(p != Passo.PROVA || !lavoro);
        primo.setAlpha(primo.isEnabled() ? 1 : .4f);
        scrivi(secondo, due);
        secondo.setVisibility(due.isEmpty() ? View.GONE : View.VISIBLE);
        anteprima.setVisibility(p.ordinal() >= Passo.PROVA.ordinal() ? View.VISIBLE : View.GONE);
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
                        + "• Prima di aggiornare il firmware dell'orologio spegni l'aggiornamento automatico.\n"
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

    private void cambiaStile(int quale) {
        Notifiche.scelte(this).edit().putInt("stile", quale).apply();
        cambiato();
    }

    /** Finché nella Galleria ci sono più foto, un tocco sull'orologio mostra glicemie vecchie. */
    private void galleria() {
        int n = Galleria.quante(this);
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Galleria dell'orologio");
        if (Galleria.aMano(this)) {
            b.setMessage("L'orologio non lascia togliere le foto all'app. Toglile da Huawei Health: Dispositivi, il tuo orologio, quadranti, "
                    + "Galleria. Tocca la croce su ogni foto tranne l'ultima, poi salva.\n\nFino ad allora non toccare il quadrante "
                    + "e controlla sempre \"vale fino alle\".")
                    .setPositiveButton("Riprova", (x, y) -> pulisci()).setNegativeButton("Chiudi", null).show();
        } else if (n > 1 && !Galleria.pulisci(this)) {
            b.setMessage("Sull'orologio ci sono " + n + " foto. Toccandolo ricompaiono i quadranti vecchi, con glicemie non più valide.\n\n"
                    + "Vuoi che l'app lasci solo il quadrante attuale, adesso e a ogni aggiornamento? Si cancellano anche eventuali foto tue "
                    + "messe nella Galleria da Huawei Health.")
                    .setPositiveButton("Lascia solo questo", (x, y) -> pulisci()).setNegativeButton("Non ora", null).show();
        } else {
            b.setMessage(n == 0 ? "Lo saprò al prossimo aggiornamento del quadrante."
                    : n == 1 ? "C'è solo il quadrante attuale: toccando l'orologio non cambia."
                    : "Ci sono ancora " + n + " foto: ci riprovo al prossimo aggiornamento.")
                    .setPositiveButton("Chiudi", null).show();
        }
    }

    private void pulisci() {
        Galleria.consenti(this);
        ServizioOrologio.prova(this);
        aggiorna();
    }

    private void cambiato() {
        aggiorna();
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

    /** Solo negli appunti: identifica l'orologio, quindi non finisce nel registro. */
    private void copiaCodice() {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Codice dell'orologio",
                ServizioOrologio.scelte(this).getString("codiceHuawei", "")));
        Toast.makeText(this, "Codice copiato: incollalo nel sito Huawei", Toast.LENGTH_LONG).show();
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
                        + "Finché lo tiene, le notifiche del telefono non arrivano al polso.")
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
        Passo p = passo();
        mostra(p);
        disegna(d, adesso);

        boolean attivo = ServizioOrologio.attivo(this), insieme = ServizioOrologio.insieme(this), ceduto = ServizioOrologio.ceduto(this);
        long inviata = ServizioOrologio.scelte(this).getLong("inviata", 0);
        boolean conOrologio = p.ordinal() >= Passo.PROVA.ordinal(), dati = adesso - a.ricevutoStato < 15 * Archivio.MINUTO;
        stato.setVisibility(conOrologio ? View.VISIBLE : View.GONE);
        scrivi(stato, (ServizioOrologio.stato.isEmpty() ? "" : ServizioOrologio.stato + "\n")
                + (ServizioOrologio.problema.isEmpty() ? "" : "Problema: " + ServizioOrologio.problema + "\n")
                + (dati ? "" : "AAPS non manda dati da " + quando(a.ricevutoStato, adesso) + ": aprilo e controlla\n")
                + "Ultimo quadrante mandato: " + quando(inviata, adesso));
        codice.setVisibility(ServizioOrologio.chiedeCodice ? View.VISIBLE : View.GONE);

        this.adesso.vista.setEnabled(!ServizioOrologio.alLavoro);
        this.adesso.nome.setAlpha(ServizioOrologio.alLavoro ? .4f : 1);
        vivo.acceso(attivo);
        allenamento.mostra(attivo);
        scrivi(allenamento.nome, ServizioOrologio.pausa(this) > 0 ? "Riprendi ora" : "Pausa per allenamento (1 ora)");
        int ritmo = Consumo.ritmo(this);
        scrivi(notaRitmo, ritmo == Ritmo.EQUILIBRATO ? "A ogni lettura, cioè ogni 5 minuti, se la glicemia si muove o è fuori dalle soglie. Se è ferma, ogni 10. Di notte come Risparmio."
                : ritmo == Ritmo.OGNI_LETTURA ? "Sempre ogni 5 minuti: il più puntuale e quello che consuma di più."
                : "Ogni 10 minuti, ma a ogni lettura se la glicemia è bassa o sta per esserlo.");

        int percento = Consumo.carica(this);
        carica.valore(percento < 0 ? "ancora ignota" : percento + "%");
        consumo.valore(Consumo.testo(this));
        invii.valore(String.valueOf(Consumo.invii(this)));
        glicemia.valore(quando(a.ricevutoStato, adesso));
        boli.valore(quando(a.ricevutoBoli, adesso));
        boolean target = !Double.isNaN(d.altro.target), basale = !Double.isNaN(d.altro.basale);
        terapia.valore(target && basale ? "ricevuti" : target ? "manca la basale" : basale ? "manca il target" : "non ancora ricevuti");
        Soglie g = Notifiche.soglie(this);
        for (int i = 0; i < 3; i++) soglie[i].valore(Formati.valore(g.valori[i], d.mmol));
        for (int i = 0; i < 4; i++) {
            scrivi(colori[i].nome, fascia(i));
            k.pallino(colori[i], g.colori[i]);
        }
        ora.valore(POSTI[Math.min(2, Galleria.ora(this, true) - 1)]);
        aspettoOra.valore(String.valueOf(Galleria.ora(this, false)));
        passi.acceso(!Notifiche.scelte(this).getBoolean("passiOrologio", false));

        convivenza.acceso(insieme);
        turno.mostra(attivo && !insieme);
        scrivi(turno.nome, ceduto ? "Riprendi il quadrante" : "Passa a Huawei Health");
        uso.mostra(!ServizioOrologio.vedeHuaweiHealth(this));
        avvisi.acceso(accese());
        cadenza.mostra(accese());
        cadenza.valore(attivo ? "se esco o rientro dalle soglie" : Messaggio.nomeCadenza(Notifiche.cadenza(this)));
        cadenza.vista.setEnabled(!attivo);
        ultimoAvviso.valore(quando(Notifiche.scelte(this).getLong("inviata", 0), adesso));
        agenda.acceso(Agenda.attiva(this));
        codiceHuawei.mostra(!ServizioOrologio.scelte(this).getString("codiceHuawei", "").isEmpty());
        codiceHuawei.valore("copia");
        String nome = ServizioOrologio.scelte(this).getString("nome", "");
        orologio.valore(nome.isEmpty() ? "scegli" : nome);
        orologio.vista.setEnabled(ServizioOrologio.consentito(this) && !attivo);
        batteria.mostra(!batteriaLibera());
        int foto = Galleria.quante(this);
        galleria.valore(foto == 0 ? "ancora ignoto" : Galleria.aMano(this) ? foto + ", da togliere a mano" : String.valueOf(foto));
        if (p == Passo.FINITO && foto > 1 && !chiestoGalleria && (!Galleria.pulisci(this) || Galleria.aMano(this))) {
            chiestoGalleria = true;
            galleria();
        }
        h.postDelayed(aggiorna, 1_000);
    }

    /** Riscrivere un testo uguale farebbe ridisegnare la pagina ogni secondo. */
    private static void scrivi(TextView t, String s) {
        if (!s.contentEquals(t.getText())) t.setText(s);
    }

    /** Ridisegna anteprima e miniature solo quando cambia qualcosa: sono sedici quadranti interi. */
    private void disegna(Dati d, long adesso) {
        if (anteprima.getVisibility() != View.VISIBLE) return;
        Aspetto a = Notifiche.aspetto(this);
        int stile = a.stile;
        String firma = a.firma() + "/" + d.altro.firma(adesso) + d.altro.basale + d.altro.passi + "/" + adesso / Archivio.MINUTO + "/" + d.bgTempo + "/"
                + d.boli.length + "/" + d.previste.length;
        if (firma.equals(disegnato)) return;
        disegnato = firma;
        polso.mostra(d, a);
        nomeStile.setText(polso.nomeStile());
        for (int i = 0; i < Stili.QUANTI; i++) {
            miniature[i].mostra(d, a.conStile(i));
            nomi[i].setTextColor(i == stile ? k.blu : k.tenue);
            nomi[i].setTypeface(i == stile ? k.medio : k.normale);
            ((View) miniature[i].getParent()).setBackground(i == stile ? Mattoni.tondo(k.blu, k.px(40)) : null);
        }
    }

    private static String quando(long t, long adesso) {
        long minuti = (adesso - t) / Archivio.MINUTO;
        return t == 0 ? "mai" : minuti < 1 ? "ora" : minuti + " min fa";
    }
}
