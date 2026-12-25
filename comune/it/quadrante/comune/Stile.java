package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Base comune dei quadranti. Le regole che riguardano la sicurezza stanno qui e valgono per tutti: ora e scadenza
 * della lettura, soglie, buchi nelle curve. Gli stili decidono solo l'aspetto.
 *
 * Il quadrante è un'immagine per l'orologio, su uno schermo di 466 × 466: non cambia finché non ne arriva un'altra,
 * quindi contiene solo orari e mai "minuti fa". I colori sono piatti perché il file resti piccolo.
 */
public abstract class Stile {

    /** Dà accesso ai caratteri inclusi nell'app. */
    public interface Caratteri {
        Typeface apri(String file);
    }

    public static final float LATO = 466f;
    /** Oltre questa età la glicemia non è più attuale: viene ingrigita e barrata. */
    public static final long SCADENZA = 11 * Archivio.MINUTO;
    /** Quanto avanti si mostra la previsione di AAPS. */
    public static final long ANTICIPO = 20 * Archivio.MINUTO;
    /** Soglie dei colori, in mg/dL. */
    public static final double BASSA = 70, ALTA = 140, MOLTO_ALTA = 180;
    /**
     * Misurato su una foto del GT 3 Pro: l'orologio scrive la data fra 277 e 298, l'ora fra 308 e 372 (larga da 147 a
     * 310), i passi fra 386 e 410. Restano liberi i lati dell'ora e la striscia più in basso.
     */
    public static final float SOPRA_ORA = 272;
    /** Finestre del grafico fra cui scegliere. */
    public static final int[] FINESTRE_ORE = {3, 6, 1};

    static final float C = LATO / 2;
    /** Centri degli spazi liberi ai lati dell'ora, e base della riga più in basso. */
    static final float SINISTRA = 88, DESTRA = 378, SOTTO = 438;
    static final int NERO = 0xFF000000, BIANCO = 0xFFFFFFFF;
    static final int GIALLO = 0xFFFFD60A, ROSSO = 0xFFFF453A, IN_SOGLIA = 0xFF30D158;
    /** Righe a 70, 140 e 180: tinte pallide e smorzate, si vedono senza competere con la linea. */
    static final int[] PALLIDI = {0xFF94686A, 0xFF8F885F, 0xFF94686A};
    static final double[] SOGLIE = {BASSA, ALTA, MOLTO_ALTA};

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path via = new Path();
    final RectF r = new RectF();
    private final SimpleDateFormat fOra = new SimpleDateFormat("HH:mm", Locale.ITALY);

    // Stato dell'immagine in corso
    Dati d;
    long adesso, inizio, fine;
    int ore;
    boolean assente, vecchio, bassa, alta, moltoAlta;
    String bgTesto, avviso;
    double iobTetto, iobFondo, smbMax, smbSomma, gMin, gMax;
    /** IOB attuale, "–" se manca o è scaduta. */
    String iobTesto;
    /** Dose dell'ultimo SMB e ora, "–" e "" se non ce ne sono. */
    String smbTesto, smbOra;
    /** Glicemia prevista da AAPS fra 20 minuti dalla lettura, NaN se manca. */
    double prevista;

    /** Carattere leggero e carattere forte. */
    final Typeface a, b;

    Stile(Caratteri f, String leggero, String forte) {
        a = leggero == null ? null : f.apri(leggero + ".ttf");
        b = forte == null ? null : f.apri(forte + ".ttf");
    }

    public abstract String nome();

    abstract void corpo(Canvas c);

    /** @param pausa se presente, al posto dei dati: al polso non deve restare una glicemia che nessuno aggiorna */
    public final void disegna(Canvas c, float lato, Dati dati, long adesso, int ore, String pausa) {
        prepara(pausa == null ? dati : Dati.vuoti(adesso), adesso, ore, pausa);
        c.drawColor(NERO);
        c.save();
        c.scale(lato / LATO, lato / LATO);
        corpo(c);
        c.restore();
    }

