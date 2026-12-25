package it.quadrante.comune;

import android.graphics.Canvas;

/** Ispirato ai quadranti modulari di Apple: numeri tondi, grafico largo in una scheda scura. */
final class StileVetro extends Stile {

    private static final int SCHEDA = 0xFF1C1C1E, TENUE = 0xFFAEAEB6, VERDE = 0xFF30D158, BLU = 0xFF64B5FF, ARANCIO = 0xFFFF9F0A;

    StileVetro(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
    }

    @Override
    public String nome() {
        return "Vetro";
    }

    @Override
    void corpo(Canvas c) {
        adatta(c, validita(), C, 42, 21, 200, a, BLU);
        glicemia(c, C, 122, 104, 300, colore(BIANCO));
        adatta(c, riga(), C, 150, 24, 330, a, vecchio ? GIALLO : BIANCO);
        riempi(SCHEDA);
        riquadro(c, 12, 160, 454, 272, 34);
        Piano alto = Piano.dritto(34, 432, 170, 222), basso = Piano.dritto(34, 432, 230, 264);
        soglie(c, alto, 0xFF3A3A3C);
        glicemie(c, alto, VERDE, 4.5f, SCHEDA);
        insulina(c, basso, BLU, 0xFF24405E, 3, SCHEDA);
        smb(c, basso, ARANCIO, 4);
        boli(c, basso, .5f, 19, BIANCO, SCHEDA);
        lati(c, TENUE, BLU, ARANCIO);
        adatta(c, previsione(), C, SOTTO, 21, 185, a, TENUE);
    }
}
