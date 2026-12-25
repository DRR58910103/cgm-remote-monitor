package it.quadrante.comune;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Raccoglie i messaggi locali di AAPS e ne ricava le istantanee per il quadrante.
 *
 * Due sorgenti, entrambe interne al telefono:
 *  - modulo "Samsung Tizen" di AAPS: glicemia, freccia, delta, IOB totale, soglie, previsione del loop;
 *  - modulo "xDrip+" di AAPS: elenco dei boli con l'indicazione SMB, più la glicemia grezza.
 */
public final class Archivio {

    public static final long MINUTO = 60_000L;
    /** Storia conservata: copre la finestra più ampia del grafico (6 ore) con un margine. */
    static final long STORIA = 7 * 60 * MINUTO;
    /** Un dato datato più avanti di così ha l'orologio sbagliato e resterebbe "ultimo" per sempre. */
    static final long FUTURO_AMMESSO = 2 * MINUTO;
    static final double MGDL_PER_MMOL = 18.0182;

    private double bg = Double.NaN;
    private long bgTempo;
    private boolean bgDaStato;
    private double delta = Double.NaN;
    private String freccia = "NONE";
    private double bassa = Double.NaN;
    private double alta = Double.NaN;
    private boolean mmol;

    private final TreeMap<Long, Double> letture = new TreeMap<>();
    private final TreeMap<Long, Double> iob = new TreeMap<>();
    private final TreeMap<Long, Dati.Bolo> boli = new TreeMap<>();
    private Dati.Punto[] previste = new Dati.Punto[0];

    /** Ultima ricezione dei due moduli, per la diagnostica. 0 = mai. */
    public long ricevutoStato;
    public long ricevutoBoli;

    /** Messaggio del modulo "Samsung Tizen". I valori assenti vanno passati come NaN / null / 0. */
    public synchronized void stato(double mgdl, long tempo, String nuovaFreccia, double nuovoDelta,
                                   String unita, double sogliaBassa, double sogliaAlta,
                                   double iobTotale, long adesso) {
        ricevutoStato = adesso;
        if (unita != null) mmol = unita.startsWith("mmol");
        if (sogliaBassa > 0) bassa = inMgdl(sogliaBassa);
        if (sogliaAlta > 0) alta = inMgdl(sogliaAlta);
        // A parità di lettura vince questo modulo: porta il valore che AAPS mostra e usa.
        if (plausibile(mgdl, tempo, adesso) && tempo >= bgTempo) {
            bg = mgdl;
            bgTempo = tempo;
            bgDaStato = true;
            delta = nuovoDelta;
            freccia = nuovaFreccia == null ? "NONE" : nuovaFreccia;
            letture.put(tempo, mgdl);
        }
        if (!Double.isNaN(iobTotale) && !Double.isInfinite(iobTotale)) {
            // Un punto ogni 5 minuti: AAPS ripete lo stato più volte per ogni lettura.
            long inizio = adesso - Math.floorMod(adesso, 5 * MINUTO);
            iob.subMap(inizio, true, inizio + 5 * MINUTO, false).clear();
            iob.put(adesso, iobTotale);
        }
        pulisci(adesso);
    }

    /**
     * Previsione del loop di AAPS (extra "suggested"): AAPS calcola più curve, una ogni 5 minuti dal calcolo.
     * Con carboidrati attivi vale quella che li considera, poi quella dei pasti non annunciati, poi quella della sola insulina.
     */
    public synchronized void previsione(String json, long calcolata, long adesso) throws JSONException {
        if (calcolata <= 0 || calcolata > adesso + FUTURO_AMMESSO) return;
        JSONObject curve = new JSONObject(json).optJSONObject("predBGs");
        JSONArray a = null;
        for (String nome : new String[]{"COB", "UAM", "IOB"})
            if (a == null && curve != null) a = curve.optJSONArray(nome);
        int n = a == null ? 0 : Math.min(a.length(), 13); // un'ora basta
        previste = new Dati.Punto[n];
        for (int i = 0; i < n; i++) previste[i] = new Dati.Punto(calcolata + i * 5 * MINUTO, a.getDouble(i));
    }

