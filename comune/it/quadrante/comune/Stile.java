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
    /**
     * Misurato su una foto del GT 3 Pro: l'orologio scrive la data fra 277 e 298 e l'ora fra 308 e 372 (larga da 147 a
     * 310). Restano liberi i lati dell'ora e tutto lo spazio sotto; i passi li scrive l'app, più grandi.
     */
    public static final float SOPRA_ORA = 272;
    /** Le due pagine di ogni stile, da alternare con un tocco. */
    public static final int SGUARDO = 0, GRAFICI = 1;
    /** Finestre del grafico fra cui scegliere. */
    public static final int[] FINESTRE_ORE = {3, 6, 1};

    static final float C = LATO / 2;
    /** Centri degli spazi liberi ai lati dell'ora. */
    static final float SINISTRA = 93, DESTRA = 372;
    static final int GRANO = 0xFFF0CFA0; // carboidrati
    static final int NERO = 0xFF000000, BIANCO = 0xFFFFFFFF;
    /** Colore delle scritte che avvisano di un dato vecchio. */
    int attento = 0xFFFFD60A;
    /** Righe delle tre soglie: tinte pallide e smorzate, si vedono senza competere con la linea. */
    final int[] pallidi = new int[3];
    /** Colori scelti per le quattro fasce, dalla bassa alla molto alta, nel tono dello stile. */
    final int[] fasce = new int[4];
    Aspetto v;
    double[] soglie;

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

    /** Colori dello stile: testo, testo secondario, IOB, SMB, evidenza, sfondo dei grafici. */
    float libero = 227; // raggio lasciato libero dalle decorazioni sul bordo
    int testo = BIANCO, tenue, iob, smb, evidenza, sfondo = NERO;

    final void colori(int testo, int tenue, int iob, int smb, int evidenza, int sfondo) {
        this.testo = testo;
        this.tenue = tenue;
        this.iob = iob;
        this.smb = smb;
        this.evidenza = evidenza;
        this.sfondo = sfondo;
    }

    public abstract String nome();

    /** Colpo d'occhio: il numero più grande possibile e poco altro. */
    abstract void sguardo(Canvas c);

    /** Un solo grafico alto: glicemia, previsione, target, IOB, SMB, boli e carboidrati. */
    abstract void grafici(Canvas c);

    /** @param pausa se presente, al posto dei dati: al polso non deve restare una glicemia che nessuno aggiorna */
    public final void disegna(Canvas c, float lato, Dati dati, long adesso, Aspetto aspetto, String pausa) {
        v = aspetto;
        soglie = v.soglie.valori;
        for (int i = 0; i < 4; i++) fasce[i] = tono(v.soglie.colori[i]);
        for (int i = 0; i < 3; i++) pallidi[i] = mischia(fasce[i == 0 ? 0 : i + 1], 0xFF76767A, .78f);
        prepara(pausa == null ? dati : Dati.vuoti(adesso), adesso, v.ore, pausa);
        c.drawColor(NERO);
        c.save();
        c.scale(lato / LATO, lato / LATO);
        if (v.pagina == GRAFICI) grafici(c);
        else sguardo(c);
        piede(c);
        c.restore();
    }

    private void prepara(Dati dati, long adesso, int ore, String avviso) {
        this.d = dati;
        this.adesso = adesso;
        this.ore = ore;
        this.avviso = avviso;
        assente = Double.isNaN(d.bg) || d.bgTempo == 0;
        vecchio = assente || adesso - d.bgTempo > SCADENZA;
        bassa = !vecchio && d.bg < soglie[0];
        alta = !vecchio && d.bg > soglie[1];
        moltoAlta = !vecchio && d.bg > soglie[2];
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
        gMax = Math.max(200, soglie[2] + 15);
        for (Dati.Punto q : d.letture) if (dentro(q.t)) gMax = Math.max(gMax, q.u + 10);
        if (!Double.isNaN(prevista)) gMax = Math.max(gMax, prevista + 10);
    }

    // ---- testi ----

    /** Variazione e ora della lettura. */
    final String riga() {
        if (assente) return avviso != null ? avviso : "nessun dato";
        String quando = fOra.format(new Date(d.bgTempo));
        if (vecchio) return "scaduta, era delle " + quando;
        String s = bassa ? "BASSA  " : moltoAlta ? "ALTA  " : ""; // i due colori possono essere uguali: lo dice la parola
        if (!Double.isNaN(d.delta)) s += Formati.variazione(d.delta, d.mmol) + "   ";
        return s + "ore " + quando;
    }

    /** Fino a quando fidarsi del numero, da confrontare con l'ora mostrata dall'orologio. */
    final String validita() {
        if (assente) return avviso != null ? "nessuna glicemia" : "apri AAPS";
        return vecchio ? "in attesa di dati" : "vale fino alle " + fOra.format(new Date(d.bgTempo + SCADENZA));
    }

    /** Previsione di AAPS con l'ora a cui si riferisce, "" se manca. */
    final String previsione() {
        return Double.isNaN(prevista) ? "" : "prevista " + Formati.valore(prevista, d.mmol) + " alle " + fOra.format(new Date(d.bgTempo + ANTICIPO));
    }

    /** Colore del numero: quello dello stile nelle soglie, fuori quello della linea in quel punto. */
    final int colore(int normale) {
        return vecchio ? 0xFF98989F : fuori() ? fasce[v.soglie.fascia(d.bg)] : normale;
    }

    final boolean fuori() {
        return bassa || alta;
    }

    /** Il colore scelto nell'app adattato allo stile: di norma così com'è. */
    int tono(int colore) {
        return colore;
    }

    /** Media pesata di due colori; q è il peso del secondo. */
    static int mischia(int a, int b, float q) {
        int k = 0xFF;
        for (int s = 16; s >= 0; s -= 8) k = k << 8 | Math.round((a >> s & 255) * (1 - q) + (b >> s & 255) * q);
        return k;
    }

    /** Se vero le linee escono scure: serve a disegnarne l'alone. */
    boolean alone;

    final int zona(double mgdl) {
        int k = fasce[v.soglie.fascia(mgdl)];
        return alone ? NERO | (k >> 16 & 255) / 3 << 16 | (k >> 8 & 255) / 3 << 8 | (k & 255) / 3 : k;
    }

    /** Per la pagina dei grafici, dove c'è una sola riga. */
    final String rigaBreve() {
        if (vecchio) return assente ? riga() : "scaduta, ore " + fOra.format(new Date(d.bgTempo));
        String fine = fOra.format(new Date(d.bgTempo + SCADENZA));
        if (bassa || moltoAlta) return (bassa ? "BASSA " : "ALTA ") + fOra.format(new Date(d.bgTempo)) + ", vale fino " + fine;
        return "ore " + fOra.format(new Date(d.bgTempo)) + ", vale fino alle " + fine;
    }

    final String targetTesto() {
        if (Double.isNaN(d.altro.target)) return "";
        return "Target " + Formati.valore(d.altro.target, d.mmol) + (temporaneo() ? " fino " + fOra.format(new Date(d.altro.targetA)) : "");
    }

    final boolean temporaneo() {
        return d.altro.targetA > adesso;
    }

    final String passiTesto() {
        return d.altro.passi < 0 ? "" : String.format(Locale.ITALY, "%,d passi", d.altro.passi);
    }

    // ---- parti comuni a tutti gli stili: stesso dato, stesso posto ----

    /** Ai lati e sotto l'ora: insulina a sinistra, basale a destra, poi target e passi. */
    void piede(Canvas c) {
        Dati.Altro x = d.altro;
        boolean basale = !Double.isNaN(x.basale), temporanea = basale && x.percento >= 0;
        String unita = basale ? Formati.numero(x.basale) : "–";
        lato(c, SINISTRA, 97, "IOB", iobTesto.replace(" U", ""), "SMB " + smbTesto.replace(" U", ""), iob, smb);
        lato(c, DESTRA, 94, "Basale", temporanea ? x.percento + "%" : unita, temporanea ? unita + " U/h" : basale ? "U/h" : "", testo, tenue);
        String s = targetTesto();
        if (!s.isEmpty()) {
            if (v.passiOrologio) {
                adatta(c, s, C, 442, 22, 166, b, temporaneo() ? evidenza : tenue);
                return;
            }
            float w = Math.min(276, misura(s, 27, b));
            if (temporaneo()) {
                riempi(evidenza);
                riquadro(c, C - w / 2 - 14, 382, C + w / 2 + 14, 416, 17);
            }
            adatta(c, s, C, 409, 27, 276, b, temporaneo() ? NERO : tenue);
        }
        if (!v.passiOrologio) adatta(c, passiTesto(), C, 443, 28, 158, b, testo);
    }

    private void lato(Canvas c, float x, float largo, String nome, String valore, String sotto, int colore, int coloreSotto) {
        adatta(c, nome, x, 303, 23, largo, a, tenue);
        adatta(c, valore, x, 333, 34, 94, b, colore);
        adatta(c, sotto, x, 359, 24, largo, a, coloreSotto);
    }

    /** Testata della pagina dei grafici: numero e, sotto, ora e scadenza. */
    final void testata(Canvas c, int colore, int coloreRiga) {
        glicemia(c, C, 78, 78, 240, colore);
        adatta(c, rigaBreve(), C, 107, 25, 350, a, vecchio ? attento : coloreRiga);
    }

    /** Il grafico alto: glicemia nei due terzi superiori, insulina e carboidrati sotto, stesso asse del tempo. */
    final void grafico(Canvas c, float x0, float x1, float alto, float basso) {
        float h = basso - alto;
        insulinici(c, Piano.dritto(x0, x1, basso - h * .3f, basso));
        glicemie(c, Piano.dritto(x0, x1, alto, basso - h * .36f), 5, sfondo);
    }

    final void insulinici(Canvas c, Piano q) {
        insulina(c, q, iob, NERO | (iob >> 16 & 255) / 3 << 16 | (iob >> 8 & 255) / 3 << 8 | (iob & 255) / 3, 3, sfondo);
        smb(c, q, smb, 5);
        segni(c, q, .42f, 23, testo, sfondo, false);
        segni(c, q, 1f, 23, GRANO, sfondo, true);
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
     * Linea della glicemia sulle righe delle soglie: un colore per fascia, uguale in tutti gli stili. Il colore cambia nel punto
     * esatto in cui attraversa la soglia. Seguono, a puntini, i 20 minuti previsti da AAPS.
     */
    final void glicemie(Canvas c, Piano q, float spessore, int sfondo) {
        if (!alone) {
            soglie(c, q);
            if (temporaneo()) {
                float v = quantaGlicemia(d.altro.target), da = quando(Math.max(inizio, d.altro.targetDa));
                for (float t = da; t < 1; t += .022f) {
                    parti(q, t, v);
                    vai(q, t, v, Math.min(1, t + .012f), v);
                    traccia(evidenza, 3, false);
                    c.drawPath(via, p);
                }
            }
        }
        for (int[] t : tratti(d.letture)) {
            for (int k = t[0]; k < t[1]; k++) pezzo(c, q, d.letture[k], d.letture[k + 1], spessore);
            if (t[0] == t[1]) punto(c, q, d.letture[t[0]], spessore * .8f);
        }
        if (vecchio) return;
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            long t = d.bgTempo + i * ANTICIPO / 4;
            double v = d.prevista(t);
            if (!Double.isNaN(v)) punto(c, q, new Dati.Punto(t, v), spessore * .55f);
        }
        riempi(sfondo);
        q.punto(quando(d.bgTempo), quantaGlicemia(d.bg));
        c.drawCircle(q.x, q.y, spessore * 1.5f + 1, p);
        punto(c, q, new Dati.Punto(d.bgTempo, d.bg), spessore * 1.15f);
    }

    private void punto(Canvas c, Piano q, Dati.Punto a, float raggio) {
        riempi(zona(a.u));
        q.punto(quando(a.t), quantaGlicemia(a.u));
        c.drawCircle(q.x, q.y, raggio, p);
    }

    private void pezzo(Canvas c, Piano q, Dati.Punto a, Dati.Punto b, float spessore) {
        // Frazioni del tratto in cui si attraversa una soglia, in ordine
        double prima = 0;
        double[] tagli = new double[4];
        for (int i = 0; i < 3; i++) tagli[i] = (soglie[b.u > a.u ? i : 2 - i] - a.u) / (b.u - a.u);
        tagli[3] = 1;
        for (double s : tagli) {
            if (!(s > prima && s <= 1)) continue;
            double u0 = a.u + (b.u - a.u) * prima, u1 = a.u + (b.u - a.u) * s;
            float t0 = quando(a.t + (long) ((b.t - a.t) * prima)), t1 = quando(a.t + (long) ((b.t - a.t) * s));
            parti(q, t0, quantaGlicemia(u0));
            vai(q, t0, quantaGlicemia(u0), t1, quantaGlicemia(u1));
            traccia(zona((u0 + u1) / 2), spessore, true);
            c.drawPath(via, p);
            prima = s;
        }
    }

    final void soglie(Canvas c, Piano q) {
        for (int i = 0; i < 3; i++) orizzonte(c, q, quantaGlicemia(soglie[i]), pallidi[i], 1.6f);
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

    /** Boli non SMB (rombo, "4+1,5") o carboidrati (disco, "45 g"), con la quantità accanto; i vicini condividono l'etichetta. */
    final void segni(Canvas c, Piano q, float v, float corpo, int colore, int sfondo, boolean carboidrati) {
        List<Dati.Punto> l = new ArrayList<>();
        if (carboidrati) for (Dati.Punto x : d.altro.carboidrati) l.add(x);
        else for (Dati.Bolo x : d.boli) if (!x.smb) l.add(new Dati.Punto(x.t, x.u));
        float lungo = q.lungo(v);
        int i = l.size() - 1;
        while (i >= 0) {
            Dati.Punto x = l.get(i--);
            if (!dentro(x.t)) continue;
            float destra = quando(x.t) * lungo, sinistra = destra;
            String s = Formati.numero(x.u);
            double somma = x.u;
            int quanti = 1;
            segno(c, q, x.t, v, colore, carboidrati);
            for (; i >= 0 && dentro(l.get(i).t); i--) {
                float k = quando(l.get(i).t) * lungo;
                if (sinistra - k > 70) break;
                sinistra = k;
                segno(c, q, l.get(i).t, v, colore, carboidrati);
                somma += l.get(i).u;
                s = Formati.dosi(s, l.get(i).u, somma, ++quanti);
            }
            if (carboidrati) s = Formati.numero(somma) + " g";
            float w = misura(s, corpo, b), da = destra + 13 + w > lungo ? sinistra - 13 - w : destra + 13;
            // Senza posto resta il solo segno: una dose coperta a metà si leggerebbe male.
            if (da < 0) continue;
            float t = (da + w / 2) / lungo;
            // In fondo agli anelli la scritta finirebbe sui testi al centro: resta il segno.
            if (Math.abs(q.gradi(t)) > 76) continue;
            q.punto(t, v);
            float cx = q.x, cy = q.y;
            c.save();
            c.rotate(q.gradi(t), cx, cy);
            riempi(sfondo);
            riquadro(c, cx - w / 2 - 3, cy - corpo * .44f, cx + w / 2 + 3, cy + corpo * .44f, 5);
            testo(c, s, cx, cy + corpo * .35f, corpo, b, colore, Paint.Align.CENTER);
            c.restore();
        }
    }

    private void segno(Canvas c, Piano q, long t, float v, int colore, boolean disco) {
        q.punto(quando(t), v);
        riempi(colore);
        if (disco) {
            c.drawCircle(q.x, q.y, 7.5f, p);
            return;
        }
        via.reset();
        via.moveTo(q.x, q.y - 9);
        via.lineTo(q.x + 8, q.y);
        via.lineTo(q.x, q.y + 9);
        via.lineTo(q.x - 8, q.y);
        via.close();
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

    /** Glicemia centrata in cx con la freccia a destra; se il dato è scaduto la barra. */
    final void glicemia(Canvas c, float cx, float base, float corpo, float largo, int colore) {
        if (d.mmol) { // la virgola scende sotto la riga
            corpo *= .88f;
            base -= corpo * .08f;
        }
        float w = misura(bgTesto, corpo, b), k = corpo / 100, coda = conFreccia() ? (frecciaDoppia() ? 78 : 56) * k : 0;
        if (cx == C) {
            // Le cifre in alto non devono uscire dal bordo tondo; la freccia, più bassa, può stare più in fuori.
            cx += coda * .2f;
            float su = C - base + corpo * .74f, posto = 2 * (float) Math.sqrt(Math.max(1, libero * libero - su * su));
            if (w + coda * .6f > posto) largo = Math.min(largo, posto * (w + coda) / (w + coda * .6f));
        }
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
