package it.quadrante.comune;

import android.graphics.Canvas;

/** Schermo a punti di ispirazione retrò: tutto, testi compresi, è fatto di punti accesi. */
final class StileMatrice extends Stile {

    StileMatrice() {
        super(null, null, null);
    }

    private static final String SEGNI = " 0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ+–±:,.…ÈÀ%/";
    /** 5 colonne per segno, bit 0 in alto. */
    private static final int[][] PUNTI = {
            {0, 0, 0, 0, 0}, {62, 65, 65, 65, 62}, {0, 66, 127, 64, 0}, {98, 81, 73, 73, 70}, {34, 65, 73, 73, 54},
            {24, 20, 18, 127, 16}, {39, 69, 69, 69, 57}, {60, 74, 73, 73, 48}, {1, 113, 9, 5, 3}, {54, 73, 73, 73, 54},
            {6, 73, 73, 41, 30}, {126, 9, 9, 9, 126}, {127, 73, 73, 73, 54}, {62, 65, 65, 65, 34}, {127, 65, 65, 65, 62},
            {127, 73, 73, 73, 65}, {127, 9, 9, 9, 1}, {62, 65, 73, 73, 58}, {127, 8, 8, 8, 127}, {0, 65, 127, 65, 0},
            {32, 64, 65, 63, 1}, {127, 8, 20, 34, 65}, {127, 64, 64, 64, 64}, {127, 2, 12, 2, 127}, {127, 4, 8, 16, 127},
            {62, 65, 65, 65, 62}, {127, 9, 9, 9, 6}, {62, 65, 81, 33, 94}, {127, 9, 25, 41, 70}, {38, 73, 73, 73, 50},
            {1, 1, 127, 1, 1}, {63, 64, 64, 64, 63}, {31, 32, 64, 32, 31}, {63, 64, 56, 64, 63}, {99, 20, 8, 20, 99},
            {7, 8, 112, 8, 7}, {97, 81, 73, 69, 67}, {8, 8, 62, 8, 8}, {8, 8, 8, 8, 8}, {68, 68, 95, 68, 68},
            {0, 0, 54, 0, 0}, {0, 80, 48, 0, 0}, {0, 96, 96, 0, 0}, {64, 0, 64, 0, 64}, {127, 73, 73, 73, 65}, {126, 9, 9, 9, 126},
            {35, 19, 8, 100, 98}, {32, 16, 8, 4, 2}};
    private static final int SPENTO = 0xFF20201D, ACCESO = 0xFFFFF6DC, TENUE = 0xFFB9B29C;
    private static final int IOB = 0xFF4DB7FF, SMB = 0xFFFF7A3D;
    /** Passo della griglia dei grafici e delle cifre grandi. */
    private static final float G = 7;

    @Override
    public String nome() {
        return "Matrice";
    }

    private int numero() {
        return vecchio ? 0xFF8E897A : colore(ACCESO);
    }

    @Override
    void sguardo(Canvas c) {
        glicemia(c, numero(), 38, frecciaDoppia() && !vecchio ? 6.6f : 7.4f);
        scritta(c, riga(), C, 157, 3.4f, vecchio ? 0xFFFFC23D : numero());
        scritta(c, validita(), C, 197, 3.4f, IOB);
        scritta(c, previsione(), C, 237, 3, TENUE);
    }

    @Override
    void grafici(Canvas c) {
        glicemia(c, numero(), 24, 4);
        scritta(c, rigaBreve().replace(" alle", ""), C, 90, 3, vecchio ? 0xFFFFC23D : IOB);
        grafici(c, 57, C - 57 * G / 2, 122, 236);
    }

    @Override
    void piede(Canvas c) {
        Dati.Altro x = d.altro;
        boolean basale = !Double.isNaN(x.basale), temporanea = basale && x.percento >= 0;
        String unita = basale ? Formati.numero(x.basale) : "–";
        scritta(c, "IOB", SINISTRA - 2, 288, 2.8f, TENUE);
        scritta(c, iobTesto.replace(" U", ""), SINISTRA, 316, 3.8f, IOB);
        scritta(c, "SMB " + smbTesto.replace(" U", ""), SINISTRA + 2, 352, 2.3f, SMB);
        scritta(c, "BASALE", DESTRA + 2, 288, 2.6f, TENUE);
        scritta(c, temporanea ? x.percento + "%" : unita, DESTRA, 316, 3.8f, ACCESO);
        scritta(c, temporanea ? unita + " U/H" : basale ? "U/H" : "", DESTRA, 352, 2.3f, TENUE);
        if (v.passiOrologio) {
            scritta(c, targetTesto().replace("Target", "T"), C, 420, 2.4f, temporaneo() ? 0xFF7ED957 : TENUE);
            return;
        }
        scritta(c, targetTesto().replace("Target", "T"), C, 387, 3.2f, temporaneo() ? 0xFF7ED957 : TENUE);
        scritta(c, passiTesto(), C, 422, 3, ACCESO);
    }

