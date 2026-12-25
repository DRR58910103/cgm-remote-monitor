package it.quadrante.comune;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Istantanea immutabile di ciò che il quadrante deve mostrare. */
public final class Dati {

    public static final class Punto {
        public final long t;
        public final double u;

        public Punto(long t, double u) {
            this.t = t;
            this.u = u;
        }
    }

    public static final class Bolo {
        public final long t;
        public final double u;
        public final boolean smb;

        public Bolo(long t, double u, boolean smb) {
            this.t = t;
            this.u = u;
            this.smb = smb;
        }
    }

    private static final int VERSIONE = 1;

    /** Ora del telefono quando l'istantanea è stata creata. */
    public final long adesso;
    /** Glicemia in mg/dL (NaN se assente) e ora della lettura. */
    public final double bg;
    public final long bgTempo;
    /** Variazione su 5 minuti in mg/dL (NaN se assente). */
    public final double delta;
    /** Nome della freccia usato da AAPS: Flat, SingleUp, FortyFiveDown… */
    public final String freccia;
    /** Soglie impostate in AAPS, in mg/dL (NaN se assenti). */
    public final double bassa;
    public final double alta;
    public final boolean mmol;
    public final Punto[] iob;
    public final Bolo[] boli;

    public Dati(long adesso, double bg, long bgTempo, double delta, String freccia,
                double bassa, double alta, boolean mmol, Punto[] iob, Bolo[] boli) {
        this.adesso = adesso;
        this.bg = bg;
        this.bgTempo = bgTempo;
        this.delta = delta;
        this.freccia = freccia == null ? "NONE" : freccia;
        this.bassa = bassa;
        this.alta = alta;
        this.mmol = mmol;
        this.iob = iob;
        this.boli = boli;
    }

    public static Dati vuoti(long adesso) {
        return new Dati(adesso, Double.NaN, 0, Double.NaN, "NONE", Double.NaN, Double.NaN,
                false, new Punto[0], new Bolo[0]);
    }

    public String inJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", VERSIONE);
            o.put("adesso", adesso);
            metti(o, "bg", bg);
            o.put("t", bgTempo);
            metti(o, "delta", delta);
            o.put("freccia", freccia);
            metti(o, "bassa", bassa);
            metti(o, "alta", alta);
            o.put("mmol", mmol);
            JSONArray ai = new JSONArray();
            for (Punto p : iob) ai.put(new JSONArray().put(p.t).put(p.u));
            o.put("iob", ai);
            JSONArray ab = new JSONArray();
            for (Bolo b : boli) ab.put(new JSONArray().put(b.t).put(b.u).put(b.smb));
            o.put("boli", ab);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Dati daJson(String testo) throws JSONException {
        JSONObject o = new JSONObject(testo);
        if (o.getInt("v") != VERSIONE) throw new JSONException("Versioni diverse: aggiorna entrambe le app");
        JSONArray ai = o.getJSONArray("iob");
        Punto[] iob = new Punto[ai.length()];
        for (int i = 0; i < iob.length; i++) {
            JSONArray p = ai.getJSONArray(i);
            iob[i] = new Punto(p.getLong(0), p.getDouble(1));
        }
        JSONArray ab = o.getJSONArray("boli");
        Bolo[] boli = new Bolo[ab.length()];
        for (int i = 0; i < boli.length; i++) {
            JSONArray b = ab.getJSONArray(i);
            boli[i] = new Bolo(b.getLong(0), b.getDouble(1), b.getBoolean(2));
        }
        return new Dati(o.getLong("adesso"), o.optDouble("bg", Double.NaN), o.getLong("t"),
                o.optDouble("delta", Double.NaN), o.optString("freccia", "NONE"),
                o.optDouble("bassa", Double.NaN), o.optDouble("alta", Double.NaN),
                o.getBoolean("mmol"), iob, boli);
    }

    private static void metti(JSONObject o, String chiave, double valore) throws JSONException {
        if (!Double.isNaN(valore)) o.put(chiave, valore);
    }
}