    private void prepara(Dati dati, long adesso, int ore, String avviso) {
        this.d = dati;
        this.adesso = adesso;
        this.ore = ore;
        this.avviso = avviso;
        assente = Double.isNaN(d.bg) || d.bgTempo == 0;
        vecchio = assente || adesso - d.bgTempo > SCADENZA;
        bassa = !vecchio && d.bg < BASSA;
        alta = !vecchio && d.bg > ALTA;
        moltoAlta = !vecchio && d.bg > MOLTO_ALTA;
        bgTesto = assente ? "– –" : Formati.valore(d.bg, d.mmol);
        prevista = vecchio ? Double.NaN : d.prevista(d.bgTempo + ANTICIPO);
        inizio = adesso - ore * 60 * Archivio.MINUTO;
        fine = Double.isNaN(prevista) ? adesso : Math.max(adesso, d.bgTempo + ANTICIPO);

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
        smbMax = smbSomma = 0;
        smbTesto = "–";
        smbOra = "";
        for (Dati.Bolo b : d.boli) {
            if (!b.smb) continue;
            smbTesto = Formati.unita(b.u);
            smbOra = fOra.format(new Date(b.t));
            if (!dentro(b.t)) continue;
            smbMax = Math.max(smbMax, b.u);
            smbSomma += b.u;
        }
        gMin = 40;
        gMax = 200;
        for (Dati.Punto q : d.letture) if (dentro(q.t)) gMax = Math.max(gMax, q.u + 10);
        if (!Double.isNaN(prevista)) gMax = Math.max(gMax, prevista + 10);
    }

    // ---- testi ----

    /** Variazione e ora della lettura. */
    final String riga() {
        if (assente) return avviso != null ? avviso : "nessun dato";
        String quando = fOra.format(new Date(d.bgTempo));
        if (vecchio) return "scaduta, era delle " + quando;
        String s = bassa ? "BASSA  " : moltoAlta ? "ALTA  " : ""; // lo stesso rosso: lo dice la parola
        if (!Double.isNaN(d.delta)) s += Formati.variazione(d.delta, d.mmol) + "   ";
        return s + "ore " + quando;
    }

    /** Fino a quando fidarsi del numero, da confrontare con l'ora mostrata dall'orologio. */
    final String validita() {
        if (assente) return avviso != null ? "nessuna glicemia" : "apri AAPS sul telefono";
        return vecchio ? "in attesa di dati" : "vale fino alle " + fOra.format(new Date(d.bgTempo + SCADENZA));
    }

    /** Previsione di AAPS con l'ora a cui si riferisce, "" se manca. */
    final String previsione() {
        return Double.isNaN(prevista) ? "" : "prev. " + Formati.valore(prevista, d.mmol) + " alle " + fOra.format(new Date(d.bgTempo + ANTICIPO));
    }

    final int stato(int normale, int rosso, int ambra, int grigio) {
        return vecchio ? grigio : bassa || moltoAlta ? rosso : alta ? ambra : normale;
    }

    /** Colore del numero: lo stesso della linea in quel punto. */
    final int colore(int normale) {
        return stato(normale, ROSSO, GIALLO, 0xFF98989F);
    }

    /** Se vero le linee escono scure: serve a disegnarne l'alone. */
    boolean alone;

    final int zona(double mgdl, int normale) {
        int k = mgdl < BASSA || mgdl > MOLTO_ALTA ? ROSSO : mgdl > ALTA ? GIALLO : normale;
        return alone ? NERO | (k >> 16 & 255) / 3 << 16 | (k >> 8 & 255) / 3 << 8 | (k & 255) / 3 : k;
    }

    // ---- posizione dei dati ----

    final boolean dentro(long t) {
        return t >= inizio && t <= adesso + Archivio.MINUTO;
    }

    final float quando(long t) {
        return Math.max(0, Math.min(1f, (t - inizio) / (float) (fine - inizio)));
    }

    final float quantaIob(double u) {
        return (float) ((u - iobFondo) / (iobTetto - iobFondo));
    }

    final float quantaGlicemia(double mgdl) {
        return (float) Math.max(0, Math.min(1, (mgdl - gMin) / (gMax - gMin)));
    }

    /** Tratti continui di una serie: un buco di oltre 15 minuti non viene mai unito. */
    final List<int[]> tratti(Dati.Punto[] s) {
        List<int[]> l = new ArrayList<>();
        int i = 0;
        while (i < s.length) {
            if (!dentro(s[i].t)) {
                i++;
                continue;
            }
            int j = i;
            while (j + 1 < s.length && dentro(s[j + 1].t) && s[j + 1].t - s[j].t <= 15 * Archivio.MINUTO) j++;
            l.add(new int[]{i, j});
            i = j + 1;
        }
        return l;
    }