    private void glicemia(Canvas c, int colore, float y, float g) {
        int lettere = bgTesto.length(), celle = 0;
        for (int i = 0; i < lettere; i++) celle += largo(bgTesto.charAt(i)) + 1;
        float coda = conFreccia() ? 9.7f * g : 0;
        float x = C - ((celle - 1) * 2 * g + coda * .7f) / 2, x0 = x;
        for (int i = 0; i < lettere; i++) {
            int[] s = segno(bgTesto.charAt(i));
            int da = largo(bgTesto.charAt(i)) == 5 ? 0 : 1;
            riempi(colore);
            for (int k = 0; k < largo(bgTesto.charAt(i)) * 2; k++)
                for (int j = 0; j < 14; j++)
                    if ((s[da + k / 2] >> (j / 2) & 1) == 1) c.drawCircle(x + k * g + g / 2, y + j * g + g / 2, g * .43f, p);
            x += (largo(bgTesto.charAt(i)) + 1) * 2 * g;
        }
        if (vecchio && !assente) {
            traccia(0xFFFFC23D, 4, false);
            c.drawLine(x0 - 8, y + 7 * g, x - 2 * g + 8, y + 7 * g, p);
        }
        if (conFreccia()) {
            float cx = x - 2 * g + 6 * g;
            freccia(c, cx, y + 7 * g, 2.4f * g, .95f * g, colore);
            if (frecciaDoppia()) freccia(c, cx + 3.2f * g, y + 7 * g, 2.4f * g, .95f * g, colore);
        }
    }

    /** In alto la glicemia, una colonna per intervallo, poi gli SMB; i puntini oltre l'ultima lettura sono la previsione. */
    private void grafici(Canvas c, int n, float x0, float y0, float y1) {
        int alti = Math.round((y1 - y0 - 4) / G), bassi = 5;
        double[] smb = smbColonne(n);
        double max = 0;
        for (double v : smb) max = Math.max(max, v);
        for (int i = 0; i < n; i++) {
            long t = inizio + (fine - inizio) * (2 * i + 1) / (2 * n);
            boolean futuro = t > adesso && !vecchio;
            double v = futuro ? d.prevista(t) : vicino(d.letture, t);
            int riga = Double.isNaN(v) ? -1 : Math.min(alti - 1, (int) (quantaGlicemia(v) * alti));
            for (int j = 0; j < alti; j++) {
                boolean acceso = futuro ? j == riga : j <= riga;
                int riposo = SPENTO;
                for (int s = 0; s < 3; s++) if (j == (int) (quantaGlicemia(soglie[s]) * alti)) riposo = pallidi[s];
                if (temporaneo() && i % 2 == 0 && t > d.altro.targetDa && j == (int) (quantaGlicemia(d.altro.target) * alti)) riposo = ACCESO;
                punto(c, x0 + i * G, y0 + (alti - 1 - j) * G, acceso ? zona(v) : riposo);
            }
            int h = smb[i] > 0 ? (int) Math.max(1, Math.round(smb[i] / max * bassi)) : 0;
            for (int j = 0; j < bassi; j++) punto(c, x0 + i * G, y1 + (bassi - 1 - j) * G, j < h ? SMB : SPENTO);
        }
        for (Dati.Punto k : d.altro.carboidrati) // carboidrati: colonna color grano
            if (dentro(k.t))
                for (int j = 0; j < bassi; j++) punto(c, x0 + Math.min(n - 1, (int) (quando(k.t) * n)) * G, y1 + j * G, 0xFFF0CFA0);
        for (Dati.Bolo b : d.boli) // boli non SMB: colonna bianca
            if (!b.smb && dentro(b.t))
                for (int j = 0; j < bassi; j++) punto(c, x0 + Math.min(n - 1, (int) (quando(b.t) * n)) * G, y1 + j * G, ACCESO);
    }

    private void punto(Canvas c, float x, float y, int colore) {
        riempi(colore);
        c.drawCircle(x + G / 2, y + G / 2, 2.7f, p);
    }

    private static int[] segno(char s) {
        int i = SEGNI.indexOf(Character.toUpperCase(s));
        return PUNTI[Math.max(0, i)];
    }

    private static int largo(char s) {
        return s == ':' || s == ',' || s == '.' ? 3 : s == ' ' ? 3 : 5;
    }

    private static float larghezza(String s, float g) {
        float w = -g;
        for (int i = 0; i < s.length(); i++) w += (largo(s.charAt(i)) + 1) * g;
        return w;
    }

    /** Testo a punti centrato in x, con il bordo superiore in y. */
    private void scritta(Canvas c, String s, float x, float y, float g, int colore) {
        s = s.replaceAll(" +", " ");
        if (s.isEmpty()) return;
        float w = larghezza(s, g), massimo = 2 * (float) Math.sqrt(222 * 222 - Math.pow(Math.max(Math.abs(y - C), Math.abs(y + 7 * g - C)), 2));
        if (w > massimo) {
            g *= massimo / w;
            w = massimo;
        }
        x -= w / 2;
        riempi(colore);
        for (int i = 0; i < s.length(); i++) {
            int[] q = segno(s.charAt(i));
            int n = largo(s.charAt(i)), da = n == 5 ? 0 : 1;
            for (int k = 0; k < n; k++)
                for (int j = 0; j < 7; j++)
                    if ((q[da + k] >> j & 1) == 1) c.drawCircle(x + (k + .5f) * g, y + (j + .5f) * g, g * .5f, p);
            x += (n + 1) * g;
        }
    }
}