    /** Messaggio NEW_SGV del modulo "xDrip+": serve se il modulo Tizen è in ritardo o spento. */
    public synchronized void glicemie(String json, long adesso) throws JSONException {
        JSONArray a = new JSONArray(json);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            long t = o.optLong("mills", 0);
            double v = o.optDouble("mgdl", Double.NaN);
            if (!o.optBoolean("isValid", true) || !plausibile(v, t, adesso)) continue;
            if (!letture.containsKey(t)) letture.put(t, v);
            if (t > bgTempo || (t == bgTempo && !bgDaStato)) {
                bg = v;
                bgTempo = t;
                bgDaStato = false;
                freccia = o.optString("direction", "NONE");
                delta = Double.NaN;
            }
        }
        if (!bgDaStato) delta = calcolaDelta();
        pulisci(adesso);
    }

    /** Elenco "treatments" del modulo "xDrip+". Contiene anche carboidrati e altro, che ignoriamo. */
    public synchronized void trattamenti(String json, long adesso) throws JSONException {
        JSONArray a = new JSONArray(json);
        ricevutoBoli = adesso;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (!o.has("insulin") || !o.has("isSMB")) continue;
            long t = o.optLong("date", 0);
            double u = o.optDouble("insulin", Double.NaN);
            boolean valido = o.optBoolean("isValid", true) && !"PRIMING".equals(o.optString("type"));
            if (t <= 0 || t > adesso + FUTURO_AMMESSO) continue;
            if (valido && u > 0) boli.put(t, new Dati.Bolo(t, u, o.optBoolean("isSMB")));
            else boli.remove(t); // bolo annullato o corretto in AAPS
        }
        pulisci(adesso);
    }

    public synchronized Dati istantanea(long adesso) {
        pulisci(adesso);
        List<Dati.Punto> p = new ArrayList<>();
        for (Map.Entry<Long, Double> e : iob.entrySet()) p.add(new Dati.Punto(e.getKey(), e.getValue()));
        List<Dati.Punto> g = new ArrayList<>();
        // Dalla più recente: sensori da una lettura al minuto e doppioni ravvicinati renderebbero la linea seghettata.
        for (Map.Entry<Long, Double> e : letture.descendingMap().entrySet())
            if (g.isEmpty() || g.get(0).t - e.getKey() >= 5 * MINUTO / 2) g.add(0, new Dati.Punto(e.getKey(), e.getValue()));
        // Una previsione di un ciclo precedente non descrive più la lettura che si sta mostrando.
        boolean attuale = previste.length > 0 && previste[0].t >= bgTempo - 6 * MINUTO && previste[0].t <= bgTempo + 10 * MINUTO;
        return new Dati(adesso, bg, bgTempo, delta, freccia, bassa, alta, mmol,
                p.toArray(new Dati.Punto[0]), boli.values().toArray(new Dati.Bolo[0]),
                g.toArray(new Dati.Punto[0]), attuale ? previste : new Dati.Punto[0]);
    }

    public synchronized String salva(long adesso) {
        try {
            JSONArray l = new JSONArray();
            for (Map.Entry<Long, Double> e : letture.entrySet())
                l.put(new JSONArray().put(e.getKey()).put(e.getValue()));
            JSONArray v = new JSONArray();
            for (Dati.Punto q : previste) v.put(new JSONArray().put(q.t).put(q.u));
            return new JSONObject()
                    .put("dati", new JSONObject(istantanea(adesso).inJson()))
                    .put("letture", l)
                    .put("previste", v)
                    .put("bgDaStato", bgDaStato)
                    .put("ricevutoStato", ricevutoStato)
                    .put("ricevutoBoli", ricevutoBoli)
                    .toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void ripristina(String json, long adesso) throws JSONException {
        JSONObject o = new JSONObject(json);
        Dati d = Dati.daJson(o.getJSONObject("dati").toString());
        bg = d.bg;
        bgTempo = d.bgTempo;
        bgDaStato = o.getBoolean("bgDaStato");
        delta = d.delta;
        freccia = d.freccia;
        bassa = d.bassa;
        alta = d.alta;
        mmol = d.mmol;
        ricevutoStato = o.getLong("ricevutoStato");
        ricevutoBoli = o.getLong("ricevutoBoli");
        letture.clear();
        iob.clear();
        boli.clear();
        JSONArray l = o.getJSONArray("letture");
        for (int i = 0; i < l.length(); i++)
            letture.put(l.getJSONArray(i).getLong(0), l.getJSONArray(i).getDouble(1));
        JSONArray v = o.optJSONArray("previste"); // assente negli archivi della versione 7
        previste = new Dati.Punto[v == null ? 0 : v.length()];
        for (int i = 0; i < previste.length; i++)
            previste[i] = new Dati.Punto(v.getJSONArray(i).getLong(0), v.getJSONArray(i).getDouble(1));
        for (Dati.Punto p : d.iob) iob.put(p.t, p.u);
        for (Dati.Bolo b : d.boli) boli.put(b.t, b);
        pulisci(adesso);
    }

    /** Differenza con la lettura di circa 5 minuti prima, riportata a 5 minuti esatti. */
    private double calcolaDelta() {
        Map.Entry<Long, Double> migliore = null;
        for (Map.Entry<Long, Double> e
                : letture.subMap(bgTempo - 8 * MINUTO, true, bgTempo - 3 * MINUTO, true).entrySet()) {
            if (migliore == null || Math.abs(bgTempo - e.getKey() - 5 * MINUTO)
                    < Math.abs(bgTempo - migliore.getKey() - 5 * MINUTO)) migliore = e;
        }
        if (migliore == null) return Double.NaN;
        return (bg - migliore.getValue()) * 5 * MINUTO / (bgTempo - migliore.getKey());
    }

    private static boolean plausibile(double mgdl, long tempo, long adesso) {
        return mgdl >= 20 && mgdl <= 600 && tempo > 0 && tempo <= adesso + FUTURO_AMMESSO;
    }

    /** AAPS invia le soglie nell'unità scelta dall'utente. */
    private static double inMgdl(double v) {
        return v < 36 ? v * MGDL_PER_MMOL : v;
    }

    private void pulisci(long adesso) {
        letture.headMap(adesso - STORIA).clear();
        iob.headMap(adesso - STORIA).clear();
        boli.headMap(adesso - STORIA).clear();
        // Se l'orologio del telefono è stato spostato indietro restano punti nel futuro.
        iob.tailMap(adesso + FUTURO_AMMESSO, false).clear();
    }
}
