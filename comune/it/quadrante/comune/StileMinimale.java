package it.quadrante.comune;

import android.graphics.Canvas;

/** Solo l'essenziale: numero grande, linea sottile, nessuna cornice. */
final class StileMinimale extends Stile {

    StileMinimale(Caratteri f) {
        super(f, "jost-400", "jost-500");
        colori(0xFFE9E9EE, 0xFFA8A8B0, 0xFFE9E9EE, 0xFFA8A8B0, 0xFFE9E9EE, NERO);
    }

    @Override
    public String nome() {
        return "Minimale";
    }

    @Override
    void sguardo(Canvas c) {
        glicemia(c, C, 178, 182, 424, colore(BIANCO));
        adatta(c, riga(), C, 224, 34, 420, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 260, 28, 420, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        testata(c, colore(BIANCO), tenue);
        grafico(c, 22, 444, 122, 270);
    }
}
