package it.quadrante.comune;

import android.graphics.Canvas;

/** Schermo a punti di ispirazione retrò: tutto, testi compresi, è fatto di punti accesi. */
final class StileMatrice extends Stile {

    private static final String SEGNI = " 0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ+–±:,.…ÈÀ";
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
            {0, 0, 54, 0, 0}, {0, 80, 48, 0, 0}, {0, 96, 96, 0, 0}, {64, 0, 64, 0, 64}, {127, 73, 73, 73, 65}, {126, 9, 9, 9, 126}};
    private static final int SPENTO = 0xFF20201D, ACCESO = 0xFFFFF6DC, TENUE = 0xFFB9B29C;
    private static final int IOB = 0xFF4DB7FF, SMB = 0xFFFF7A3D;
    /** Passo della griglia dei grafici e delle cifre grandi. */
    private static final float G = 7;

    @Override
    public String nome() {
        return "Matrice";
    }

    @Override
    public float[] pulsanti() {
        return new float[]{96, 84, 370, 84};
    }

    @Override
    void corpo(Canvas c) {
        scritta(c, dataTesto, C, 30, 3, TENUE);
        scritta(c, oraTesto, C, 62, 5.4f, ACCESO);

        int colore = stato(ACCESO, 0xFFFF6B6B, 0xFFFFC23D, 0xFF8E897A);
        glicemia(c, colore, 117);
        scritta(c, riga(), C, 219, 3, vecchio && !assente ? 0xFFFFC23D : colore);

        scritta(c, "IOB " + iobTesto, C - 98, 252, 3, ACCESO);
        scritta(c, "SMB " + smbTesto, C + 98, 252, 3, ACCESO);
        riempi(IOB);
        c.drawRect(C - 172, 277, C - 24, 280, p);
        riempi(SMB);
        c.drawRect(C + 24, 277, C + 172, 280, p);
        grafici(c, 44, C - 154, 287, 361);
        scritta(c, ore + (ore == 1 ? " ORA" : " ORE"), C, 407, 3, TENUE);

        float[] q = pulsanti();
        traccia(0xFF6D6859, 2, false);
        c.drawCircle(q[0], q[1], 21, p);
        c.drawCircle(q[2], q[3], 21, p);
        disegno(c, q[0], q[1], new int[]{0x7F, 0x55, 0x45, 0x55, 0x45, 0x55, 0x7F}, 3.2f);
        disegno(c, q[2], q[3], new int[]{0x20, 0x24, 0x12, 0x0E, 0x3D, 0x45, 0x04}, 3.2f);
    }

    @Override
    void corpoPolso(Canvas c) {
        int colore = stato(ACCESO, 0xFFFF6B6B, 0xFFFFC23D, 0xFF8E897A);
        glicemia(c, colore, 38);
        scritta(c, rigaPolso(), C, 135, 3, vecchio ? 0xFFFFC23D : colore);
        scritta(c, validita(), C, 163, 3, IOB);
        scritta(c, "IOB " + iobTesto, 88, 204, 2.4f, ACCESO);
        scritta(c, "SMB " + smbTesto, 88, 244, 2.4f, 0xFFFFA678);
        grafici(c, 39, 166, 194, 240);
    }

    private void glicemia(Canvas c, int colore, float y) {
        int lettere = bgTesto.length(), celle = 0;
        for (int i = 0; i < lettere; i++) celle += largo(bgTesto.charAt(i)) + 1;
        float g = d.mmol && !assente && lettere > 3 ? 5.6f : 6.4f;
        float coda = conFreccia() ? 62 : 0;
        float x = C - ((celle - 1) * 2 * g + coda) / 2, x0 = x;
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
            float cx = x - 2 * g + 38;
            freccia(c, cx, y + 7 * g, 15, 6, colore);
            if (frecciaDoppia()) freccia(c, cx + 20, y + 7 * g, 15, 6, colore);
        }
    }

    private void grafici(Canvas c, int n, float x0, float y0, float y1) {
        int alti = Math.round((y1 - y0 - 11) / G), bassi = alti > 7 ? 5 : 4;
        double[] smb = smbColonne(n);
        double max = 0;
        for (double v : smb) max = Math.max(max, v);
        int zero = (int) Math.round(-iobFondo / (iobTetto - iobFondo) * alti);
        for (int i = 0; i < n; i++) {
            double u = iobA(inizio + (adesso - inizio) * (2 * i + 1) / (2 * n));
            int livello = Double.isNaN(u) ? zero : (int) Math.round((u - iobFondo) / (iobTetto - iobFondo) * alti);
            for (int j = 0; j < alti; j++) {
                boolean acceso = j >= Math.min(zero, livello) && j < Math.max(zero, livello);
                punto(c, x0 + i * G, y0 + (alti - 1 - j) * G, acceso ? IOB : SPENTO);
            }
            int h = smb[i] > 0 ? (int) Math.max(1, Math.round(smb[i] / max * bassi)) : 0;
            for (int j = 0; j < bassi; j++) punto(c, x0 + i * G, y1 + (bassi - 1 - j) * G, j < h ? SMB : SPENTO);
        }
        // Boli non SMB: colonna bianca con la dose; quelli vicini condividono una somma, "2+8".
        int i = d.boli.length - 1;
        while (i >= 0) {
            Dati.Bolo b = d.boli[i--];
            if (b.smb || !dentro(b.t)) continue;
            int destra = colonna(c, b, n, x0, y0, alti), sinistra = destra;
            String s = Formati.numero(b.u);
            double somma = b.u;
            int quanti = 1;
            for (; i >= 0 && dentro(d.boli[i].t); i--) {
                if (d.boli[i].smb) continue;
                int k = (int) Math.min(n - 1, (d.boli[i].t - inizio) * n / (adesso - inizio));
                if (sinistra - k > 11) break;
                sinistra = colonna(c, d.boli[i], n, x0, y0, alti);
                somma += d.boli[i].u;
                s = Formati.dosi(s, d.boli[i].u, somma, ++quanti);
            }
            float w = larghezza(s, 2.7f), x = x0 + sinistra * G - 6 - w;
            if (x < x0) x = x0 + destra * G + G + 6;
            riempi(NERO);
            c.drawRect(x - 3, y0 - 2, x + w + 2, y0 + 23, p);
            scritta(c, s, x + w / 2, y0 + 1, 2.7f, ACCESO);
        }
    }

    private int colonna(Canvas c, Dati.Bolo b, int n, float x0, float y0, int alti) {
        int k = (int) Math.min(n - 1, (b.t - inizio) * n / (adesso - inizio));
        for (int j = 0; j < alti; j++) punto(c, x0 + k * G, y0 + j * G, ACCESO);
        return k;
    }

    private void punto(Canvas c, float x, float y, int colore) {
        riempi(colore);
        c.drawCircle(x + G / 2, y + G / 2, 2.7f, p);
    }

    private void disegno(Canvas c, float x, float y, int[] colonne, float g) {
        riempi(ACCESO);
        for (int i = 0; i < 7; i++)
            for (int j = 0; j < 7; j++)
                if ((colonne[i] >> j & 1) == 1) c.drawCircle(x + (i - 3) * g, y + (j - 3) * g, g * .46f, p);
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
