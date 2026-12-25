package it.quadrante.comune;

import android.graphics.Canvas;

/** Il numero più grande possibile e una linea sottile: si legge con un'occhiata a braccio teso. */
final class StileMinimale extends Stile {

    private static final int TENUE = 0xFF9A9AA2, CHIARO = 0xFFE9E9EE;

    StileMinimale(Caratteri f) {
        super(f, "jost-400", "jost-500");
    }

    @Override
    public String nome() {
        return "Minimale";
    }

    @Override
    void corpo(Canvas c) {
        glicemie(c, Piano.dritto(132, 334, 30, 64), IN_SOGLIA, 4, NERO);
        glicemia(c, C, 190, 162, 400, colore(BIANCO));
        adatta(c, riga(), C, 226, 27, 420, a, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), C, 257, 24, 420, a, TENUE);
        lati(c, TENUE, CHIARO, CHIARO);
        smb(c, Piano.dritto(150, 316, 418, 440), TENUE, 3);
    }
}
