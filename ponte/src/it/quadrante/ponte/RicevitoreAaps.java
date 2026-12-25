package it.quadrante.ponte;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import org.json.JSONException;

import it.quadrante.comune.Archivio;
import it.quadrante.orologio.Diario;
import it.quadrante.orologio.ServizioOrologio;

/** Riceve i dati che AAPS trasmette alle altre app dello stesso telefono. */
public final class RicevitoreAaps extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        Bundle b = i.getExtras();
        if (i.getAction() == null || b == null) return;
        Archivio a = Deposito.apri(c);
        long adesso = System.currentTimeMillis();
        try {
            switch (i.getAction()) {
                case "info.nightscout.androidaps.status":
                    a.stato(b.getDouble("glucoseMgdl", Double.NaN), b.getLong("glucoseTimeStamp", 0),
                            b.getString("slopeArrow"), b.getDouble("deltaMgdl", Double.NaN),
                            b.getString("units"), b.getDouble("low", Double.NaN), b.getDouble("high", Double.NaN),
                            b.getDouble("iob", Double.NaN), adesso);
                    break;
                case "info.nightscout.client.NEW_SGV":
                    if (b.getString("sgvs") != null) a.glicemie(b.getString("sgvs"), adesso);
                    break;
                default:
                    // AAPS spedisce i boli con l'azione NEW_FOOD, nell'extra "treatments".
                    if (b.getString("treatments") != null) a.trattamenti(b.getString("treatments"), adesso);
                    break;
            }
            Deposito.salva(c);
            Diario.scrivi(c, "Dati da AAPS: " + i.getAction().substring(i.getAction().lastIndexOf('.') + 1));
            Notifiche.valuta(c, a.istantanea(adesso));
            ServizioOrologio.dato(c);
            Agenda.scrivi(c, a.istantanea(adesso));
        } catch (JSONException e) {
            Log.w(Deposito.TAG, "Messaggio di AAPS non leggibile", e);
            Diario.scrivi(c, "Messaggio di AAPS non leggibile: " + i.getAction() + " " + e.getClass().getSimpleName());
        }
    }
}
