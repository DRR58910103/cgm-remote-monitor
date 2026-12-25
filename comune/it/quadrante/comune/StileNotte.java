package it.quadrante.comune;

import android.graphics.Canvas;

/** Pochi pixel accesi e colori caldi e scuri: disturba meno al buio e fa consumare meno lo schermo. */
final class StileNotte extends Stile {

    private static final int BRACE = 0xFFB5563A, SPENTO = 0xFF7A4435;

    StileNotte(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
    }

    @Override
    public String nome() {
        return "Notte";
    }

    @Override
    void corpo(Canvas c) {
        glicemia(c, C, 132, 124, 340, stato(BRACE, 0xFFE0372B, 0xFFC29A12, 0xFF8E6AC4, 0xFF6E6E73));
        adatta(c, riga(), C, 168, 25, 380, a, BRACE);
        adatta(c, validita(), C, 197, 23, 400, a, BRACE);
        glicemie(c, Piano.dritto(24, 442, 210, 262), SPENTO, 3, NERO);
        lati(c, SPENTO, BRACE, BRACE);
        adatta(c, previsione(), C, SOTTO, 20, 185, a, SPENTO);
    }
}
