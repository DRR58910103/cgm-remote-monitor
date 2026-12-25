package it.quadrante.orologio;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.json.JSONException;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Canale;
import it.quadrante.comune.Dati;
import it.quadrante.comune.VistaQuadrante;

/**
 * Quadrante a schermo intero. Tocco: cambia la finestra del grafico. Pressione lunga in alto: stile
 * successivo; in basso: tiene acceso lo schermo oppure torna allo spegnimento normale.
 */
public final class Quadrante extends Activity {

    private static final int[][] SPOSTAMENTI = {{0, 0}, {2, 1}, {1, -2}, {-2, -1}, {-1, 2}};

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ExecutorService rete = Executors.newSingleThreadExecutor();
    private final Collegamento telefono = new Collegamento();
    private final Runnable battito = this::battito;

    private SharedPreferences memoria;
    private VistaQuadrante vista;
    private volatile boolean visibile;
    private boolean inCorso;
    private long ultimaRichiesta;
    private Dati dati = Dati.vuoti(0);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        memoria = getSharedPreferences("quadrante", MODE_PRIVATE);
        telefono.preferito = memoria.getString("telefono", null);

        vista = new VistaQuadrante(this);
        vista.finestra(memoria.getInt("finestra", 0));
        vista.stile(memoria.getInt("stile", 0));
        vista.comandi(new VistaQuadrante.Comandi() {
            @Override
            public void calcolatore() {
                comanda(Canale.CALCOLATORE);
            }

            @Override
            public void target() {
                comanda(Canale.TARGET);
            }
        });
        vista.setOnLongClickListener(v -> {
            if (vista.toccoInAlto()) {
                vista.stile(vista.stile() + 1);
                memoria.edit().putInt("stile", vista.stile()).apply();
                messaggio(vista.nomeStile());
                return true;
            }
            boolean acceso = !memoria.getBoolean("acceso", false);
            memoria.edit().putBoolean("acceso", acceso).apply();
            schermo(acceso);
            messaggio(acceso ? "Schermo sempre acceso" : "Spegnimento normale");
            return true;
        });
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(Color.BLACK);
        f.addView(vista, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        setContentView(f);
        schermo(memoria.getBoolean("acceso", false));

        String salvati = memoria.getString("dati", null);
        if (salvati != null) {
            try {
                dati = Dati.daJson(salvati);
                vista.mostra(dati, memoria.getLong("scarto", 0));
            } catch (JSONException e) {
                memoria.edit().remove("dati").apply();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        visibile = true;
        ultimaRichiesta = 0;
        vista.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        battito();
    }

    @Override
    protected void onPause() {
        visibile = false;
        h.removeCallbacks(battito);
        memoria.edit().putInt("finestra", vista.finestra()).apply();
        rete.execute(telefono::chiudi); // a schermo spento il collegamento non serve
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        rete.shutdown();
        super.onDestroy();
    }

    /** Ridisegna a ogni cambio di minuto e chiede i dati al telefono ogni minuto. */
    private void battito() {
        h.removeCallbacks(battito);
        if (!visibile) return;
        long ora = System.currentTimeMillis();
        int[] s = SPOSTAMENTI[(int) (ora / Archivio.MINUTO % SPOSTAMENTI.length)];
        vista.sposta(s[0], s[1]);
        if (!inCorso && ora - ultimaRichiesta >= 55_000) richiedi(ora);
        h.postDelayed(battito, Archivio.MINUTO - ora % Archivio.MINUTO + 50);
    }

    private void richiedi(long ora) {
        inCorso = true;
        ultimaRichiesta = ora;
        if (dati.bgTempo == 0) vista.avviso("cerco il telefono…");
        rete.execute(() -> {
            try {
                Dati d = telefono.dati();
                long scarto = d.adesso - System.currentTimeMillis();
                memoria.edit().putString("dati", d.inJson()).putLong("scarto", scarto)
                        .putString("telefono", telefono.preferito).apply();
                h.post(() -> {
                    dati = d;
                    vista.avviso(d.bgTempo == 0 ? "AAPS non ha inviato dati" : null);
                    vista.mostra(d, scarto);
                });
            } catch (IOException | RuntimeException e) {
                h.post(() -> vista.avviso(e.getMessage()));
            } finally {
                h.post(() -> inCorso = false);
            }
        });
    }

    /** Chiede al telefono di aprire AAPS. La conferma di qualsiasi dose o target resta in AAPS. */
    private void comanda(int richiesta) {
        vista.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        messaggio("Apro AAPS sul telefono…");
        rete.execute(() -> {
            String esito;
            try {
                esito = telefono.chiedi(richiesta);
            } catch (IOException | RuntimeException e) {
                esito = e.getMessage();
            }
            String testo = esito;
            h.post(() -> messaggio(testo));
        });
    }

    private void messaggio(String testo) {
        Toast.makeText(this, testo, Toast.LENGTH_SHORT).show();
    }

    private void schermo(boolean acceso) {
        if (acceso) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
}
