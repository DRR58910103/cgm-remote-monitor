package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Base comune ai cinque stili. Le regole che riguardano la sicurezza stanno qui e valgono per tutti:
 * età del dato, scadenza, soglie, buchi nella curva IOB. Gli stili decidono solo l'aspetto.
 * Coordinate per lo schermo del Watch 3 Pro (466 × 466), scalate su altre misure.
 */
public abstract class Stile {

    public static final float LATO = 466f;
    /** Oltre questa età la glicemia non è più attuale: viene ingrigita e barrata. */
    public static final long SCADENZA = 11 * Archivio.MINUTO;
    /**
     * Misurato su una foto del GT 3 Pro: la data sta fra 277 e 298, l'ora fra 308 e 372 (larga da 147 a
     * 310), il dato in basso fra 386 e 410. Il nostro disegno finisce prima.
     */
    public static final float SOPRA_ORA = 272;
    /** Finestre del grafico selezionabili con un tocco. */
    public static final int[] FINESTRE_ORE = {3, 6, 1};

    /** Dà accesso ai caratteri inclusi nell'app. */
    public interface Caratteri {
        Typeface apri(String file);
    }

    static final float C = LATO / 2;
    static final int NERO = 0xFF000000;
    static final int BIANCO = 0xFFFFFFFF;

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path via = new Path();
    final RectF r = new RectF();
    private final SimpleDateFormat fOra = new SimpleDateFormat("HH:mm", Locale.ITALY);
    private final SimpleDateFormat fData = new SimpleDateFormat("EEE d MMM", Locale.ITALY);

    // Stato del fotogramma in corso
    Dati d;
    long ora, adesso, inizio, eta;
    int ore;
    boolean assente, vecchio, bassa, alta;
    String oraTesto, dataTesto, bgTesto, avviso;
    double iobTetto, iobFondo, smbMax;
    /** IOB attuale, "–" se manca o è scaduta. */
    String iobTesto;
    /** Dose dell'ultimo SMB ed età, "" se non ce ne sono. */
    String smbTesto, smbQuando;

    public abstract String nome();

    /** Centri dei due pulsanti: calcolatore (x, y) e target temporaneo (x, y). */
    public abstract float[] pulsanti();

    abstract void corpo(Canvas c);

    /**
     * Versione da caricare sull'orologio come immagine: niente pulsanti, colori piatti (il file resta
     * piccolo) e tutto sopra {@link #SOPRA_ORA}, perché più in basso scrive l'orologio.
     */
    abstract void corpoPolso(Canvas c);

    /**
     * @param ora     ora da mostrare (orologio del dispositivo)
     * @param adesso  ora con cui calcolare l'età dei dati (orologio del telefono)
     * @param avviso  riga di stato quando la glicemia manca, oppure null
     */
    public final void disegna(Canvas c, float lato, Dati dati, long ora, long adesso, int ore, String avviso) {
        prepara(dati, ora, adesso, ore, avviso);
        c.drawColor(NERO);
        c.save();
        c.scale(lato / LATO, lato / LATO);
        corpo(c);
        c.restore();
    }

    /** Immagine per l'orologio. Non cambia finché non ne arriva un'altra: solo orari, mai "minuti fa". */
    public final void disegnaPolso(Canvas c, float lato, Dati dati, long adesso, int ore) {
        disegnaPolso(c, lato, dati, adesso, ore, null);
    }

    /** @param pausa se presente, al posto dei dati: al polso non deve restare una glicemia che nessuno aggiorna */
    public final void disegnaPolso(Canvas c, float lato, Dati dati, long adesso, int ore, String pausa) {
        prepara(pausa == null ? dati : Dati.vuoti(adesso), adesso, adesso, ore, pausa);
        c.drawColor(NERO);
        c.save();
        c.scale(lato / LATO, lato / LATO);
        corpoPolso(c);
        c.restore();
    }

    private void prepara(Dati dati, long ora, long adesso, int ore, String avviso) {
        this.d = dati;
        this.ora = ora;
        this.adesso = adesso;
        this.ore = ore;
        this.avviso = avviso;
        inizio = adesso - ore * 60 * Archivio.MINUTO;
        eta = adesso - d.bgTempo;
        assente = Double.isNaN(d.bg) || d.bgTempo == 0;
        vecchio = assente || eta > SCADENZA;
        bassa = !vecchio && !Double.isNaN(d.bassa) && d.bg < d.bassa;
        alta = !vecchio && !Double.isNaN(d.alta) && d.bg > d.alta;
        oraTesto = fOra.format(new Date(ora));
        dataTesto = fData.format(new Date(ora));
        bgTesto = assente ? "– –" : Formati.valore(d.bg, d.mmol);

        double min = 0, max = 0;
        for (Dati.Punto q : d.iob) {
            if (!dentro(q.t)) continue;
            min = Math.min(min, q.u);
            max = Math.max(max, q.u);
        }
        iobTetto = Formati.tetto(max);
        iobFondo = min < 0 ? -Formati.tetto(-min) : 0;
        Dati.Punto ultimo = d.iob.length == 0 ? null : d.iob[d.iob.length - 1];
        iobTesto = ultimo == null || adesso - ultimo.t > SCADENZA ? "–" : Formati.unita(ultimo.u);
        smbMax = 0;
        smbTesto = "–";
        smbQuando = "";
        for (Dati.Bolo b : d.boli) {
            if (!b.smb) continue;
            smbTesto = Formati.unita(b.u);
            smbQuando = Formati.durata(adesso - b.t);
            if (dentro(b.t)) smbMax = Math.max(smbMax, b.u);
        }
    }