    /** Valore misurato più vicino all'istante t, NaN se il più vicino dista oltre 7,5 minuti. */
    static double vicino(Dati.Punto[] s, long t) {
        double v = Double.NaN;
        long migliore = 15 * Archivio.MINUTO / 2 + 1;
        for (Dati.Punto q : s) {
            if (Math.abs(q.t - t) < migliore) {
                migliore = Math.abs(q.t - t);
                v = q.u;
            }
        }
        return v;
    }

    /** SMB sommati in n colonne uguali da {@link #inizio} a {@link #fine}. */
    final double[] smbColonne(int n) {
        double[] v = new double[n];
        for (Dati.Bolo b : d.boli)
            if (b.smb && dentro(b.t)) v[(int) Math.min(n - 1, quando(b.t) * n)] += b.u;
        return v;
    }

    // ---- grafici ----

    private void vai(Piano q, float t0, float v0, float t1, float v1) {
        int n = q.parti(t1 - t0);
        for (int i = 1; i <= n; i++) {
            q.punto(t0 + (t1 - t0) * i / n, v0 + (v1 - v0) * i / n);
            via.lineTo(q.x, q.y);
        }
    }

    private void parti(Piano q, float t, float v) {
        via.reset();
        q.punto(t, v);
        via.moveTo(q.x, q.y);
    }

