package it.quadrante.comune;

import android.graphics.Canvas;

/** Forme morbide e colori tonali. La forma della glicemia cambia con lo stato, non solo il colore. */
final class StileEspressivo extends Stile {

    private static final int LILLA = 0xFFCDBEF5, CHIARO = 0xFFF1EAFF, PESCA = 0xFFFF9A55;

    StileEspressivo(Caratteri f) {
        super(f, "bricolage-500", "bricolage-800");
    }

    @Override
    public String nome() {
        return "Espressivo";
    }

    @Override
    void corpo(Canvas c) {
        int fondo = stato(0xFFD3C2FF, 0xFFFFB3AB, 0xFFFFE07A, 0xFF4A4752), scritto = stato(0xFF24104F, 0xFF5C0008, 0xFF3D2F00, 0xFFD9D5E0);
        c.save();
        c.translate(C, 88);
        c.scale(1.62f, .76f);
        int lobi = vecchio ? 0 : bassa || alta ? 13 : 18;
        float onda = vecchio ? 0 : bassa || alta ? 7 : 4;
        via.reset();
        for (int i = 0; i < 360; i++) {
            double g = Math.toRadians(i), k = 106 - onda + onda * Math.cos(lobi * g);
            float x = (float) (k * Math.sin(g)), y = -(float) (k * Math.cos(g));
            if (i == 0) via.moveTo(x, y);
            else via.lineTo(x, y);
        }
        via.close();
        riempi(fondo);
        c.drawPath(via, p);
        c.restore();
        glicemia(c, C, 104, 98, 260, scritto);
        adatta(c, riga(), C, 136, 23, 220, a, scritto);

        riempi(0xFF241F38);
        riquadro(c, 6, 196, 460, 272, 34);
        Piano q = Piano.dritto(38, 428, 202, 243);
        soglie(c, q, 0xFF453D66);
        glicemie(c, q, LILLA, 5.5f, 0xFF241F38);
        smb(c, Piano.dritto(38, 428, 248, 268), PESCA, 5);
        boli(c, Piano.dritto(38, 428, 248, 268), .5f, 19, BIANCO, 0xFF241F38);
        riempi(0xFF2A2440);
        riquadro(c, 38, 290, 136, 376, 30);
        riempi(0xFF3B2516);
        riquadro(c, 330, 290, 428, 376, 30);
        lato(c, SINISTRA, "IOB", iobTesto, "unità", LILLA, CHIARO);
        lato(c, DESTRA, "SMB", smbTesto, smbOra, 0xFFFFC9A3, 0xFFFFEBDD);
        adatta(c, validita(), C, 189, 21, 360, b, CHIARO);
        adatta(c, previsione(), C, SOTTO, 20, 180, a, LILLA);
    }
}
