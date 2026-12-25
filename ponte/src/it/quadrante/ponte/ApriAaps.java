package it.quadrante.ponte;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;

/**
 * Porta AAPS in primo piano quando si tocca un pulsante sull'orologio. AAPS non permette ad altre app
 * di aprire direttamente il Calcolatore o i target temporanei: la notifica ricorda quale voce toccare.
 */
final class ApriAaps {

    private static final String CANALE = "richieste";
    private static final int ID = 2;
    private static final String[] PACCHETTI = {"info.nightscout.androidaps", "info.nightscout.aapsclient"};

    private ApriAaps() { }

    static void creaCanale(NotificationManager nm) {
        nm.createNotificationChannel(new NotificationChannel(CANALE, "Pulsanti dell'orologio",
                NotificationManager.IMPORTANCE_HIGH));
    }

    static Intent avvio(Context c) {
        for (String p : PACCHETTI) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return null;
    }

    /** Restituisce il messaggio da mostrare sull'orologio. */
    static String apri(Context c, boolean calcolatore) {
        Intent i = avvio(c);
        if (i == null) return "AAPS non trovato sul telefono";
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        NotificationManager nm = c.getSystemService(NotificationManager.class);
        creaCanale(nm);
        nm.notify(ID, new Notification.Builder(c, CANALE)
                .setSmallIcon(android.R.drawable.ic_menu_edit)
                .setContentTitle(calcolatore ? "Apri il Calcolatore" : "Imposta il target temporaneo")
                .setContentText(calcolatore ? "In AAPS tocca Calcolatore" : "In AAPS tocca il target e scegli Attività")
                .setContentIntent(PendingIntent.getActivity(c, calcolatore ? 1 : 2, i, PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .setTimeoutAfter(5 * 60_000L)
                .build());
        if (!Settings.canDrawOverlays(c)) return "Tocca la notifica sul telefono";
        try {
            c.startActivity(i);
            return "AAPS aperto sul telefono";
        } catch (RuntimeException e) {
            Log.w(Deposito.TAG, "Apertura diretta non riuscita", e);
            return "Tocca la notifica sul telefono";
        }
    }
}
