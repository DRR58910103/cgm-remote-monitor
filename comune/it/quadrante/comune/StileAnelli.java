package it.quadrante.comune;

import android.graphics.Canvas;

/** Tre archi: letture nelle soglie, IOB rispetto al fondo scala, ultimo SMB rispetto al più grande. */
final class StileAnelli extends Stile {

    StileAnelli(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
        colori(BIANCO, 0xFFBEBEC6, 0xFF3BDDE8, 0xFFFF6A9C, 0xFFD6F7A0, NERO);
    }

    @Override
    public String nome() {
        return "Anelli";
    }

    private static final float G = 104;

    /** Quota di letture in ogni zona, da sinistra: basse, nelle soglie, alte, molto alte. */
    private void letture(Canvas c, float raggio, float spessore) {
        int[] n = new int[4];
        int tutte = 0;
        for (Dati.Punto q : d.letture) {
            if (!dentro(q.t)) continue;
            n[v.soglie.fascia(q.u)]++;
            tutte++;
        }
        arco(c, raggio, -G, G, 0xFF1D2B0C, spessore, true);
        float g = -G;
        for (int i = 0; i < 4; i++) {
            if (n[i] == 0) continue;
            float a = g + 2 * G * n[i] / tutte;
            arco(c, raggio, g, a, fasce[i], spessore, false);
            g = a;
        }
    }

    private void livello(Canvas c, float raggio, double quanto, int colore, int spento) {
        arco(c, raggio, -G, G, spento, 14, true);
        if (quanto > 0) arco(c, raggio, -G, -G + 2 * G * (float) Math.min(1, quanto), colore, 14, true);
    }

    @Override
    void sguardo(Canvas c) {
        libero = 178;
        letture(c, 224, 14);
        double ultimo = 0;
        for (Dati.Bolo x : d.boli) if (x.smb && dentro(x.t)) ultimo = x.u;
        livello(c, 206, iobTesto.equals("–") ? 0 : d.iob[d.iob.length - 1].u / iobTetto, iob, 0xFF0B2A2D);
        livello(c, 188, smbMax == 0 ? 0 : ultimo / smbMax, smb, 0xFF33101C);
        glicemia(c, C, 160, 118, 270, colore(testo));
        adatta(c, riga(), C, 198, 30, 310, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 230, 26, 330, b, iob);
        adatta(c, previsione(), C, 261, 26, 330, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        libero = 214;
        letture(c, 225, 13);
        glicemia(c, C, 88, 72, 220, colore(testo));
        adatta(c, rigaBreve(), C, 116, 24, 330, a, vecchio ? attento : iob);
        grafico(c, 46, 420, 127, 271);
    }
}
