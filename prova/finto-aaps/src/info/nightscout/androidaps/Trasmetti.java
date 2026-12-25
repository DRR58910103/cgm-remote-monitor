package info.nightscout.androidaps;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.util.Log;

/** Riproduce TizenPlugin.sendBroadcast e XdripPlugin.broadcast di AAPS 4.0.1. */
public final class Trasmetti extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int bg = getIntent().getIntExtra("bg", 118);
        long ora = System.currentTimeMillis(), eta = getIntent().getIntExtra("eta", 1) * 1000L;
        StringBuilder t = new StringBuilder("[");
        for (int i = 1; i <= 30; i++) {
            if (i > 1) t.append(',');
            boolean smb = i != 12;
            t.append("{\"eventType\":\"x\",\"insulin\":").append(smb ? 0.05 * (i % 7 + 1) : 4.5).append(",\"date\":")
                    .append(ora - i * 300_000L).append(",\"type\":\"").append(smb ? "SMB" : "NORMAL")
                    .append("\",\"isValid\":true,\"isSMB\":").append(smb).append('}');
        }
        manda(new Intent("info.nightscout.client.NEW_FOOD").putExtra("treatments", t.append(']').toString()));
        Bundle s = new Bundle();
        s.putDouble("glucoseMgdl", bg);
        s.putLong("glucoseTimeStamp", ora - eta);
        s.putString("units", "mg/dl");
        s.putString("slopeArrow", bg < 72 ? "SingleDown" : "FortyFiveUp");
        s.putDouble("deltaMgdl", bg < 72 ? -7 : 4);
        s.putDouble("low", 72);
        s.putDouble("high", 180);
        s.putDouble("iob", 1.85);
        manda(new Intent("info.nightscout.androidaps.status").putExtras(s));
        finish();
    }

    private void manda(Intent i) {
        i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        for (ResolveInfo r : getPackageManager().queryBroadcastReceivers(i, 0)) {
            i.setPackage(r.activityInfo.packageName);
            sendBroadcast(i);
            Log.i("FintoAaps", i.getAction() + " -> " + r.activityInfo.packageName);
        }
    }
}
