package it.quadrante.orologio;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;

/**
 * Si accorge quando l'utente apre Huawei Health, così l'orologio le viene ceduto senza toccare nulla.
 * Guarda solo quell'app, solo a schermo acceso, e solo se è stato concesso l'accesso ai dati di utilizzo.
 */
final class Guardia {

    static final String HEALTH = "com.huawei.health";
    private static final long PASSO = 2_000;

    private final Context c;
    private final Runnable aperta;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable giro = this::giro;
    private final BroadcastReceiver schermo = new BroadcastReceiver() {
        @Override
        public void onReceive(Context x, Intent i) {
            h.removeCallbacks(giro);
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) h.post(giro);
            else davanti = false;
        }
    };
    private long visto = System.currentTimeMillis();
    /** Vero mentre Huawei Health è l'app sullo schermo. */
    volatile boolean davanti;

    Guardia(Context c, Runnable aperta) {
        this.c = c;
        this.aperta = aperta;
    }

    static boolean concessa(Context c) {
        return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    void avvia() {
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        c.registerReceiver(schermo, f);
        if (c.getSystemService(PowerManager.class).isInteractive()) h.post(giro);
    }

    void ferma() {
        h.removeCallbacks(giro);
        c.unregisterReceiver(schermo);
    }

    private void giro() {
        h.postDelayed(giro, PASSO);
        if (!concessa(c)) return;
        long adesso = System.currentTimeMillis();
        // Un secondo di sovrapposizione: il sistema registra gli eventi con un po' di ritardo.
        UsageEvents e = c.getSystemService(UsageStatsManager.class).queryEvents(visto - 1_000, adesso);
        visto = adesso;
        if (e == null) return;
        boolean prima = davanti;
        UsageEvents.Event v = new UsageEvents.Event();
        while (e.getNextEvent(v))
            if (v.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) davanti = HEALTH.equals(v.getPackageName());
        if (davanti && !prima) aperta.run();
    }
}
