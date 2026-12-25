package it.quadrante.ponte;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import org.json.JSONException;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Dati;
import it.quadrante.orologio.Diario;
import it.quadrante.orologio.ServizioOrologio;

/** Riceve i dati che AAPS trasmette alle altre app dello stesso telefono. */
public final class RicevitoreAaps extends BroadcastReceiver {

    private static long ultima;

    /** Se manca o è illeggibile il quadrante resta senza previsione, il resto vale lo stesso. */
    private static void prevedi(Archivio a, Bundle b, long adesso) {
        try {
            a.previsione(b.getString("suggested"), b.getLong("suggestedTimeStamp", 0), adesso);
        } catch (JSONException e) {
            Log.w(Deposito.TAG, "Previsione di AAPS non leggibile", e);
        }
    }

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
                    if (b.getString("suggested") != null) prevedi(a, b, adesso);
                    a.basale(b.getDouble("baseBasal", Double.NaN), b.getDouble("tempBasalAbsolute", Double.NaN), b.getInt("tempBasalPercent", -1),
                            b.getLong("tempBasalStart", 0), b.getLong("tempBasalDurationInMinutes", 0), adesso);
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
            Dati d = a.istantanea(adesso);
            Notifiche.valuta(c, d);
            Agenda.scrivi(c, d);
            // AAPS ripete lo stesso stato più volte: l'orologio va svegliato solo per una lettura nuova.
            if (d.bgTempo == ultima && !ServizioOrologio.esclusivo(c)) return;
            if (d.bgTempo != ultima) Diario.scrivi(c, "Nuova lettura da AAPS, previsione " + (d.previste.length > 0 ? "presente" : "assente"));
            ultima = d.bgTempo;
            ServizioOrologio.dato(c);
        } catch (JSONException e) {
            Log.w(Deposito.TAG, "Messaggio di AAPS non leggibile", e);
            Diario.scrivi(c, "Messaggio di AAPS non leggibile: " + i.getAction() + " " + e.getClass().getSimpleName());
        }
    }
}
