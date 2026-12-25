package info.nightscout.androidaps;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Bundle;

/** Pubblica una notifica qualunque, come farebbe un'app di messaggi. */
public final class Avvisa extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("chat", "Chat", NotificationManager.IMPORTANCE_HIGH));
        nm.notify(7, new Notification.Builder(this, "chat").setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("Anna").setContentText("Ci vediamo alle 8, porto il dolce è").build());
        finish();
    }
}
