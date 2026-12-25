package it.quadrante.comune;

import android.graphics.Canvas;

/** Ispirato ai quadranti modulari di Apple: numeri tondi e schede scure arrotondate. */
final class StileVetro extends Stile {

    StileVetro(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
        colori(BIANCO, 0xFFB4B4BC, 0xFF64B5FF, 0xFFFF9F0A, 0xFF7DE8D0, 0xFF1C1C1E);
    }

    @Override
    public String nome() {
        return "Vetro";
    }

    private void schede(Canvas c) {
        riempi(sfondo);
        riquadro(c, 6, 282, 141, 378, 26);
        riquadro(c, 319, 282, 460, 378, 26);
    }

    @Override
    void sguardo(Canvas c) {
        schede(c);
        adatta(c, validita(), C, 51, 25, 220, a, iob);
        glicemia(c, C, 171, 150, 380, colore(testo));
        adatta(c, riga(), C, 212, 32, 400, a, vecchio ? attento : testo);
        adatta(c, previsione(), C, 252, 29, 400, b, tenue);
    }

    @Override
    void grafici(Canvas c) {
        schede(c);
        testata(c, colore(testo), testo);
        riempi(sfondo);
        riquadro(c, 8, 118, 458, 273, 30);
        grafico(c, 30, 436, 128, 265);
    }
}
