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
        long ora = System.currentTimeMillis(), eta = getIntent().getIntExtra("eta", 1) * 1000L, tacca = ora - ora % 300_000L;
        StringBuilder t = new StringBuilder("[");
        for (int i = 1; i <= 30; i++) {
            if (i > 1) t.append(',');
            boolean smb = i != 12;
            t.append("{\"eventType\":\"x\",\"insulin\":").append(smb ? 0.05 * (i % 7 + 1) : 4.5).append(",\"date\":")
                    .append(tacca - i * 300_000L).append(",\"type\":\"").append(smb ? "SMB" : "NORMAL")
                    .append("\",\"isValid\":true,\"isSMB\":").append(smb).append('}');
        }
        t.append(",{\"eventType\":\"Meal Bolus\",\"carbs\":45,\"isValid\":true,\"date\":").append(tacca - 60 * 60_000L).append('}');
        t.append(",{\"eventType\":\"Temporary Target\",\"duration\":90,\"durationInMilliseconds\":5400000,\"isValid\":true,\"timestamp\":")
                .append(ora - ora % 3_600_000L - 600_000L).append(",\"targetBottom\":140,\"targetTop\":140,\"units\":\"mg/dl\"}");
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
        s.putDouble("baseBasal", .85);
        s.putDouble("tempBasalAbsolute", 1.02);
        s.putLong("tempBasalStart", ora - 60_000L);
        s.putLong("tempBasalDurationInMinutes", 30);
        // Come RT di AAPS 4: una previsione ogni 5 minuti dal calcolo del loop.
        s.putLong("suggestedTimeStamp", ora);
        s.putString("suggested", "{\"bg\":" + bg + ",\"targetBG\":140,\"predBGs\":{\"IOB\":[" + bg + "," + (bg + 3) + "," + (bg + 6) + "," + (bg + 8) + ","
                + (bg + 9) + "," + (bg + 9) + "],\"ZT\":[" + bg + ",90,80,70,60,50]}}");
        manda(new Intent("info.nightscout.androidaps.status").putExtras(s));
        // Storia delle ultime tre ore: attraversa entrambe le soglie.
        StringBuilder g = new StringBuilder("[");
        for (int i = 36; i >= 1 + eta / 300_000L; i--)
            g.append("{\"mills\":").append(tacca - i * 300_000L).append(",\"mgdl\":").append(Math.round(110 + 55 * Math.sin(i / 5.0)))
                    .append(",\"isValid\":true,\"direction\":\"Flat\"}").append(i > 1 + eta / 300_000L ? "," : "]");
        manda(new Intent("info.nightscout.client.NEW_SGV").putExtra("sgvs", g.toString()));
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
