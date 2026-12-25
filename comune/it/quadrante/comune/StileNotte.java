package it.quadrante.comune;

import android.graphics.Canvas;

/** Pochi pixel accesi e colori caldi e scuri: disturba meno al buio e fa consumare meno lo schermo. */
final class StileNotte extends Stile {

    StileNotte(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
        colori(0xFFC0603F, 0xFF8F5442, 0xFFC0603F, 0xFF9A5A3A, 0xFFB5563A, NERO);
        attento = 0xFFB58F14;
    }

    /** Di notte anche i colori scelti si abbassano. */
    @Override
    int tono(int colore) {
        return mischia(colore, 0xFF3A2A24, .36f);
    }

    @Override
    public String nome() {
        return "Notte";
    }

    private int numero() {
        return vecchio ? 0xFF6E6E73 : colore(testo);
    }

    @Override
    void sguardo(Canvas c) {
        glicemia(c, C, 164, 160, 390, numero());
        adatta(c, riga(), C, 210, 31, 420, a, testo);
        adatta(c, validita(), C, 249, 27, 420, a, testo);
    }

    @Override
    void grafici(Canvas c) {
        testata(c, numero(), testo);
        grafico(c, 24, 442, 122, 270);
    }
}
