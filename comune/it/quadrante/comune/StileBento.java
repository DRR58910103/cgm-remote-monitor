package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

/** Riquadri affiancati, uno per informazione, tagliati dal bordo tondo dello schermo. */
final class StileBento extends Stile {

    private final Typeface a, b;
    private final Path tondo = new Path();

    StileBento(Caratteri f) {
        a = f.apri("manrope-500.ttf");
        b = f.apri("manrope-800.ttf");
        tondo.addCircle(C, C, 229, Path.Direction.CW);
    }

    @Override
    public String nome() {
        return "Bento";
    }

    @Override
    public float[] pulsanti() {
        return new float[]{412, 148, 416, 220};
    }

    @Override
    void corpo(Canvas c) {
        c.save();
        c.clipPath(tondo);
        riempi(0xFF23262B);
        riquadro(c, 4, 4, 462, 105, 12);
        riquadro(c, 377, 112, 462, 180, 18);
        riquadro(c, 377, 187, 462, 256, 18);
        riempi(stato(0xFFBFE5C6, 0xFFFF7D78, 0xFFFFC857, 0xFF41454D));
        riquadro(c, 4, 112, 370, 256, 26);
        riempi(0xFF17365F);
        riquadro(c, 4, 263, 462, 341, 18);
        riempi(0xFF4B2410);
        riquadro(c, 4, 348, 462, 462, 18);
        c.restore();

        testo(c, dataTesto, C, 42, 21, a, 0xFFC3C7CF, Paint.Align.CENTER);
        testo(c, oraTesto, C, 92, 50, b, BIANCO, Paint.Align.CENTER);
        int scritto = vecchio ? 0xFFE3E5EA : 0xFF10151B;
        glicemia(c, 196, 206, 106, 300, b, scritto);
        adatta(c, riga(), 196, 242, 23, 300, a, scritto);

        testo(c, "IOB", 34, 296, 20, a, 0xFFB9D7FA, Paint.Align.LEFT);
        testo(c, iobTesto, 34, 324, 23, b, BIANCO, Paint.Align.LEFT);
        curva(c, 142, 418, 274, 330, 0xFF7DB8FF, 0x407DB8FF, 0xFF17365F, 3.5f);
        rombi(c, 142, 418, 321, b, 19, BIANCO);
        testo(c, "SMB", 92, 376, 20, a, 0xFFFFCDAE, Paint.Align.LEFT);
        testo(c, smbTesto, 92, 402, 23, b, BIANCO, Paint.Align.LEFT);
        barre(c, 190, 380, 358, 402, 0xFFFF9B5E, 5);
        testo(c, "ultime " + (ore == 1 ? "60 min" : ore + " h"), C, 429, 20, a, 0xFFFFCDAE, Paint.Align.CENTER);

        float[] q = pulsanti();
        iconaCalcolatore(c, q[0], q[1], 13, BIANCO);
        iconaCorsa(c, q[2], q[3], 14, BIANCO);
    }

    @Override
    void corpoPolso(Canvas c) {
        c.save();
        c.clipPath(tondo);
        riempi(stato(0xFFBFE5C6, 0xFFFF7D78, 0xFFFFC857, 0xFF41454D));
        riquadro(c, 4, 162, 462, 288, 22);
        riempi(0xFF23262B);
        riquadro(c, 4, 294, 462, 326, 10);
        riempi(0xFF17365F);
        riquadro(c, 4, 332, 229, 462, 18);
        riempi(0xFF4B2410);
        riquadro(c, 236, 332, 462, 462, 18);
        c.restore();

        int scritto = vecchio ? 0xFFE3E5EA : 0xFF10151B;
        glicemiaPolso(c, 247, 102, 380, b, scritto);
        adatta(c, rigaPolso(), C, 277, 23, 380, a, scritto);
        adatta(c, validita(), C, 318, 21, 380, b, BIANCO);
        coppia(c, "IOB", iobTesto, 66, 358, 19, a, b, 0xFFB9D7FA, BIANCO);
        curva(c, 88, 220, 368, 404, 0xFF7DB8FF, 0xFF2F5C93, 0xFF17365F, 3.5f);
        rombi(c, 88, 220, 394, b, 18, BIANCO);
        coppia(c, "SMB", smbTesto, 250, 358, 19, a, b, 0xFFFFCDAE, BIANCO);
        barre(c, 250, 376, 368, 404, 0xFFFF9B5E, 5);
        testo(c, "ultime " + (ore == 1 ? "60 min" : ore + " h"), C, 433, 18, a, 0xFFFFFFFF, Paint.Align.CENTER);
    }
}
