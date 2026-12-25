package it.quadrante.ponte;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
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

import java.io.IOException;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.VistaQuadrante;

/** Guida in quattro passi, con verifica dal vivo di ciascuno, e anteprima del quadrante. */
public final class PaginaPrincipale extends Activity {

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable aggiorna = this::aggiorna;
    private VistaQuadrante vista;
    private TextView passo1, passo2, passo3, passo4;
    private Button permessi, batteria, aaps, installa, diretta;
    private EditText indirizzo;
    private boolean installazione;
    private String esito = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int m = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(m, 2 * m, m, 2 * m);

        passo1 = testo(l, m);
        permessi = pulsante(l, "Consenti Bluetooth e notifiche", () -> requestPermissions(new String[]{
                Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.POST_NOTIFICATIONS}, 1));
        batteria = pulsante(l, "Togli le restrizioni batteria", this::chiediBatteria);

        passo2 = testo(l, m);
        aaps = pulsante(l, "Apri AAPS", () -> {
            Intent i = ApriAaps.avvio(this);
            if (i != null) startActivity(i);
        });

        passo3 = testo(l, m);
        indirizzo = new EditText(this);
        indirizzo.setSingleLine(true);
        indirizzo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        indirizzo.setHint("indirizzo:porta letti sull'orologio");
        indirizzo.setText(getPreferences(MODE_PRIVATE).getString("orologio", Installatore.reteLocale()));
        l.addView(indirizzo);
        installa = pulsante(l, "Installa sull'orologio", this::installa);

        passo4 = testo(l, m);
        vista = new VistaQuadrante(this);
        vista.comandi(new VistaQuadrante.Comandi() {
            @Override
            public void calcolatore() {
                ApriAaps.apri(PaginaPrincipale.this, true);
            }

            @Override
            public void target() {
                ApriAaps.apri(PaginaPrincipale.this, false);
            }
        });
        l.addView(vista, new LinearLayout.LayoutParams(-1, -2));
        Button stile = new Button(this);
        stile.setText("Stile: " + vista.nomeStile());
        stile.setOnClickListener(v -> {
            vista.stile(vista.stile() + 1);
            stile.setText("Stile: " + vista.nomeStile());
        });
        l.addView(stile);
        diretta = pulsante(l, "Apri AAPS senza notifica (facoltativo)", () -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));

        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(l);
        setContentView(s);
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
        b.setOnClickListener(v -> r.run());
        l.addView(b);
        return b;
    }

    @SuppressLint("BatteryLife")
    private void chiediBatteria() {
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + getPackageName())));
    }

    private void installa() {
        String s = indirizzo.getText().toString().trim();
        String[] q = s.split(":");
        int porta = 5555;
        boolean valido = q.length <= 2 && q[0].matches("\\d{1,3}(\\.\\d{1,3}){3}");
        if (valido && q.length == 2) {
            valido = q[1].matches("\\d{1,5}") && Integer.parseInt(q[1]) <= 65535;
            if (valido) porta = Integer.parseInt(q[1]);
        }
        if (!valido) {
            esito = "Scrivi l'indirizzo come appare sull'orologio, per esempio 192.168.1.23:5555";
            aggiorna();
            return;
        }
        getPreferences(MODE_PRIVATE).edit().putString("orologio", s).apply();
        installazione = true;
        int p = porta;
        new Thread(() -> {
            String fine = null;
            try {
                Installatore.installa(getApplicationContext(), q[0], p, t -> h.post(() -> mostra(t)));
            } catch (IOException | RuntimeException e) {
                fine = e.getMessage();
            }
            String errore = fine;
            h.post(() -> {
                installazione = false;
                if (errore != null) esito = "Problema: " + errore;
                aggiorna();
            });
        }, "installatore").start();
        aggiorna();
    }

    private void mostra(String t) {
        esito = t;
        aggiorna();
    }

    private void aggiorna() {
        h.removeCallbacks(aggiorna);
        Ponte.avvia(this);
        long adesso = System.currentTimeMillis();
        Archivio a = Deposito.apri(this);
        Dati d = a.istantanea(adesso);
        vista.mostra(d, 0);

        boolean bt = Ponte.permessoBluetooth(this);
        boolean libero = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        permessi.setVisibility(bt ? View.GONE : View.VISIBLE);
        batteria.setVisibility(libero ? View.GONE : View.VISIBLE);
        passo1.setText(titolo(1, "Permessi", bt && libero)
                + (bt && libero ? "Su Xiaomi e Poco attiva anche Avvio automatico per questa app." : "Servono per restare collegati all'orologio."));

        boolean stato = recente(a.ricevutoStato, adesso), boli = a.ricevutoBoli > 0;
        aaps.setVisibility(stato && boli ? View.GONE : View.VISIBLE);
        passo2.setText(titolo(2, "Dati da AAPS", stato && boli)
                + segno(stato) + "Glicemia e IOB: " + quando(a.ricevutoStato, adesso) + "\n"
                + segno(boli) + "Boli e SMB: " + quando(a.ricevutoBoli, adesso)
                + (stato ? "" : "\nIn AAPS apri Configurazione, Sincronizzazione e attiva \"App companion esterne\" (prima si chiamava Samsung Tizen).")
                + (boli ? "" : "\nNello stesso elenco attiva \"xDrip+\", poi nella sua scheda lancia Sincronizzazione completa."));

        boolean visto = Ponte.ultimoOrologio > 0;
        installa.setEnabled(!installazione);
        passo3.setText(titolo(3, "App sull'orologio", visto)
                + "Sull'orologio: Impostazioni, Informazioni, tocca più volte il numero di versione. Poi nelle opzioni "
                + "sviluppatore attiva Debug HDC e Debug via Wi-Fi. Stessa rete Wi-Fi del telefono."
                + (esito.isEmpty() ? "" : "\n\n" + esito));

        passo4.setText(titolo(4, "Collegamento", visto)
                + "Orologio " + Ponte.nomeOrologio + ": " + quando(Ponte.ultimoOrologio, adesso)
                + (Ponte.errore == null ? "" : "\nProblema: " + Ponte.errore)
                + "\nQui sotto vedi il quadrante con i tuoi dati.");
        diretta.setVisibility(Settings.canDrawOverlays(this) ? View.GONE : View.VISIBLE);
        h.postDelayed(aggiorna, 5_000);
    }

    private static String titolo(int n, String nome, boolean fatto) {
        return n + ". " + nome + (fatto ? ": fatto\n" : "\n");
    }

    private static String segno(boolean ok) {
        return ok ? "✓ " : "✗ ";
    }

    private static boolean recente(long quando, long adesso) {
        return quando > 0 && adesso - quando < 15 * Archivio.MINUTO;
    }

    private static String quando(long t, long adesso) {
        long minuti = (adesso - t) / Archivio.MINUTO;
        return t == 0 ? "mai ricevuto" : minuti < 1 ? "ora" : minuti + " min fa";
    }
}
