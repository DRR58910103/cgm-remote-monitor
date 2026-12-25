package it.quadrante.comune;

import android.graphics.Canvas;

/** Tubi al neon su una griglia in prospettiva. */
final class StileNeon extends Stile {

    private static final int CIANO = 0xFF27F5F0, MAGENTA = 0xFFFF3DDB, GRIGLIA = 0xFF3A1457, TENUE = 0xFFC9A7E8;

    StileNeon(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
    }

    @Override
    public String nome() {
        return "Neon";
    }

    @Override
    void corpo(Canvas c) {
        arco(c, 226, -128, 128, 0xFF4A0F44, 12, false);
        arco(c, 226, -128, 128, MAGENTA, 3, false);
        traccia(GRIGLIA, 1.5f, false);
        for (int i = -7; i <= 7; i++) c.drawLine(C + i * 22, 160, C + i * 36, 272, p);
        for (float y : new float[]{160, 172, 190, 214, 243, 272}) {
            float m = (float) Math.min(214, Math.sqrt(214 * 214 - (y - C) * (y - C)));
            c.drawLine(C - m, y, C + m, y, p);
        }
        adatta(c, validita(), C, 47, 20, 190, b, BIANCO);
        glicemia(c, C, 122, 96, 270, colore(BIANCO));
        adatta(c, riga(), C, 149, 23, 340, a, vecchio ? GIALLO : CIANO);
        Piano q = Piano.dritto(32, 434, 164, 226), s = Piano.dritto(32, 434, 232, 270);
        alone = true;
        glicemie(c, q, IN_SOGLIA, 13, NERO);
        alone = false;
        glicemie(c, q, IN_SOGLIA, 4.5f, NERO);
        smb(c, s, MAGENTA, 4);
        insulina(c, s, TENUE, 0, 3, NERO);
        boli(c, s, .5f, 18, BIANCO, NERO);
        lati(c, TENUE, CIANO, MAGENTA);
        adatta(c, previsione(), C, SOTTO, 20, 180, a, TENUE);
    }
}
