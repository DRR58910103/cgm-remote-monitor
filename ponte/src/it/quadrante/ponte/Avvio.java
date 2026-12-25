package it.quadrante.ponte;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Avvio extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Ponte.avvia(c);
    }
}
