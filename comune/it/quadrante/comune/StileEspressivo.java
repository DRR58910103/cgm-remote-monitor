package it.quadrante.comune;

import android.graphics.Canvas;

/** Forme morbide e colori tonali. La forma della glicemia cambia con lo stato, non solo il colore. */
final class StileEspressivo extends Stile {

    StileEspressivo(Caratteri f) {
        super(f, "bricolage-500", "bricolage-800");
        colori(0xFFF1EAFF, 0xFFC9BCEB, 0xFFB9A8FF, 0xFFFFA567, 0xFFFFC7E3, 0xFF241F38);
    }

    @Override
    public String nome() {
        return "Espressivo";
    }

    private int scritto() {
        return vecchio ? 0xFFD9D5E0 : fuori() ? mischia(colore(0), NERO, .76f) : 0xFF00382C;
    }

    private void forma(Canvas c, float y, float largo, float alto) {
        c.save();
        c.translate(C, y);
        c.scale(largo, alto);
        int lobi = vecchio ? 0 : bassa || alta ? 13 : 18;
        float onda = vecchio ? 0 : bassa || alta ? 7 : 4;
        via.reset();
        for (int i = 0; i < 360; i++) {
            double g = Math.toRadians(i), k = 100 - onda + onda * Math.cos(lobi * g);
            if (i == 0) via.moveTo((float) (k * Math.sin(g)), -(float) (k * Math.cos(g)));
            else via.lineTo((float) (k * Math.sin(g)), -(float) (k * Math.cos(g)));
        }
        via.close();
        riempi(vecchio ? 0xFF4A4752 : fuori() ? mischia(colore(0), BIANCO, .5f) : 0xFFB4EBD9);
        c.drawPath(via, p);
        c.restore();
    }

    @Override
    void sguardo(Canvas c) {
        forma(c, 112, 2.02f, 1.02f);
        glicemia(c, C, 142, 142, 330, scritto());
        adatta(c, riga(), C, 182, 30, 256, a, scritto());
        adatta(c, validita(), C, 241, 26, 420, b, testo);
        adatta(c, previsione(), C, 269, 25, 420, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        forma(c, 51, 1.28f, .43f);
        glicemia(c, C, 77, 74, 210, scritto());
        adatta(c, rigaBreve(), C, 118, 25, 366, a, vecchio ? attento : testo);
        riempi(sfondo);
        riquadro(c, 6, 128, 460, 273, 34);
        grafico(c, 30, 436, 137, 265);
    }
}
