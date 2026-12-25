package it.quadrante.finto;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.Callable;

import io.github.escosis.hwtfaceswap.transport.WatchConnection;
import it.quadrante.orologio.ServizioOrologio;

/** Percorso completo su Android: dati di AAPS, servizio, collegamento, immagine ricevuta dall'orologio simulato. */
public final class Prova extends Instrumentation {

    private final OrologioFinto.Memoria m = new OrologioFinto.Memoria();
    private final StringBuilder esiti = new StringBuilder();
    private Context c;
    private int falliti;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        start();
    }

    @Override
    public void onStart() {
        c = getTargetContext();
        try {
            WatchConnection.canaleFinto = (epoca, ble, l) -> new OrologioFinto(m, epoca, ble, l);
            ServizioOrologio.scelte(c).edit().putString("mac", "AA:BB:CC:DD:EE:FF").putString("nome", "HUAWEI WATCH GT 3 Pro").apply();

            aaps(132, 600); // letta 10 minuti fa: scade fra un minuto
            Thread.sleep(6_000);
            ServizioOrologio.prova(c);
            esito("la prova arriva all'orologio", immagini(1, 40));
            salva("polso-1-prova");
            esito("dopo la prova il collegamento si chiude", attendi(20, () -> ServizioOrologio.stato.startsWith("Prova inviata")));

            ServizioOrologio.attiva(c, true);
            esito("attivazione dal vivo", immagini(2, 40));
            esito("alla scadenza l'immagine viene sostituita da sola", immagini(3, 75));
            salva("polso-2-scaduta");

            aaps(118, 1);
            esito("una nuova lettura aggiorna l'orologio", immagini(4, 60));
            salva("polso-3-lettura");
            aaps(64, 1);
            esito("lettura bassa", immagini(5, 60));
            salva("polso-4-bassa");
            Thread.sleep(15_000);
            esito("senza novità non invia altro", m.immagini.size() == 5);

            int prima = m.collegamenti;
            m.attuale.cade();
            esito("dopo una caduta si ricollega e reinvia", attendi(60, () -> m.collegamenti > prima) && immagini(6, 60));
            m.cadeAMeta = true;
            aaps(121, 1);
            esito("caduta durante l'invio, poi recupero", immagini(7, 90));
            salva("polso-5-recupero");

            esito("avvisi al polso solo ai passaggi di soglia " + m.notifiche, m.notifiche.size() == 2
                    && m.notifiche.get(0).contains("|BASSA 64") && m.notifiche.get(1).contains("|121"));
            c.startActivity(new Intent().setClassName("info.nightscout.androidaps", "info.nightscout.androidaps.Avvisa")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            esito("notifica di un'altra app portata al polso " + m.notifiche, attendi(40, () -> m.notifiche.size() == 3)
                    && m.notifiche.get(2).equals("info.nightscout.androidaps|Anna|Finto AAPS|Ci vediamo alle 8, porto il dolce è"));
            Thread.sleep(1_000);

            // Turni con Huawei Health
            ServizioOrologio.respiro = 5_000;
            c.startActivity(c.getPackageManager().getLaunchIntentForPackage("com.huawei.health"));
            esito("aprendo Huawei Health l'orologio passa a lei da solo", attendi(20, () -> ServizioOrologio.ceduto(c)));
            esito("prima di cedere l'orologio toglie la glicemia", immagini(8, 30));
            salva("polso-6-pausa");
            esito("l'orologio è libero", attendi(20, () -> !m.collegato && ServizioOrologio.stato.startsWith("In pausa")));
            m.healthAperta = true;
            aaps(124, 1);
            Thread.sleep(6_000);
            esito("mentre Huawei Health è sullo schermo non la disturba", m.rifiuti == 0);
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Thread.sleep(3_000);
            aaps(125, 1);
            Thread.sleep(6_000);
            aaps(126, 1);
            esito("con Huawei Health aperta aspetta senza errori", attendi(20, () -> m.rifiuti > 0) && !m.collegato
                    && ServizioOrologio.ceduto(c) && ServizioOrologio.problema.isEmpty());
            m.healthAperta = false;
            aaps(127, 1);
            esito("chiusa Huawei Health il quadrante riparte da solo", immagini(9, 60) && !ServizioOrologio.ceduto(c));

            // Convivenza: prima un orologio che la rifiuta, poi uno che la accetta
            m.healthAperta = true;
            ServizioOrologio.provaInsieme(c);
            esito("convivenza rifiutata: lo dice e lascia l'orologio a Huawei Health", attendi(40, () ->
                    ServizioOrologio.problema.startsWith("Con Huawei Health aperta")) && !ServizioOrologio.insieme(c) && ServizioOrologio.ceduto(c));
            m.accettaBle = true;
            ServizioOrologio.provaInsieme(c);
            esito("convivenza accettata", immagini(10, 40) && attendi(20, () -> ServizioOrologio.insieme(c) && !m.collegato));
            aaps(131, 1);
            esito("in convivenza entra, invia ed esce", immagini(11, 60) && attendi(20, () -> !m.collegato) && m.collegamentiBle == 2);
            m.healthAperta = m.accettaBle = false;
            ServizioOrologio.soloTurni(c);
            esito("ritorno ai turni", immagini(12, 60) && m.collegato);

            m.chiave = null;
            m.attuale.cade();
            esito("chiave dimenticata dall'orologio: chiede il consenso", attendi(60, () -> ServizioOrologio.chiedeRiabbina));
            Thread.sleep(3_000);
            esito("senza consenso non riabbina", m.immagini.size() == 12 && m.chiave == null);
            ServizioOrologio.riabbina(c);
            esito("con il consenso riparte", immagini(13, 60));

            m.erroreFile = 140009;
            aaps(122, 1);
            esito("orologio pieno: si ferma e lo dice", attendi(60, () -> !ServizioOrologio.attivo(c))
                    && ServizioOrologio.problema.startsWith("Spazio"));
            esito("nessuna anomalia vista dall'orologio " + m.anomalie + ", codici chiesti " + m.codiciChiesti, m.anomalie.isEmpty() && m.codiciChiesti == 2);
        } catch (Throwable t) {
            esito("eccezione " + t, false);
        }
        Bundle b = new Bundle();
        b.putString(Instrumentation.REPORT_KEY_STREAMRESULT, esiti + "Orologio simulato, prove fallite: " + falliti + "\n");
        finish(falliti == 0 ? Activity.RESULT_OK : 1, b);
    }

    private void aaps(int bg, int etaSecondi) {
        c.startActivity(new Intent().setClassName("info.nightscout.androidaps", "info.nightscout.androidaps.Trasmetti")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("bg", bg).putExtra("eta", etaSecondi));
    }

    private boolean immagini(int quante, int secondi) throws Exception {
        return attendi(secondi, () -> m.immagini.size() >= quante) && m.immagini.size() == quante;
    }

    private static boolean attendi(int secondi, Callable<Boolean> fatto) throws Exception {
        for (int i = 0; i < secondi * 5; i++) {
            if (fatto.call()) return true;
            Thread.sleep(200);
        }
        return false;
    }

    private void esito(String nome, boolean ok) {
        if (!ok) falliti++;
        esiti.append(ok ? "OK      " : "FALLITA ").append(nome)
                .append(ok ? "" : " [immagini " + m.immagini.size() + ", stato " + ServizioOrologio.stato + ", problema " + ServizioOrologio.problema + "]").append('\n');
    }

    /** Rilegge il file come farebbe l'orologio (24 bit) e ne salva una copia PNG. */
    private void salva(String nome) throws Exception {
        byte[] b = m.immagini.get(m.immagini.size() - 1);
        if (b[2] != (byte) 0x88 || b[3] != 0x08) throw new IllegalStateException("testata");
        int w = tre(b, 4) & 0xFFFF, h = tre(b, 6) & 0xFFFF, i = 0, k = 8;
        int[] px = new int[w * h];
        while (i < px.length) {
            int v = tre(b, k);
            k += 3;
            int n = 1;
            if (v == 0x456789) {
                v = tre(b, k);
                n = tre(b, k + 3);
                k += 6;
            }
            while (n-- > 0) px[i++] = 0xFF000000 | v;
        }
        try (FileOutputStream o = new FileOutputStream(new File(c.getExternalFilesDir(null), nome + ".png"))) {
            Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, o);
        }
    }

    private static int tre(byte[] b, int k) {
        return (b[k] & 255) | (b[k + 1] & 255) << 8 | (k + 2 < b.length ? (b[k + 2] & 255) << 16 : 0);
    }
}
