package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Cruscotto: la lancetta segna la glicemia su una scala da 40 a 300, il pallino la previsione. */
final class StileStrumento extends Stile {

    StileStrumento(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        colori(BIANCO, 0xFFB2B7C4, 0xFF6BB8FF, 0xFFFF9C52, 0xFFBFE0FF, NERO);
    }

    @Override
    public String nome() {
        return "Strumento";
    }

    private static final float G = 104;

    private static float posto(double v) {
        return (float) Math.max(0, Math.min(1, (v - 40) / 260));
    }

    private void scala(Canvas c, float spessore, float lancetta) {
        double[] s = {40, soglie[0], soglie[1], soglie[2], 300};
        for (int i = 0; i < 4; i++) arco(c, 230 - spessore / 2, -G + 2 * G * posto(s[i]), -G + 2 * G * posto(s[i + 1]), fasce[i], spessore, false);
        Piano q = Piano.anello(-G, G, 230 - lancetta, 232);
        if (!Double.isNaN(prevista)) {
            q.punto(posto(prevista), .5f);
            riempi(NERO);
            c.drawCircle(q.x, q.y, 9, p);
            riempi(BIANCO);
            c.drawCircle(q.x, q.y, 5.5f, p);
        }
        if (vecchio) return;
        traccia(NERO, 15, true);
        asta(c, q, posto(d.bg), .05f, .95f);
        traccia(BIANCO, 7, true);
        asta(c, q, posto(d.bg), .05f, .95f);
    }

    @Override
    void sguardo(Canvas c) {
        libero = 168;
        scala(c, 20, 40);
        Piano q = Piano.anello(-G, G, 184, 184);
        for (int v : new int[]{70, 140, 180, 250}) {
            q.punto(posto(v), 0);
            testo(c, Formati.valore(v, d.mmol), q.x, q.y + 8, 22, a, tenue, Paint.Align.CENTER);
        }
        glicemia(c, C, 166, 108, 256, colore(testo));
        adatta(c, riga(), C, 201, 28, 300, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 232, 26, 330, b, iob);
        adatta(c, previsione(), C, 262, 26, 330, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        libero = 206;
        scala(c, 9, 24);
        glicemia(c, C, 95, 66, 230, colore(testo));
        adatta(c, rigaBreve(), C, 123, 24, 350, a, vecchio ? attento : iob);
        grafico(c, 42, 424, 134, 271);
    }
}
