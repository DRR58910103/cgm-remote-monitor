package it.quadrante.ponte;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.VistaQuadrante;

/** Guida in tre passi, con verifica dal vivo, e quadrante completo sullo schermo del telefono. */
public final class PaginaPrincipale extends Activity {

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable aggiorna = this::aggiorna;
    private VistaQuadrante vista;
    private TextView passo1, passo2, passo3, passo4;
    private Button permessi, batteria, aaps, cadenza, attive;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int m = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(m, 2 * m, m, 2 * m);

        passo1 = testo(l, m);
        permessi = pulsante(l, "Consenti le notifiche", () -> requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1));
        batteria = pulsante(l, "Togli le restrizioni batteria", this::chiediBatteria);

        passo2 = testo(l, m);
        aaps = pulsante(l, "Apri AAPS", this::apriAaps);

        passo3 = testo(l, m);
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

        passo4 = testo(l, m);
        vista = new VistaQuadrante(this);
        vista.stile(Notifiche.scelte(this).getInt("stile", 0));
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
        Button stile = new Button(this);
        stile.setAllCaps(false);
        stile.setText("Stile: " + vista.nomeStile());
        stile.setOnClickListener(v -> {
            vista.stile(vista.stile() + 1);
            Notifiche.scelte(this).edit().putInt("stile", vista.stile()).apply();
            stile.setText("Stile: " + vista.nomeStile());
        });
        l.addView(stile);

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

    private void aggiorna() {
        h.removeCallbacks(aggiorna);
        long adesso = System.currentTimeMillis();
        Archivio a = Deposito.apri(this);
        Dati d = a.istantanea(adesso);
        vista.mostra(d, 0);

        // Prima di Android 13 il permesso non esiste e le notifiche sono già consentite.
        boolean notifiche = android.os.Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean libero = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        permessi.setVisibility(notifiche ? View.GONE : View.VISIBLE);
        batteria.setVisibility(libero ? View.GONE : View.VISIBLE);
        passo1.setText(titolo(1, "Permessi", notifiche && libero)
                + "Su Xiaomi e Poco attiva anche Avvio automatico per questa app.");

        boolean stato = a.ricevutoStato > 0 && adesso - a.ricevutoStato < 15 * Archivio.MINUTO, boli = a.ricevutoBoli > 0;
        aaps.setVisibility(stato && boli ? View.GONE : View.VISIBLE);
        passo2.setText(titolo(2, "Dati da AAPS", stato && boli)
                + (stato ? "✓ " : "✗ ") + "Glicemia e IOB: " + quando(a.ricevutoStato, adesso) + "\n"
                + (boli ? "✓ " : "✗ ") + "Boli e SMB: " + quando(a.ricevutoBoli, adesso)
                + (stato ? "" : "\nIn AAPS apri Configurazione, Sincronizzazione e attiva \"App companion esterne\".")
                + (boli ? "" : "\nNello stesso elenco attiva \"xDrip+\", poi nella sua scheda lancia Sincronizzazione completa."));

        passo3.setText("3. Notifiche sull'orologio\nIn Huawei Health apri il tuo orologio, poi Notifiche, e attiva Ponte Quadrante. "
                + "Tieni bloccato lo schermo del telefono durante la prova.\nUltima glicemia inviata: "
                + quando(Notifiche.scelte(this).getLong("inviata", 0), adesso));
        cadenza.setText("Invio: " + Messaggio.nomeCadenza(Notifiche.cadenza(this)));
        attive.setText(accese() ? "Sospendi le notifiche" : "Riprendi le notifiche");
        passo4.setText("Quadrante sul telefono\nTocca il grafico per 3, 6 o 1 ora. I due pulsanti aprono AAPS.");
        h.postDelayed(aggiorna, 5_000);
    }

    private static String titolo(int n, String nome, boolean fatto) {
        return n + ". " + nome + (fatto ? ": fatto\n" : "\n");
    }

    private static String quando(long t, long adesso) {
        long minuti = (adesso - t) / Archivio.MINUTO;
        return t == 0 ? "mai" : minuti < 1 ? "ora" : minuti + " min fa";
    }
}
