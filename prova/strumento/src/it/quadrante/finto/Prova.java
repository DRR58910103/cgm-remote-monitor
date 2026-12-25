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
import it.quadrante.comune.Dati;
import it.quadrante.comune.Ritmo;
import it.quadrante.orologio.Consumo;
import it.quadrante.orologio.Diario;
import it.quadrante.orologio.Galleria;
import it.quadrante.orologio.ServizioOrologio;
import it.quadrante.ponte.Deposito;
import it.quadrante.ponte.Notifiche;

/** Percorso completo su Android: dati di AAPS, servizio, collegamento, immagine ricevuta dall'orologio simulato. */
public final class Prova extends Instrumentation {

    private final OrologioFinto.Memoria m = new OrologioFinto.Memoria();
    private final StringBuilder esiti = new StringBuilder();
    private Context c;
    private int falliti;
    private String soloGalleria;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        soloGalleria = b == null ? null : b.getString("galleria");
        start();
    }

    @Override
    public void onStart() {
        c = getTargetContext();
        if (soloGalleria != null) {
            // Prepara lo stato in cui si trova chi aggiorna dalla 8.0, per provare la pagina.
            int n = Integer.parseInt(soloGalleria);
            c.getSharedPreferences("galleria", 0).edit().putInt("foto", n).putBoolean("pulisci", n == 1).putInt("modo", 0).commit();
            finish(Activity.RESULT_OK, new Bundle());
            return;
        }
        try {
            WatchConnection.canaleFinto = (epoca, ble, l) -> new OrologioFinto(m, epoca, ble, l);
            ServizioOrologio.scelte(c).edit().putString("mac", "AA:BB:CC:DD:EE:FF").putString("nome", "HUAWEI WATCH GT 3 Pro").apply();
            m.healthViva = m.healthCollegata = true;
            Consumo.ritmo(c, Ritmo.OGNI_LETTURA);

            // Convivenza: Huawei Health è in funzione e tiene l'orologio
            aaps(132, 600); // letta 10 minuti fa: scade fra un minuto
            Thread.sleep(6_000);
            ServizioOrologio.prova(c);
            esito("con Huawei Health collegata il primo quadrante arriva", immagini(1, 40));
            salva("polso-1-prova");
            esito("subito dopo l'orologio torna a Huawei Health", attendi(20, this::restituito));

            ServizioOrologio.attiva(c, true);
            esito("attivazione dal vivo", immagini(2, 40) && attendi(20, this::restituito));
            esito("alla scadenza l'immagine viene sostituita da sola", immagini(3, 75));
            salva("polso-2-scaduta");
            aaps(118, 1);
            esito("una nuova lettura aggiorna l'orologio", immagini(4, 60) && attendi(20, this::restituito));
            salva("polso-3-lettura");
            aaps(64, 1);
            esito("lettura bassa", immagini(5, 60) && attendi(20, this::restituito));
            salva("polso-4-bassa");
            Thread.sleep(15_000);
            esito("senza novità non disturba l'orologio", m.immagini.size() == 5 && m.healthCollegata);
            m.cadeAMeta = true;
            aaps(121, 1);
            esito("caduta durante l'invio, poi recupero", immagini(6, 90) && attendi(20, this::restituito));
            salva("polso-5-recupero");
            m.healthOstinata = m.healthCollegata = true;
            aaps(135, 1);
            esito("se l'orologio non lascia entrare lo dice", attendi(60, () -> ServizioOrologio.problema.startsWith("L'orologio non lascia entrare")));
            m.healthOstinata = false;
            esito("appena può recupera da sola", immagini(7, 60) && attendi(20, () -> restituito() && ServizioOrologio.problema.isEmpty()));

            // Modo a turni: l'app tiene l'orologio e lo cede quando si apre Huawei Health
            ServizioOrologio.respiro = 5_000;
            ServizioOrologio.modo(c, false);
            esito("a turni: rinnova da sola la chiave e tiene l'orologio", immagini(8, 60) && attendi(5, () -> m.collegato));
            aaps(63, 1);
            esito("avviso di soglia al polso", immagini(9, 60) && attendi(10, () -> m.notifiche.get(m.notifiche.size() - 1).contains("|BASSA 63")));
            c.startActivity(c.getPackageManager().getLaunchIntentForPackage("com.huawei.health"));
            esito("aprendo Huawei Health toglie la glicemia e le lascia l'orologio", immagini(10, 40) && attendi(20, this::restituito)
                    && ServizioOrologio.ceduto(c));
            salva("polso-6-pausa");
            int prima = m.rifiuti;
            aaps(124, 1);
            Thread.sleep(16_000);
            esito("mentre Huawei Health è sullo schermo non la disturba", m.rifiuti == prima && m.healthCollegata);
            c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Thread.sleep(3_000);
            aaps(127, 1);
            esito("chiusa Huawei Health il quadrante riparte da solo", immagini(11, 60) && !ServizioOrologio.ceduto(c));
            ServizioOrologio.modo(c, true);
            esito("ritorno alla convivenza", immagini(12, 60) && attendi(20, this::restituito));

            ServizioOrologio.pausa(c, true);
            esito("pausa per allenamento: toglie la glicemia e lascia l'orologio", immagini(13, 60) && attendi(20, this::restituito));
            salva("polso-7-allenamento");
            int tocchi = m.rifiuti + m.collegamenti, avvisiPrima = m.notifiche.size();
            aaps(60, 1);
            Thread.sleep(4_000);
            aaps(140, 1);
            Thread.sleep(16_000);
            esito("durante la pausa non tocca mai l'orologio, nemmeno per un avviso", m.rifiuti + m.collegamenti == tocchi && m.notifiche.size() == avvisiPrima);
            ServizioOrologio.pausa(c, false);
            esito("finita la pausa riparte", immagini(14, 60) && attendi(20, this::restituito));

            esito("batteria dell'orologio letta: " + Consumo.carica(c) + "%, invii " + Consumo.invii(c), Consumo.carica(c) == 78 && Consumo.invii(c) >= 11);
            int primaDoppia = m.immagini.size();
            aaps(137, 1); // stessa fascia dei 140 al polso
            Thread.sleep(16_000);
            esito("la stessa lettura ripetuta non fa un secondo invio", m.immagini.size() == primaDoppia && m.healthCollegata);
            Consumo.ritmo(c, Ritmo.RISPARMIO);
            tocchi = m.rifiuti + m.collegamenti;
            aaps(133, 1);
            Thread.sleep(16_000);
            esito("in risparmio una lettura ferma non disturba l'orologio", m.rifiuti + m.collegamenti == tocchi);
            aaps(150, 1);
            esito("ma una soglia attraversata sì", immagini(15, 60) && attendi(20, this::restituito));
            Consumo.ritmo(c, Ritmo.OGNI_LETTURA);

            esito("si accorge delle foto accumulate: " + Galleria.quante(c), Galleria.quante(c) == m.galleria.size() && m.galleria.size() > 10
                    && !Galleria.pulisci(c));
            Galleria.consenti(c);
            ServizioOrologio.prova(c);
            esito("dopo il consenso resta una foto sola", immagini(16, 60) && attendi(20, this::restituito) && m.galleria.size() == 1
                    && Galleria.quante(c) == 1);
            Notifiche.scelte(c).edit().putInt("stile", 4).commit();
            ServizioOrologio.prova(c);
            esito("cambiato stile resta una foto sola", immagini(17, 60) && attendi(20, this::restituito) && m.galleria.size() == 1);
            salva("polso-8-stile");
            esito("ora in basso e niente passi dell'orologio", m.posizione == 2 && m.stile == 1 && m.datoSotto == 8);
            m.ostinato = true;
            ServizioOrologio.prova(c);
            esito("orologio che non lascia togliere: il quadrante arriva e l'app lo dice", immagini(18, 60) && attendi(20, this::restituito)
                    && m.galleria.size() == 2 && Galleria.aMano(c) && ServizioOrologio.problema.isEmpty());
            m.ostinato = false;
            // Lo stato in cui la 8.1 ha lasciato il GT 3 Pro vero: ora invisibile. La 9.0 invece l'aveva messa in alto.
            m.posizione = 50;
            m.stile = m.datoSotto = 49;
            ServizioOrologio.prova(c);
            esito("impostazioni rovinate rimesse a posto", immagini(19, 60) && attendi(20, this::restituito) && m.posizione == 2 && m.stile == 1
                    && m.datoSotto == 8 && m.galleria.size() == 1 && !Galleria.aMano(c));
            int avvisi = m.notifiche.size();
            ServizioOrologio.notifica(c, "Prova diretta", "Ponte", "testo", c.getPackageName());
            esito("notifica di prova in convivenza", attendi(40, () -> m.notifiche.size() == avvisi + 1) && immagini(20, 30) && attendi(20, this::restituito));
            Notifiche.scelte(c).edit().putInt("stile", 0).commit();

            Notifiche.scelte(c).edit().putInt("pagina", 1).putInt("soglia0", 80).putInt("soglia1", 150).putInt("colore1", 0xFF64C8FF).commit();
            ServizioOrologio.prova(c);
            Dati.Altro x = Deposito.apri(c).istantanea(System.currentTimeMillis()).altro;
            esito("pagina dei grafici con soglie e colori scelti", immagini(21, 60) && attendi(20, this::restituito));
            salva("polso-9-grafici");
            esito("passi, target e basale: " + x.passi + ", " + x.target + ", " + x.percento + "%", x.passi == 5581 && x.target == 140 && x.percento == 120
                    && x.carboidrati.length > 0 && m.datoSotto == 8);
            m.senzaPassi = true;
            Notifiche.scelte(c).edit().putInt("pagina", 0).remove("soglia0").remove("soglia1").remove("colore1").commit();
            ServizioOrologio.prova(c);
            esito("orologio che non dice i passi: il quadrante arriva lo stesso", immagini(22, 60) && attendi(20, this::restituito));
            m.senzaPassi = false;
            int chiesti = m.passiChiesti;
            Notifiche.scelte(c).edit().putBoolean("passiOrologio", true).commit();
            ServizioOrologio.prova(c);
            esito("passi scritti dall'orologio", immagini(23, 60) && attendi(20, this::restituito) && m.passiChiesti == chiesti && m.datoSotto == 1);
            Notifiche.scelte(c).edit().remove("passiOrologio").commit();

            String r = Diario.completo(c, "prova");
            esito("codice dell'orologio letto e fuori dal registro", ServizioOrologio.scelte(c).getString("codiceHuawei", "").length() == 64 && !r.contains("0A1B2C3D"));
            esito("registro senza dati riservati", !r.contains("AA:BB") && !r.contains("482913")
                    && !r.contains("118 ↗") && !r.contains("BASSA") && r.contains("Quadrante cambiato in") && r.contains("respinto dopo")
                    && r.length() < 60_000);
            try (FileOutputStream o = new FileOutputStream(new File(c.getExternalFilesDir(null), "registro.txt"))) {
                o.write(r.getBytes("UTF-8"));
            }

            m.erroreFile = 140009;
            aaps(122, 1);
            esito("orologio pieno: si ferma e lo dice", attendi(60, () -> !ServizioOrologio.attivo(c))
                    && attendi(5, () -> ServizioOrologio.problema.startsWith("Spazio")));
            esito("nessuna anomalia vista dall'orologio " + m.anomalie, m.anomalie.isEmpty());
            ServizioOrologio.scelte(c).edit().putBoolean("consenso", true).commit();
            Thread.sleep(1_000);
        } catch (Throwable t) {
            esito("eccezione " + t, false);
        }
        Bundle b = new Bundle();
        b.putString(Instrumentation.REPORT_KEY_STREAMRESULT, esiti + "Orologio simulato, prove fallite: " + falliti + "\n");
        finish(falliti == 0 ? Activity.RESULT_OK : 1, b);
    }

    private boolean restituito() {
        return !m.collegato && m.healthCollegata;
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
