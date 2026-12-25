package it.quadrante.comune;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Raccoglie i messaggi locali di AAPS e ne ricava le istantanee per il quadrante.
 *
 * Due sorgenti, entrambe interne al telefono:
 *  - modulo "Samsung Tizen" di AAPS: glicemia, freccia, delta, IOB totale, soglie, basale, previsione e target del loop;
 *  - modulo "xDrip+" di AAPS: boli con l'indicazione SMB, carboidrati, target temporanei, più la glicemia grezza.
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

    private final TreeMap<Long, Double> carboidrati = new TreeMap<>();
    /** Target del loop, valido finché il calcolo è recente. */
    private double targetLoop = Double.NaN;
    private long targetLoopOra;
    /** Ultimo target temporaneo impostato in AAPS. */
    private double temporaneo = Double.NaN;
    private long temporaneoDa, temporaneoA;
    /** Basale del profilo e temporanea in U/h; di quella temporanea AAPS può dare solo la percentuale. */
    private double basaleProfilo = Double.NaN, basaleTemporanea = Double.NaN;
    private long basaleOra, basaleFine;
    private int passi = -1;
    private long passiOra;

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
     * Basale dal modulo "Samsung Tizen".
     *
     * @param assoluta basale temporanea in U/h, NaN se AAPS la dà in percentuale
     * @param percento basale temporanea in percentuale del profilo, -1 se assente
     * @param inizio   della temporanea, 0 se non ce n'è una
     */
    public synchronized void basale(double profilo, double assoluta, int percento, long inizio, long minuti, long adesso) {
        if (Double.isNaN(profilo) || profilo < 0) return;
        basaleProfilo = profilo;
        basaleOra = adesso;
        basaleTemporanea = !Double.isNaN(assoluta) ? assoluta : percento >= 0 ? profilo * percento / 100 : Double.NaN;
        basaleFine = Double.isNaN(basaleTemporanea) ? 0 : inizio + minuti * MINUTO;
    }

    /** Passi di oggi letti dall'orologio. */
    public synchronized void passi(int quanti, long adesso) {
        passi = quanti;
        passiOra = adesso;
    }

    /**
     * Previsione del loop di AAPS (extra "suggested"): AAPS calcola più curve, una ogni 5 minuti dal calcolo.
     * Con carboidrati attivi vale quella che li considera, poi quella dei pasti non annunciati, poi quella della sola insulina.
     */
    public synchronized void previsione(String json, long calcolata, long adesso) throws JSONException {
        if (calcolata <= 0 || calcolata > adesso + FUTURO_AMMESSO) return;
        JSONObject o = new JSONObject(json), curve = o.optJSONObject("predBGs");
        double t = o.optDouble("targetBG", Double.NaN);
        if (t >= 60 && t <= 250) {
            targetLoop = t;
            targetLoopOra = calcolata;
        }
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

    /** Elenco "treatments" del modulo "xDrip+": boli, carboidrati e target temporanei; il resto si ignora. */
    public synchronized void trattamenti(String json, long adesso) throws JSONException {
        JSONArray a = new JSONArray(json);
        ricevutoBoli = adesso;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if ("Temporary Target".equals(o.optString("eventType"))) {
                target(o, adesso);
                continue;
            }
            if (o.has("carbs")) {
                long t = o.optLong("date", 0);
                double g = o.optDouble("carbs", 0);
                if (t <= 0 || t > adesso + FUTURO_AMMESSO) continue;
                if (o.optBoolean("isValid", true) && g > 0) carboidrati.put(t, g);
                else carboidrati.remove(t);
                continue;
            }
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

    /** Un target annullato prima della fine torna con la durata accorciata, o non valido. */
    private void target(JSONObject o, long adesso) {
        long da = o.optLong("timestamp", 0), durata = o.optLong("durationInMilliseconds", 0);
        if (da <= 0 || da > adesso + FUTURO_AMMESSO || da < temporaneoDa) return;
        double basso = o.optDouble("targetBottom", Double.NaN), alto = o.optDouble("targetTop", Double.NaN);
        boolean vale = o.optBoolean("isValid", true) && durata > 0 && !Double.isNaN(basso) && !Double.isNaN(alto);
        temporaneoDa = da;
        temporaneoA = vale ? da + durata : 0;
        temporaneo = vale ? inMgdl((basso + alto) / 2) : Double.NaN;
    }

    private Dati.Altro altro(long adesso) {
        Dati.Altro x = new Dati.Altro();
        // Se il loop, dopo l'inizio, calcola con un altro target, quello temporaneo non c'è più: vale il loop.
        boolean smentito = targetLoopOra > temporaneoDa + MINUTO && Math.abs(targetLoop - temporaneo) > 5;
        if (temporaneoA > adesso && !smentito) {
            x.target = temporaneo;
            x.targetDa = temporaneoDa;
            x.targetA = temporaneoA;
        } else if (adesso - targetLoopOra < 15 * MINUTO && (smentito || targetLoopOra > temporaneoA)) {
            // Il calcolo fatto durante un target temporaneo ormai finito porterebbe ancora quello.
            x.target = targetLoop;
        }
        if (adesso - basaleOra < 15 * MINUTO) {
            boolean temporanea = basaleFine > adesso;
            x.basale = temporanea ? basaleTemporanea : basaleProfilo;
            x.percento = temporanea && basaleProfilo > 0 ? (int) Math.round(100 * basaleTemporanea / basaleProfilo) : -1;
        }
        // I passi di ieri non sono quelli di oggi.
        if (passi >= 0 && giorno(passiOra) == giorno(adesso)) x.passi = passi;
        List<Dati.Punto> c = new ArrayList<>();
        for (Map.Entry<Long, Double> e : carboidrati.entrySet()) c.add(new Dati.Punto(e.getKey(), e.getValue()));
        x.carboidrati = c.toArray(new Dati.Punto[0]);
        return x;
    }

    private static long giorno(long t) {
        return Math.floorDiv(t + TimeZone.getDefault().getOffset(t), 24 * 60 * MINUTO);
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
        Dati d = new Dati(adesso, bg, bgTempo, delta, freccia, bassa, alta, mmol,
                p.toArray(new Dati.Punto[0]), boli.values().toArray(new Dati.Bolo[0]),
                g.toArray(new Dati.Punto[0]), attuale ? previste : new Dati.Punto[0]);
        d.altro = altro(adesso);
        return d;
    }

    public synchronized String salva(long adesso) {
        try {
            JSONArray l = new JSONArray();
            for (Map.Entry<Long, Double> e : letture.entrySet())
                l.put(new JSONArray().put(e.getKey()).put(e.getValue()));
            JSONArray v = new JSONArray();
            for (Dati.Punto q : previste) v.put(new JSONArray().put(q.t).put(q.u));
            JSONArray c = new JSONArray();
            for (Map.Entry<Long, Double> e : carboidrati.entrySet()) c.put(new JSONArray().put(e.getKey()).put(e.getValue()));
            // JSON non ammette NaN: i valori assenti diventano negativi.
            JSONArray x = new JSONArray().put(numero(targetLoop)).put(targetLoopOra).put(numero(temporaneo)).put(temporaneoDa).put(temporaneoA)
                    .put(numero(basaleProfilo)).put(numero(basaleTemporanea)).put(basaleOra).put(basaleFine).put(passi).put(passiOra);
            return new JSONObject()
                    .put("dati", new JSONObject(istantanea(adesso).inJson()))
                    .put("letture", l)
                    .put("previste", v)
                    .put("carboidrati", c)
                    .put("altro", x)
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
        carboidrati.clear();
        JSONArray c = o.optJSONArray("carboidrati"), x = o.optJSONArray("altro"); // assenti fino alla versione 8
        for (int i = 0; c != null && i < c.length(); i++) carboidrati.put(c.getJSONArray(i).getLong(0), c.getJSONArray(i).getDouble(1));
        if (x != null) {
            targetLoop = valore(x.getDouble(0));
            targetLoopOra = x.getLong(1);
            temporaneo = valore(x.getDouble(2));
            temporaneoDa = x.getLong(3);
            temporaneoA = x.getLong(4);
            basaleProfilo = valore(x.getDouble(5));
            basaleTemporanea = valore(x.getDouble(6));
            basaleOra = x.getLong(7);
            basaleFine = x.getLong(8);
            passi = (int) x.getLong(9);
            passiOra = x.getLong(10);
        }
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

    private static double numero(double v) {
        return Double.isNaN(v) ? -1 : v;
    }

    private static double valore(double v) {
        return v < 0 ? Double.NaN : v;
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
        carboidrati.headMap(adesso - STORIA).clear();
        // Se l'orologio del telefono è stato spostato indietro restano punti nel futuro.
        iob.tailMap(adesso + FUTURO_AMMESSO, false).clear();
    }
}
