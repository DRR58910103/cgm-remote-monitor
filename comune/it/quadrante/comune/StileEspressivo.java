package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** Forme morbide e colori tonali. La forma della glicemia cambia con lo stato, non solo il colore. */
final class StileEspressivo extends Stile {

    private final Typeface a, b;

    StileEspressivo(Caratteri f) {
        a = f.apri("bricolage-500.ttf");
        b = f.apri("bricolage-800.ttf");
    }

    @Override
    public String nome() {
        return "Espressivo";
    }

    @Override
    public float[] pulsanti() {
        return new float[]{62, 180, 404, 180};
    }

    private void colonne(Canvas c, float x0, float x1, float alto, float basso, int n) {
        float passo = (x1 - x0) / n, zero = y(0, alto, basso);
        riempi(0xFF7457D6);
        for (int i = 0; i < n; i++) {
            double u = iobA(inizio + (adesso - inizio) * (2 * i + 1) / (2 * n));
            if (Double.isNaN(u)) continue;
            float x = x0 + passo * i + 1, y = y(u, alto, basso);
            if (Math.abs(y - zero) < 3) y = zero - 3;
            riquadro(c, x, Math.min(y, zero), x + passo - 3, Math.max(y, zero), 3);
        }
    }

    @Override
    void corpo(Canvas c) {
        int fondo = stato(0xFFD3C2FF, 0xFFFFB3AB, 0xFFFFD27A, 0xFF4A4752);
        int scritto = stato(0xFF24104F, 0xFF5C0008, 0xFF442B00, 0xFFD9D5E0);
        testo(c, oraTesto, C, 57, 46, b, 0xFFF1EAFF, Paint.Align.CENTER);

        // 12 lobi morbidi in intervallo, 9 punte più marcate fuori, cerchio liscio se il dato è scaduto.
        forma(c, C, 181, 111, vecchio ? 0 : bassa || alta ? 9 : 12, vecchio ? 0 : bassa || alta ? 10 : 5.5f);
        riempi(fondo);
        c.drawPath(via, p);
        glicemia(c, C, 203, 100, 168, b, scritto);
        adatta(c, riga(), C, 238, 22, 164, a, scritto);

        riempi(0xFF2A2440);
        riquadro(c, 40, 302, 426, 350, 24);
        riempi(0xFF3B2516);
        riquadro(c, 76, 357, 390, 397, 20);
        coppia(c, "IOB", iobTesto, 60, 334, 22, a, b, 0xFFCDBEF5, 0xFFF1EAFF);
        coppia(c, "SMB", smbTesto, 94, 384, 21, a, b, 0xFFFFC9A3, 0xFFFFEBDD);

        colonne(c, 206, 408, 310, 342, 18);
        rombi(c, 206, 408, 334, b, 19, BIANCO);
        barre(c, 232, 372, 364, 389, 0xFFFF9A55, 3.5f);
        testo(c, dataTesto + "   " + ore + " h", C, 425, 21, a, 0xFFCDBEF5, Paint.Align.CENTER);

        float[] q = pulsanti();
        riempi(0xFF2A2440);
        riquadro(c, q[0] - 22, q[1] - 26, q[0] + 22, q[1] + 26, 16);
        riquadro(c, q[2] - 22, q[3] - 26, q[2] + 22, q[3] + 26, 16);
        iconaCalcolatore(c, q[0], q[1], 11, 0xFFE6DBFF);
        iconaCorsa(c, q[2], q[3], 13, 0xFFE6DBFF);
    }

    @Override
    void corpoPolso(Canvas c) {
        int fondo = stato(0xFFD3C2FF, 0xFFFFB3AB, 0xFFFFD27A, 0xFF4A4752);
        int scritto = stato(0xFF24104F, 0xFF5C0008, 0xFF442B00, 0xFFD9D5E0);
        c.save();
        c.translate(C, 227);
        c.scale(1.64f, .66f);
        forma(c, 0, 0, 108, vecchio ? 0 : bassa || alta ? 13 : 18, vecchio ? 0 : bassa || alta ? 7 : 4);
        riempi(fondo);
        c.drawPath(via, p);
        c.restore();
        glicemiaPolso(c, 243, 90, 270, b, scritto);
        adatta(c, rigaPolso(), C, 270, 21, 190, a, scritto);
        adatta(c, validita(), C, 322, 22, 360, b, 0xFFF1EAFF);

        riempi(0xFF2A2440);
        riquadro(c, 62, 333, 404, 376, 21);
        riempi(0xFF3B2516);
        riquadro(c, 96, 382, 370, 420, 19);
        coppia(c, "IOB", iobTesto, 80, 360, 21, a, b, 0xFFCDBEF5, 0xFFF1EAFF);
        coppia(c, "SMB", smbTesto, 114, 407, 20, a, b, 0xFFFFC9A3, 0xFFFFEBDD);
        colonne(c, 218, 388, 337, 368, 16);
        rombi(c, 218, 388, 359, b, 18, BIANCO);
        barre(c, 240, 352, 388, 413, 0xFFFF9A55, 3.5f);
    }

    private void forma(Canvas c, float cx, float cy, float raggio, int lobi, float onda) {
        via.reset();
        for (int i = 0; i < 360; i++) {
            double g = Math.toRadians(i), k = raggio - onda + onda * Math.cos(lobi * g);
            float x = cx + (float) (k * Math.sin(g)), y = cy - (float) (k * Math.cos(g));
            if (i == 0) via.moveTo(x, y);
            else via.lineTo(x, y);
        }
        via.close();
    }
}