    /** Come {@link #glicemia}, ma in mmol/L alza un poco il numero: la virgola scende sotto la riga. */
    final void glicemiaPolso(Canvas c, float base, float corpo, float largo, Typeface f, int colore) {
        glicemia(c, C, d.mmol ? base - 8 : base, d.mmol ? corpo * .88f : corpo, largo, f, colore);
    }

    /** Orologio: stato, delta e ora della lettura. */
    final String rigaPolso() {
        if (assente) return avviso != null ? avviso : "nessun dato";
        String quando = fOra.format(new Date(d.bgTempo));
        if (vecchio) return "scaduta, era delle " + quando;
        String s = bassa ? "BASSA  " : alta ? "ALTA  " : "";
        if (!Double.isNaN(d.delta)) s += Formati.variazione(d.delta, d.mmol) + "   ";
        return s + "ore " + quando;
    }

    /** Orologio: fino a quando fidarsi del numero, da confrontare con l'ora mostrata sopra. */
    final String validita() {
        if (assente) return avviso != null ? "nessuna glicemia" : "apri AAPS sul telefono";
        return vecchio ? "in attesa di dati" : "vale fino alle " + fOra.format(new Date(d.bgTempo + SCADENZA));
    }

    // ---- dati ----

    final boolean dentro(long t) {
        return t >= inizio && t <= adesso + Archivio.MINUTO;
    }

    /** Riga sotto la glicemia: stato rispetto alle soglie, delta, età. */
    final String riga() {
        if (assente) return avviso != null ? avviso : "nessun dato";
        if (vecchio) return "vecchio di " + Formati.durata(eta);
        String s = bassa ? "BASSA  " : alta ? "ALTA  " : "";
        if (!Double.isNaN(d.delta)) s += Formati.variazione(d.delta, d.mmol) + "   ";
        return s + (eta < Archivio.MINUTO ? "ora" : Formati.durata(eta) + " fa");
    }

    final boolean conFreccia() {
        return !vecchio && Formati.gradi(d.freccia) != Integer.MAX_VALUE;
    }

    final boolean frecciaDoppia() {
        return d.freccia.startsWith("Double") || d.freccia.startsWith("Triple");
    }

    final int stato(int normale, int rosso, int ambra, int grigio) {
        return vecchio ? grigio : bassa ? rosso : alta ? ambra : normale;
    }

    /** Tratti continui della curva: un buco di oltre 15 minuti non viene mai unito. */
    final List<int[]> tratti() {
        List<int[]> l = new ArrayList<>();
        int i = 0;
        while (i < d.iob.length) {
            if (!dentro(d.iob[i].t)) {
                i++;
                continue;
            }
            int j = i;
            while (j + 1 < d.iob.length && dentro(d.iob[j + 1].t)
                    && d.iob[j + 1].t - d.iob[j].t <= 15 * Archivio.MINUTO) j++;
            l.add(new int[]{i, j});
            i = j + 1;
        }
        return l;
    }

    /** IOB misurata più vicina all'istante t, NaN se la più vicina dista oltre 7,5 minuti. */
    final double iobA(long t) {
        double v = Double.NaN;
        long migliore = 15 * Archivio.MINUTO / 2 + 1;
        for (Dati.Punto q : d.iob) {
            if (Math.abs(q.t - t) < migliore) {
                migliore = Math.abs(q.t - t);
                v = q.u;
            }
        }
        return v;
    }

    /** SMB sommati in n colonne uguali della finestra. */
    final double[] smbColonne(int n) {
        double[] v = new double[n];
        for (Dati.Bolo b : d.boli)
            if (b.smb && dentro(b.t)) v[(int) Math.min(n - 1, (b.t - inizio) * n / (adesso - inizio))] += b.u;
        return v;
    }

    final float x(long t, float x0, float x1) {
        return x0 + (x1 - x0) * Math.min(1f, (t - inizio) / (float) (adesso - inizio));
    }

