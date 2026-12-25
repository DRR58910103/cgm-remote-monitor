package it.quadrante.comune;

import android.graphics.Canvas;

/** Due scale sul bordo: a sinistra la glicemia, a destra la previsione, con un indice sul valore. */
final class StileInfografico extends Stile {

    StileInfografico(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
        colori(BIANCO, 0xFFBDC0C9, 0xFF4FC3FF, 0xFFFF9F43, 0xFFCFE6FF, NERO);
    }

    @Override
    public String nome() {
        return "Infografico";
    }

    @Override
    void sguardo(Canvas c) {
        libero = 206;
        scala(c, -104, -8, vecchio ? Double.NaN : d.bg, 16);
        scala(c, 8, 104, prevista, 16);
        glicemia(c, C, 158, 134, 310, colore(testo));
        adatta(c, riga(), C, 196, 31, 350, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 229, 27, 370, b, evidenza);
        adatta(c, previsione(), C, 261, 27, 370, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        libero = 206;
        scala(c, -104, -8, vecchio ? Double.NaN : d.bg, 9);
        scala(c, 8, 104, prevista, 9);
        glicemia(c, C, 94, 66, 230, colore(testo));
        adatta(c, rigaBreve(), C, 122, 24, 350, a, vecchio ? attento : evidenza);
        grafico(c, 38, 428, 133, 271);
    }

    /** Scala da 40 a 300 con le quattro zone e un indice sul valore. */
    private void scala(Canvas c, float da, float a, double v, float spessore) {
        double[] s = {40, soglie[0], soglie[1], soglie[2], 300};
        float g = (a - da) / 260;
        for (int i = 0; i < 4; i++) arco(c, 221, da + (float) (s[i] - 40) * g, da + (float) (s[i + 1] - 40) * g, fasce[i], spessore, false);
        if (Double.isNaN(v)) return;
        Piano q = Piano.anello(da, a, 221, 221);
        q.punto((float) Math.max(0, Math.min(1, (v - 40) / 260)), 0);
        riempi(NERO);
        c.drawCircle(q.x, q.y, 14, p);
        riempi(BIANCO);
        c.drawCircle(q.x, q.y, 10, p);
    }
}
