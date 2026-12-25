package it.quadrante.orologio;

import android.app.Notification;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Mentre l'orologio è collegato a questa app, gli passa le notifiche del telefono al posto di Huawei Health.
 * Attivo solo se l'utente concede l'accesso alle notifiche. Nulla viene salvato o registrato.
 */
public final class InoltroNotifiche extends NotificationListenerService {

    private String ultima = "";
    static volatile boolean collegato;

    /** Alcuni telefoni non riagganciano il servizio dopo aver chiuso l'app: lo si chiede. */
    static void assicura(Context c) {
        if (concesso(c) && !collegato) requestRebind(new android.content.ComponentName(c, InoltroNotifiche.class));
    }

    @Override
    public void onListenerConnected() {
        collegato = true;
        android.util.Log.i("PonteQuadrante", "Inoltro notifiche pronto");
    }

    @Override
    public void onListenerDisconnected() {
        collegato = false;
    }

    public static boolean concesso(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(c.getPackageName() + "/");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        String p = n.getPackageName();
        Notification v = n.getNotification();
        if (!ServizioOrologio.esclusivo(this) || !n.isClearable() || p.equals(getPackageName())
                || (v.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Ranking r = new Ranking();
        // Le notifiche silenziose sul telefono restano silenziose anche al polso.
        if (getCurrentRanking().getRanking(n.getKey(), r) && r.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT) return;
        String titolo = testo(v, Notification.EXTRA_TITLE), corpo = testo(v, Notification.EXTRA_BIG_TEXT);
        if (corpo.isEmpty()) corpo = testo(v, Notification.EXTRA_TEXT);
        String chiave = p + "|" + titolo + "|" + corpo;
        if (titolo.isEmpty() && corpo.isEmpty() || chiave.equals(ultima)) return;
        ultima = chiave;
        String app = p;
        try {
            app = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            // Resta il nome del pacchetto.
        }
        ServizioOrologio.notifica(this, titolo.isEmpty() ? app : titolo, app, corpo, p);
    }

    private static String testo(Notification n, String campo) {
        CharSequence s = n.extras.getCharSequence(campo);
        return s == null ? "" : s.toString().trim();
    }
}