    /**
     * Linea della glicemia sulle righe delle soglie: verde fra 70 e 140, gialla fino a 180, rossa sotto 70 e sopra 180. Il colore cambia nel punto
     * esatto in cui attraversa la soglia. Seguono, a puntini, i 20 minuti previsti da AAPS.
     */
    final void glicemie(Canvas c, Piano q, int normale, float spessore, int sfondo) {
        if (!alone) soglie(c, q);
        for (int[] t : tratti(d.letture)) {
            for (int k = t[0]; k < t[1]; k++) pezzo(c, q, d.letture[k], d.letture[k + 1], normale, spessore);
            if (t[0] == t[1]) punto(c, q, d.letture[t[0]], spessore * .8f, normale);
        }
        if (vecchio) return;
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            long t = d.bgTempo + i * ANTICIPO / 4;
            double v = d.prevista(t);
            if (!Double.isNaN(v)) punto(c, q, new Dati.Punto(t, v), spessore * .55f, normale);
        }
        riempi(sfondo);
        q.punto(quando(d.bgTempo), quantaGlicemia(d.bg));
        c.drawCircle(q.x, q.y, spessore * 1.5f + 1, p);
        punto(c, q, new Dati.Punto(d.bgTempo, d.bg), spessore * 1.15f, normale);
    }

    private void punto(Canvas c, Piano q, Dati.Punto a, float raggio, int normale) {
        riempi(zona(a.u, normale));
        q.punto(quando(a.t), quantaGlicemia(a.u));
        c.drawCircle(q.x, q.y, raggio, p);
    }

    private void pezzo(Canvas c, Piano q, Dati.Punto a, Dati.Punto b, int normale, float spessore) {
        // Frazioni del tratto in cui si attraversa una soglia, in ordine
        double prima = 0;
        double[] tagli = new double[SOGLIE.length + 1];
        for (int i = 0; i < SOGLIE.length; i++) tagli[i] = (SOGLIE[b.u > a.u ? i : SOGLIE.length - 1 - i] - a.u) / (b.u - a.u);
        tagli[SOGLIE.length] = 1;
        for (double s : tagli) {
            if (!(s > prima && s <= 1)) continue;
            double u0 = a.u + (b.u - a.u) * prima, u1 = a.u + (b.u - a.u) * s;
            float t0 = quando(a.t + (long) ((b.t - a.t) * prima)), t1 = quando(a.t + (long) ((b.t - a.t) * s));
            parti(q, t0, quantaGlicemia(u0));
            vai(q, t0, quantaGlicemia(u0), t1, quantaGlicemia(u1));
            traccia(zona((u0 + u1) / 2, normale), spessore, true);
            c.drawPath(via, p);
            prima = s;
        }
    }

    final void soglie(Canvas c, Piano q) {
        for (int i = 0; i < SOGLIE.length; i++) orizzonte(c, q, quantaGlicemia(SOGLIE[i]), PALLIDI[i], 1.6f);
    }

    final void orizzonte(Canvas c, Piano q, float v, int colore, float spessore) {
        parti(q, 0, v);
        vai(q, 0, v, 1, v);
        traccia(colore, spessore, false);
        c.drawPath(via, p);
    }

    /** Curva IOB: area, linea e punto finale con contorno dello sfondo. */
    final void insulina(Canvas c, Piano q, int linea, int area, float spessore, int sfondo) {
        float zero = quantaIob(0);
        for (int[] t : tratti(d.iob)) {
            float a = quando(d.iob[t[0]].t), b = quando(d.iob[t[1]].t);
            if (t[0] < t[1]) {
                if (area != 0) {
                    parti(q, a, zero);
                    curva(q, t);
                    q.punto(b, zero);
                    via.lineTo(q.x, q.y);
                    vai(q, b, zero, a, zero);
                    via.close();
                    riempi(area);
                    c.drawPath(via, p);
                }
                parti(q, a, quantaIob(d.iob[t[0]].u));
                curva(q, t);
                traccia(linea, spessore, true);
                c.drawPath(via, p);
            }
            if (t[1] == d.iob.length - 1 || t[0] == t[1]) {
                q.punto(b, quantaIob(d.iob[t[1]].u));
                riempi(sfondo);
                c.drawCircle(q.x, q.y, spessore * 1.8f, p);
                riempi(linea);
                c.drawCircle(q.x, q.y, spessore * 1.3f, p);
            }
        }
    }

    private void curva(Piano q, int[] t) {
        q.punto(quando(d.iob[t[0]].t), quantaIob(d.iob[t[0]].u));
        via.lineTo(q.x, q.y);
        for (int k = t[0]; k < t[1]; k++)
            vai(q, quando(d.iob[k].t), quantaIob(d.iob[k].u), quando(d.iob[k + 1].t), quantaIob(d.iob[k + 1].u));
    }

    /** Un'asta per SMB, alta in proporzione alla dose. */
    final void smb(Canvas c, Piano q, int colore, float massimo) {
        float passo = Math.abs(q.lungo(.5f)) * 5 * Archivio.MINUTO / (fine - inizio);
        for (Dati.Bolo b : d.boli) {
            if (!b.smb || !dentro(b.t)) continue;
            traccia(colore, Math.max(2.5f, Math.min(massimo, passo - 2)), false);
            asta(c, q, quando(b.t), 0, Math.max(.16f, (float) (b.u / smbMax)));
        }
    }

    final void asta(Canvas c, Piano q, float t, float da, float a) {
        q.punto(t, da);
        float x = q.x, y = q.y;
        q.punto(t, a);
        c.drawLine(x, y, q.x, q.y, p);
    }

    /** Boli non SMB: rombo con la dose accanto; quelli vicini condividono una somma, "4+1,5". */
    final void boli(Canvas c, Piano q, float v, float corpo, int colore, int sfondo) {
        float lungo = q.lungo(v);
        int i = d.boli.length - 1;
        while (i >= 0) {
            Dati.Bolo bolo = d.boli[i--];
            if (bolo.smb || !dentro(bolo.t)) continue;
            float destra = quando(bolo.t) * lungo, sinistra = destra;
            String s = Formati.numero(bolo.u);
            double somma = bolo.u;
            int quanti = 1;
            rombo(c, q, bolo.t, v, colore);
            for (; i >= 0 && dentro(d.boli[i].t); i--) {
                if (d.boli[i].smb) continue;
                float x = quando(d.boli[i].t) * lungo;
                if (sinistra - x > 60) break;
                sinistra = x;
                rombo(c, q, d.boli[i].t, v, colore);
                somma += d.boli[i].u;
                s = Formati.dosi(s, d.boli[i].u, somma, ++quanti);
            }
            float w = misura(s, corpo, b), da = destra + 11 + w > lungo ? sinistra - 11 - w : destra + 11;
            // Senza posto resta il solo rombo: una dose coperta a metà si leggerebbe male.
            if (da < 0) continue;
            float t = (da + w / 2) / lungo;
            q.punto(t, v);
            float x = q.x, y = q.y;
            c.save();
            c.rotate(q.gradi(t), x, y);
            riempi(sfondo);
            riquadro(c, x - w / 2 - 3, y - corpo * .52f, x + w / 2 + 3, y + corpo * .52f, 5);
            testo(c, s, x, y + corpo * .35f, corpo, b, colore, Paint.Align.CENTER);
            c.restore();
        }
    }

    private void rombo(Canvas c, Piano q, long t, float v, int colore) {
        q.punto(quando(t), v);
        via.reset();
        via.moveTo(q.x, q.y - 8);
        via.lineTo(q.x + 7, q.y);
        via.lineTo(q.x, q.y + 8);
        via.lineTo(q.x - 7, q.y);
        via.close();
        riempi(colore);
        c.drawPath(via, p);
    }

    /** Arco di cerchio, angoli in gradi dalle 12. */
    final void arco(Canvas c, float raggio, float da, float a, int colore, float spessore, boolean tondo) {
        traccia(colore, spessore, tondo);
        r.set(C - raggio, C - raggio, C + raggio, C + raggio);
        c.drawArc(r, da - 90, a - da, false, p);
    }

    // ---- pennelli e testi ----

    final void riempi(int colore) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(colore);
    }

    final void traccia(int colore, float spessore, boolean tondo) {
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
        if (s.isEmpty()) return;
        float w = misura(s, corpo, f);
        testo(c, s, x, y, w > largo ? corpo * largo / w : corpo, f, colore, Paint.Align.CENTER);
    }

    /** Due parti affiancate e centrate in x: nome in secondo piano, valore in evidenza. */
    final void coppia(Canvas c, String nome, String valore, float x, float y, float corpo,
                      int coloreA, int coloreB) {
        float n = misura(nome + " ", corpo, a);
        x -= (n + misura(valore, corpo, b)) / 2;
        testo(c, nome, x, y, corpo, a, coloreA, Paint.Align.LEFT);
        testo(c, valore, x + n, y, corpo, b, coloreB, Paint.Align.LEFT);
    }

    /** IOB a sinistra e ultimo SMB a destra dell'ora scritta dall'orologio. */
    final void lati(Canvas c, int nomi, int iob, int smb) {
        lato(c, SINISTRA, "IOB", iobTesto, "", nomi, iob);
        lato(c, DESTRA, "SMB", smbTesto, smbOra, nomi, smb);
    }

    final void lato(Canvas c, float x, String nome, String valore, String sotto, int nomi, int colore) {
        testo(c, nome, x, 316, 20, a, nomi, Paint.Align.CENTER);
        adatta(c, valore.replace(" U", ""), x, 344, 27, 78, b, colore);
        adatta(c, sotto, x, 368, 19, 78, a, nomi);
    }

    /** Glicemia centrata in cx con la freccia a destra; se il dato è scaduto la barra. */
    final void glicemia(Canvas c, float cx, float base, float corpo, float largo, int colore) {
        if (d.mmol) { // la virgola scende sotto la riga
            corpo *= .88f;
            base -= corpo * .08f;
        }
        // Le cifre in alto non devono uscire dal bordo tondo.
        float su = C - base + corpo * .74f;
        if (cx == C) largo = Math.min(largo, 2 * (float) Math.sqrt(228 * 228 - su * su));
        float w = misura(bgTesto, corpo, b), k = corpo / 100, coda = conFreccia() ? (frecciaDoppia() ? 78 : 56) * k : 0;
        if (w + coda > largo) {
            float s = largo / (w + coda);
            corpo *= s;
            k *= s;
            w *= s;
            coda *= s;
        }
        float x = cx - (w + coda) / 2, m = base - 36 * k;
        testo(c, bgTesto, x, base, corpo, b, colore, Paint.Align.LEFT);
        if (vecchio && !assente) {
            traccia(colore, 5 * k, false);
            c.drawLine(x - 8 * k, m, x + w + 8 * k, m, p);
        }
        if (!conFreccia()) return;
        float fx = x + w + 36 * k;
        freccia(c, fx, m, 17 * k, 6.5f * k, colore);
        if (frecciaDoppia()) freccia(c, fx + 23 * k, m, 17 * k, 6.5f * k, colore);
    }

    final boolean conFreccia() {
        return !vecchio && Formati.gradi(d.freccia) != Integer.MAX_VALUE;
    }

    final boolean frecciaDoppia() {
        return d.freccia.startsWith("Double") || d.freccia.startsWith("Triple");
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
}
