package info.nightscout.androidaps;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

public final class FintoHuaweiHealth extends NotificationListenerService {
    @Override
    public void onNotificationPosted(StatusBarNotification n) {
        if (!n.getPackageName().equals("it.quadrante.ponte")) return;
        Notification x = n.getNotification();
        // Le app di inoltro scartano di solito le notifiche fisse e i riepiloghi di gruppo.
        boolean fissa = (x.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_LOCAL_ONLY)) != 0;
        Log.i("FintoHealth", (fissa ? "SCARTATA " : "AL POLSO ") + x.extras.getCharSequence("android.title")
                + " | " + x.extras.getCharSequence("android.text"));
    }
}
