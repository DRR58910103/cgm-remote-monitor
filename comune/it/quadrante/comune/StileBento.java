package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Path;

/** Riquadri affiancati, uno per informazione, tagliati dal bordo tondo dello schermo. */
final class StileBento extends Stile {

    private static final int GRAFITE = 0xFF23262B, NOTTE = 0xFF17365F, RUGGINE = 0xFF4B2410;
    private final Path tondo = new Path();

    StileBento(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        tondo.addCircle(C, C, 231, Path.Direction.CW);
    }

    @Override
    public String nome() {
        return "Bento";
    }

    @Override
    void corpo(Canvas c) {
        c.save();
        c.clipPath(tondo);
        riempi(stato(0xFFBFE5C6, 0xFFFF7D78, 0xFFFFD84F, 0xFF41454D));
        riquadro(c, 0, 0, 466, 154, 14);
        riempi(GRAFITE);
        riquadro(c, 0, 160, 466, 271, 16);
        riempi(NOTTE);
        riquadro(c, 0, 277, 139, 416, 16);
        riempi(RUGGINE);
        riquadro(c, 327, 277, 466, 416, 16);
        riempi(GRAFITE);
        riquadro(c, 0, 417, 466, 466, 0);
        c.restore();

        int scritto = vecchio ? 0xFFE3E5EA : 0xFF10151B;
        glicemia(c, C, 110, 100, 300, scritto);
        adatta(c, riga(), C, 142, 23, 370, a, scritto);
        adatta(c, validita(), C, 183, 19, 400, b, BIANCO);
        Piano q = Piano.dritto(20, 446, 192, 238), s = Piano.dritto(20, 446, 243, 266);
        soglie(c, q, 0xFF41464E);
        glicemie(c, q, 0xFF8FE3A0, 4.5f, GRAFITE);
        smb(c, s, 0xFFFF9B5E, 5);
        boli(c, s, .5f, 18, BIANCO, GRAFITE);
        lato(c, 84, "IOB", iobTesto, "", 0xFFB9D7FA, BIANCO);
        lato(c, 382, "SMB", smbTesto, smbOra, 0xFFFFCDAE, BIANCO);
        insulina(c, Piano.dritto(58, 130, 354, 376), 0xFF7DB8FF, 0, 3, NOTTE);
        adatta(c, previsione().isEmpty() ? ore + " ore" : previsione(), C, SOTTO, 19, 180, a, 0xFFD5D9E0);
    }
}
