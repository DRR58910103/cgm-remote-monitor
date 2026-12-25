package it.quadrante.ponte;

import android.content.Context;
import android.content.Intent;

final class ApriAaps {

    private static final String[] PACCHETTI = {"info.nightscout.androidaps", "info.nightscout.aapsclient"};

    private ApriAaps() { }

    /** Intent per aprire AAPS, null se non è installato. */
    static Intent avvio(Context c) {
        for (String p : PACCHETTI) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return null;
    }
}
