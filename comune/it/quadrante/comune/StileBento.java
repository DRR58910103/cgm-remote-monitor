package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Path;

/** Riquadri affiancati, uno per informazione, tagliati dal bordo tondo dello schermo. */
final class StileBento extends Stile {

    private final Path tondo = new Path();

    StileBento(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        colori(BIANCO, 0xFFC6CBD4, 0xFF8FC4FF, 0xFFFFAE78, 0xFFB7F0C2, 0xFF23262B);
        tondo.addCircle(C, C, 232, Path.Direction.CW);
    }

    @Override
    public String nome() {
        return "Bento";
    }

    private int scritto() {
        return vecchio ? 0xFFE3E5EA : 0xFF10151B;
    }

    private void riquadri(Canvas c, float primo, boolean due) {
        c.save();
        c.clipPath(tondo);
        riempi(vecchio ? 0xFF41454D : fuori() ? mischia(colore(0), BIANCO, .25f) : 0xFFBFE5C6);
        riquadro(c, 0, 0, 466, primo, 16);
        riempi(sfondo);
        riquadro(c, 0, primo + 6, due ? 230 : 466, 272, 16);
        if (due) riquadro(c, 236, primo + 6, 466, 272, 16);
        riempi(0xFF17365F);
        riquadro(c, 0, 278, 142, 378, 16);
        riempi(0xFF3A3324);
        riquadro(c, 318, 278, 466, 378, 16);
        c.restore();
    }

    @Override
    void sguardo(Canvas c) {
        riquadri(c, 194, true);
        glicemia(c, C, 136, 148, 350, scritto());
        adatta(c, riga(), C, 180, 31, 410, a, scritto());
        String v = validita(), q = previsione();
        int k = v.lastIndexOf(' '), j = q.indexOf(" alle");
        adatta(c, vecchio ? v : v.substring(0, k), 128, 228, 24, 180, a, tenue);
        if (!vecchio) adatta(c, v.substring(k + 1), 128, 261, 34, 180, b, testo);
        if (j < 0) return;
        adatta(c, "prevista" + q.substring(j), 338, 228, 24, 190, a, tenue);
        adatta(c, q.substring(9, j), 338, 261, 34, 180, b, testo);
    }

    @Override
    void grafici(Canvas c) {
        riquadri(c, 114, false);
        glicemia(c, C, 74, 76, 230, scritto());
        adatta(c, rigaBreve(), C, 104, 25, 366, a, scritto());
        grafico(c, 24, 442, 129, 266);
    }
}
