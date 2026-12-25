package it.quadrante.comune;

import android.graphics.Canvas;

/** Tubi al neon; nella pagina dei grafici una griglia in prospettiva. */
final class StileNeon extends Stile {

    StileNeon(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        colori(BIANCO, 0xFFD2B4EE, 0xFFB79BFF, 0xFFFF5CE1, 0xFFFFB5F2, NERO);
    }

    @Override
    public String nome() {
        return "Neon";
    }

    private void tubo(Canvas c) {
        libero = 214;
        arco(c, 226, -104, 104, 0xFF4A0F44, 13, false);
        arco(c, 226, -104, 104, 0xFFFF3DDB, 4, false);
    }

    @Override
    void sguardo(Canvas c) {
        tubo(c);
        adatta(c, validita(), C, 54, 25, 220, b, testo);
        glicemia(c, C, 170, 142, 350, colore(testo));
        adatta(c, riga(), C, 211, 31, 400, a, vecchio ? attento : evidenza);
        adatta(c, previsione(), C, 250, 28, 400, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        tubo(c);
        traccia(0xFF3A1457, 1.5f, false);
        for (int i = -7; i <= 7; i++) c.drawLine(C + i * 19, 122, C + i * 32, 273, p);
        for (float y : new float[]{122, 136, 158, 188, 226, 273}) {
            float m = (float) Math.min(212, Math.sqrt(212 * 212 - (y - C) * (y - C)));
            c.drawLine(C - m, y, C + m, y, p);
        }
        glicemia(c, C, 84, 74, 230, colore(testo));
        adatta(c, rigaBreve(), C, 113, 24, 340, a, vecchio ? attento : evidenza);
        alone = true;
        glicemie(c, Piano.dritto(36, 430, 126, 219), 14, sfondo);
        alone = false;
        grafico(c, 36, 430, 126, 271);
    }
}
