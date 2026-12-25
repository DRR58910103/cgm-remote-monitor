package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Cruscotto: la lancetta segna la glicemia su una scala da 40 a 300, il triangolo la previsione. */
final class StileStrumento extends Stile {

    private static final int VERDE = 0xFF4CD27A, TENUE = 0xFFA7ACB8, BLU = 0xFF6BB8FF, ARANCIO = 0xFFFF9C52;
    private static final Piano SCALA = Piano.anello(-138, 138, 150, 232);

    StileStrumento(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
    }

    @Override
    public String nome() {
        return "Strumento";
    }

    private static float posto(double v) {
        return (float) Math.max(0, Math.min(1, (v - 40) / 260));
    }

    @Override
    void corpo(Canvas c) {
        arco(c, 223, -138, -138 + 276 * posto(BASSA), ROSSO, 15, false);
        arco(c, 223, -138 + 276 * posto(BASSA), -138 + 276 * posto(ALTA), VERDE, 15, false);
        arco(c, 223, -138 + 276 * posto(ALTA), -138 + 276 * posto(MOLTO_ALTA), GIALLO, 15, false);
        arco(c, 223, -138 + 276 * posto(MOLTO_ALTA), 138, VIOLA, 15, false);
        for (int v = 40; v <= 300; v += 20) {
            traccia(0xFFD6D9E0, v % 100 == 0 ? 4 : 2, false);
            asta(c, SCALA, posto(v), v % 100 == 0 ? .68f : .76f, .8f);
        }
        for (int v : new int[]{70, 100, 140, 180, 250}) {
            SCALA.punto(posto(v), .5f);
            testo(c, Formati.valore(v, d.mmol), SCALA.x, SCALA.y + 6, 17, a, TENUE, Paint.Align.CENTER);
        }
        if (!Double.isNaN(prevista)) {
            traccia(BIANCO, 3, true);
            float t = posto(prevista);
            SCALA.punto(t, .74f);
            riempi(zona(prevista, VERDE));
            c.drawCircle(SCALA.x, SCALA.y, 7, p);
        }
        if (!vecchio) {
            traccia(NERO, 15, true);
            asta(c, SCALA, posto(d.bg), .34f, .97f);
            traccia(BIANCO, 7, true);
            asta(c, SCALA, posto(d.bg), .34f, .97f);
        }
        glicemia(c, C, 156, 88, 220, colore(BIANCO));
        adatta(c, riga(), C, 184, 21, 262, a, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), C, 208, 20, 280, b, BLU);
        Piano q = Piano.dritto(76, 390, 218, 268);
        insulina(c, q, BLU, 0xFF1C3650, 3, NERO);
        smb(c, q, ARANCIO, 4);
        boli(c, q, .6f, 18, BIANCO, NERO);
        lato(c, 104, "IOB", iobTesto, "", TENUE, BLU);
        lato(c, 362, "SMB", smbTesto, "", TENUE, ARANCIO);
        adatta(c, previsione(), C, SOTTO, 20, 180, a, TENUE);
    }
}