    final float y(double u, float alto, float basso) {
        return basso - (float) ((u - iobFondo) / (iobTetto - iobFondo)) * (basso - alto);
    }

    // ---- disegno ----

    final void riempi(int colore) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(colore);
    }

    final void sfuma(Shader s) {
        riempi(BIANCO);
        p.setShader(s);
    }

    final void traccia(int colore, float spessore, boolean tondo) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(spessore);
        p.setStrokeCap(tondo ? Paint.Cap.ROUND : Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(colore);
    }

    final void riquadro(Canvas c, float x0, float y0, float x1, float y1, float raggio) {
        r.set(x0, y0, x1, y1);
        c.drawRoundRect(r, raggio, raggio, p);
    }

    final float misura(String s, float corpo, Typeface f) {
        p.setTypeface(f);
        p.setTextSize(corpo);
        return p.measureText(s);
    }

    final void testo(Canvas c, String s, float x, float y, float corpo, Typeface f, int colore, Paint.Align a) {
        riempi(colore);
        p.setTypeface(f);
        p.setTextSize(corpo);
        p.setTextAlign(a);
        c.drawText(s, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    /** Testo centrato che si rimpicciolisce se supera la larghezza disponibile. */
    final void adatta(Canvas c, String s, float x, float y, float corpo, float largo, Typeface f, int colore) {
        float w = misura(s, corpo, f);
        testo(c, s, x, y, w > largo ? corpo * largo / w : corpo, f, colore, Paint.Align.CENTER);
    }

    /** Due parti affiancate: nome in secondo piano, valore in evidenza. Restituisce la fine. */
    final float coppia(Canvas c, String nome, String valore, float x, float y, float corpo,
                       Typeface a, Typeface b, int coloreA, int coloreB) {
        testo(c, nome, x, y, corpo, a, coloreA, Paint.Align.LEFT);
        x += misura(nome + " ", corpo, a);
        testo(c, valore, x, y, corpo, b, coloreB, Paint.Align.LEFT);
        return x + misura(valore, corpo, b);
    }

    /** Glicemia centrata in cx con la freccia a destra; se il dato è scaduto la barra. */
    final void glicemia(Canvas c, float cx, float base, float corpo, float largo, Typeface f, int colore) {
        float w = misura(bgTesto, corpo, f), k = corpo / 100;
        float coda = conFreccia() ? (frecciaDoppia() ? 78 : 56) * k : 0;
        if (w + coda > largo) {
            float s = largo / (w + coda);
            corpo *= s;
            k *= s;
            w *= s;
            coda *= s;
        }
        float x = cx - (w + coda) / 2, m = base - 36 * k;
        testo(c, bgTesto, x, base, corpo, f, colore, Paint.Align.LEFT);
        if (vecchio && !assente) {
            traccia(colore, 5 * k, false);
            c.drawLine(x - 8 * k, m, x + w + 8 * k, m, p);
        }
        if (!conFreccia()) return;
        float fx = x + w + 36 * k;
        freccia(c, fx, m, 17 * k, 6.5f * k, colore);
        if (frecciaDoppia()) freccia(c, fx + 23 * k, m, 17 * k, 6.5f * k, colore);
    }

    final void freccia(Canvas c, float cx, float cy, float mezza, float spessore, int colore) {
        c.save();
        c.rotate(Formati.gradi(d.freccia), cx, cy);
        traccia(colore, spessore, true);
        via.reset();
        via.moveTo(cx - mezza, cy);
        via.lineTo(cx + mezza, cy);
        via.moveTo(cx + mezza * .35f, cy - mezza * .65f);
        via.lineTo(cx + mezza, cy);
        via.lineTo(cx + mezza * .35f, cy + mezza * .65f);
        c.drawPath(via, p);
        c.restore();
    }

    /** Curva IOB lineare: area, linea e punto finale con contorno dello sfondo. */
    final void curva(Canvas c, float x0, float x1, float alto, float basso, int linea, int area, int sfondo, float spessore) {
        float zero = y(0, alto, basso);
        for (int[] t : tratti()) {
            if (t[0] < t[1]) {
                via.reset();
                via.moveTo(x(d.iob[t[0]].t, x0, x1), zero);
                for (int k = t[0]; k <= t[1]; k++) via.lineTo(x(d.iob[k].t, x0, x1), y(d.iob[k].u, alto, basso));
                via.lineTo(x(d.iob[t[1]].t, x0, x1), zero);
                via.close();
                riempi(area);
                c.drawPath(via, p);
                via.reset();
                via.moveTo(x(d.iob[t[0]].t, x0, x1), y(d.iob[t[0]].u, alto, basso));
                for (int k = t[0] + 1; k <= t[1]; k++) via.lineTo(x(d.iob[k].t, x0, x1), y(d.iob[k].u, alto, basso));
                traccia(linea, spessore, true);
                c.drawPath(via, p);
            }
            if (t[1] == d.iob.length - 1 || t[0] == t[1]) {
                float a = x(d.iob[t[1]].t, x0, x1), b = y(d.iob[t[1]].u, alto, basso);
                riempi(sfondo);
                c.drawCircle(a, b, 7, p);
                riempi(linea);
                c.drawCircle(a, b, 5, p);
            }
        }
    }

    final void barre(Canvas c, float x0, float x1, float alto, float basso, int colore, float massimo) {
        float passo = (x1 - x0) * 5 * Archivio.MINUTO / (adesso - inizio);
        float m = Math.max(1.5f, Math.min(massimo, (passo - 2) / 2));
        riempi(colore);
        for (Dati.Bolo b : d.boli) {
            if (!b.smb || !dentro(b.t)) continue;
            float x = Math.max(x0 + m, Math.min(x1 - m, x(b.t, x0, x1)));
            float y = Math.min(basso - 3, basso - (float) (b.u / smbMax) * (basso - alto));
            riquadro(c, x - m, y, x + m, basso, Math.min(m, (basso - y) / 2));
        }
    }

    /** Boli non SMB: rombo con la dose; quelli troppo vicini condividono una somma, "4+1,5". */
    final void rombi(Canvas c, float x0, float x1, float y, Typeface f, float corpo, int colore) {
        int i = d.boli.length - 1;
        while (i >= 0) {
            Dati.Bolo b = d.boli[i--];
            if (b.smb || !dentro(b.t)) continue;
            float destra = x(b.t, x0, x1), sinistra = destra;
            String s = Formati.numero(b.u);
            double somma = b.u;
            int quanti = 1;
            rombo(c, destra, y, 7, colore);
            for (; i >= 0 && dentro(d.boli[i].t); i--) {
                if (d.boli[i].smb) continue;
                float x = x(d.boli[i].t, x0, x1);
                if (sinistra - x > 60) break;
                sinistra = x;
                rombo(c, x, y, 7, colore);
                somma += d.boli[i].u;
                s = Formati.dosi(s, d.boli[i].u, somma, ++quanti);
            }
            float w = misura(s, corpo, f);
            float da = destra + 11 + w > x1 ? sinistra - 11 - w : destra + 11;
            // Senza posto resta il solo rombo: una dose coperta a metà si leggerebbe male.
            if (da < x0 - 6) continue;
            testo(c, s, da, y + corpo * .35f, corpo, f, colore, Paint.Align.LEFT);
        }
    }

    final void rombo(Canvas c, float x, float y, float m, int colore) {
        via.reset();
        via.moveTo(x, y - m - 1);
        via.lineTo(x + m, y);
        via.lineTo(x, y + m + 1);
        via.lineTo(x - m, y);
        via.close();
        riempi(colore);
        c.drawPath(via, p);
    }

    /** Icona "Calcolatore": tasti e display. m = metà altezza. */
    final void iconaCalcolatore(Canvas c, float x, float y, float m, int colore) {
        traccia(colore, m * .2f, true);
        riquadro(c, x - m * .76f, y - m, x + m * .76f, y + m, m * .3f);
        c.drawLine(x - m * .36f, y - m * .5f, x + m * .36f, y - m * .5f, p);
        riempi(colore);
        for (int i = -1; i <= 1; i++)
            for (int j = 0; j <= 1; j++) c.drawCircle(x + i * m * .38f, y + m * (.05f + j * .48f), m * .13f, p);
    }

    /** Icona "Target temporaneo": persona che corre. */
    final void iconaCorsa(Canvas c, float x, float y, float m, int colore) {
        riempi(colore);
        c.drawCircle(x + m * .38f, y - m * .82f, m * .22f, p);
        traccia(colore, m * .24f, true);
        spezzata(c, x, y, m, .12f, -.42f, -.12f, .18f);                       // busto
        spezzata(c, x, y, m, -.62f, -.14f, -.34f, -.46f, .12f, -.42f, .36f, -.06f, .74f, -.1f); // braccia
        spezzata(c, x, y, m, -.12f, .18f, .3f, .46f, .16f, .98f);             // gamba avanti
        spezzata(c, x, y, m, -.12f, .18f, -.3f, .6f, -.8f, .62f);             // gamba indietro
    }

    private void spezzata(Canvas c, float x, float y, float m, float... q) {
        via.reset();
        via.moveTo(x + q[0] * m, y + q[1] * m);
        for (int i = 2; i < q.length; i += 2) via.lineTo(x + q[i] * m, y + q[i + 1] * m);
        c.drawPath(via, p);
    }
}
