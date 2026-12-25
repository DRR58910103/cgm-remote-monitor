package it.quadrante.orologio;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Ritmo;
import it.quadrante.ponte.Deposito;
import it.quadrante.ponte.Notifiche;

/**
 * Registro da copiare o inviare quando qualcosa non va: che cosa ha fatto l'app, in che stato è il telefono
 * e che cosa ha risposto l'orologio. Mai glicemie, dosi, testi delle notifiche, indirizzi, codici o chiavi.
 */
public final class Diario {

    private static final int MASSIMO = 60_000;
    private static final int RIGHE_APP = 160, RIGHE_OROLOGIO = 220;

    private Diario() { }

    public static synchronized void scrivi(Context c, String evento) {
        Log.i(Deposito.TAG, evento);
        File f = file(c);
        try {
            if (f.length() > MASSIMO) {
                String s = testo(f);
                Files.write(f.toPath(), s.substring(s.indexOf('\n', s.length() - MASSIMO / 2) + 1).getBytes(StandardCharsets.UTF_8));
            }
            try (OutputStream o = new FileOutputStream(f, true)) {
                o.write((new SimpleDateFormat("dd/MM HH:mm:ss", Locale.ITALY).format(new Date()) + "  "
                        + evento.replace('\n', ' ') + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            Log.w(Deposito.TAG, "Registro non scritto", e);
        }
    }

    /** Un arresto dell'app finisce nel registro insieme al punto in cui è avvenuto. */
    public static void sorveglia(Context c) {
        Thread.UncaughtExceptionHandler prima = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            StringBuilder b = new StringBuilder("ARRESTO ").append(e);
            for (int i = 0; i < Math.min(8, e.getStackTrace().length); i++) b.append(" < ").append(e.getStackTrace()[i]);
            scrivi(c, b.toString());
            if (prima != null) prima.uncaughtException(t, e);
        });
    }

    public static String completo(Context c, String passo) {
        long adesso = System.currentTimeMillis();
        SharedPreferences s = ServizioOrologio.scelte(c);
        Archivio a = Deposito.apri(c);
        StringBuilder b = new StringBuilder("REGISTRO PONTE QUADRANTE\n");
        riga(b, "App", versione(c, c.getPackageName()) + ", " + new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.ITALY).format(new Date(adesso)));
        riga(b, "Telefono", Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + Build.DISPLAY);
        riga(b, "Huawei Health", versione(c, Guardia.HEALTH));
        riga(b, "AAPS", versione(c, "info.nightscout.androidaps"));
        riga(b, "Guida", passo);
        riga(b, "Permessi", "notifiche=" + permesso(c, "android.permission.POST_NOTIFICATIONS")
                + " bluetooth=" + ServizioOrologio.consentito(c)
                + " batteria=" + c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName())
                + " utilizzo=" + Guardia.concessa(c)
                + " calendario=" + permesso(c, "android.permission.WRITE_CALENDAR"));
        BluetoothManager bm = c.getSystemService(BluetoothManager.class);
        riga(b, "Bluetooth", bm == null || bm.getAdapter() == null ? "assente" : bm.getAdapter().isEnabled() ? "acceso" : "spento");
        riga(b, "Orologio", s.getString("mac", "").isEmpty() ? "non scelto" : s.getString("nome", "senza nome"));
        riga(b, "Modo", (ServizioOrologio.insieme(c) ? "convivenza" : "esclusivo") + ", attivo=" + ServizioOrologio.attivo(c)
                + ", ceduto=" + ServizioOrologio.ceduto(c) + ", pausa=" + (ServizioOrologio.pausa(c) > 0) + ", quadrante=" + ServizioOrologio.aspetto(c)
                + ", ritmo=" + Ritmo.NOMI[Consumo.ritmo(c)]);
        riga(b, "Batteria orologio", (Consumo.carica(c) < 0 ? "ignota" : Consumo.carica(c) + "%") + ", consumo " + Consumo.testo(c)
                + ", invii oggi " + Consumo.invii(c) + ", ieri " + Consumo.inviiIeri(c));
        riga(b, "Galleria", (Galleria.quante(c) == 0 ? "ignota" : Galleria.quante(c) + " foto") + ", pulizia=" + Galleria.pulisci(c) + ", modo=" + Galleria.modo(c));
        Dati.Altro x = a.istantanea(adesso).altro;
        riga(b, "Altri dati", "target=" + (Double.isNaN(x.target) ? "assente" : x.targetA > adesso ? "temporaneo" : "del profilo") + ", basale="
                + (Double.isNaN(x.basale) ? "assente" : x.percento >= 0 ? "temporanea" : "del profilo") + ", passi=" + (x.passi >= 0) + ", carboidrati=" + (x.carboidrati.length > 0));
        riga(b, "Dati AAPS", "glicemia e IOB " + fa(a.ricevutoStato, adesso) + ", boli " + fa(a.ricevutoBoli, adesso));
        riga(b, "Ultimo invio al polso", fa(s.getLong("inviata", 0), adesso));
        riga(b, "Stato", ServizioOrologio.stato);
        riga(b, "Problema", ServizioOrologio.problema);
        for (ApplicationExitInfo x : c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 4))
            riga(b, "Processo chiuso", fa(x.getTimestamp(), adesso) + ", motivo " + x.getReason() + " " + x.getDescription());

        b.append("\n--- APP ---\n").append(coda(testo(file(c)), RIGHE_APP));
        b.append("\n--- OROLOGIO ---\n").append(coda(condensa(testo(new File(c.getFilesDir(), "diagnostics/connection.log"))), RIGHE_OROLOGIO));
        return b.toString();
    }

    /** Dal diario tecnico toglie le parti ripetitive e le etichette in cinese della libreria. */
    static String condensa(String s) {
        StringBuilder b = new StringBuilder();
        for (String r : s.split("\n")) {
            if (r.contains("INIT_SKIPPED") || r.contains("DEVICE_STATS") || r.contains("ISO_REPLY_SHAPE")
                    || r.contains("INIT_REPLY") || r.contains("INIT_AUX") || r.contains("DEVICE_INFO") || r.contains("DEVICE_MODEL")) continue;
            r = r.replaceAll("TRAFFIC_AGGREGATE .*?count=(\\d+).*?tx28_06_total_bytes=(\\d+).*", "FILE pezzi=$1 byte=$2")
                    .replaceAll(" (source=connect_api|expected_epoch_required=false|diagnostic_profile=\\S+|envelope_checked=\\S+"
                            + "|dispatch=unhandled|rebind_attempt=0|sdp_uuid=\\S+|reference=\\S+|encrypted=true)", "")
                    .replaceAll("[\\u3000-\\u303f\\u4e00-\\u9fff\\uff00-\\uffef]+", "");
            b.append(r).append('\n');
        }
        return b.toString();
    }

    private static String coda(String s, int righe) {
        String[] r = s.split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, r.length - righe); i < r.length; i++) b.append(r[i]).append('\n');
        return b.toString();
    }

    private static void riga(StringBuilder b, String nome, String valore) {
        if (valore != null && !valore.isEmpty()) b.append(nome).append(": ").append(valore).append('\n');
    }

    private static String fa(long t, long adesso) {
        return t == 0 ? "mai" : (adesso - t) / 1000 < 120 ? (adesso - t) / 1000 + " s fa" : (adesso - t) / 60_000 + " min fa";
    }

    private static boolean permesso(Context c, String p) {
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private static String versione(Context c, String pacchetto) {
        try {
            return c.getPackageManager().getPackageInfo(pacchetto, 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "non trovata";
        }
    }

    private static String testo(File f) {
        try {
            return f.exists() ? new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            return "illeggibile: " + e;
        }
    }

    private static File file(Context c) {
        return new File(c.getFilesDir(), "registro.txt");
    }
}
