package it.quadrante.comune;

import android.graphics.Canvas;

/** Quattro strumenti ad arco sul bordo: glicemia, previsione, IOB e SMB; al centro numero e grafico. */
final class StileInfografico extends Stile {

    private static final int VERDE = 0xFF6BE675, CARTA = 0xFFCFE6FF, BLU = 0xFF4FC3FF, ARANCIO = 0xFFFF9F43, TENUE = 0xFFB4B7BF;

    StileInfografico(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
    }

    @Override
    public String nome() {
        return "Infografico";
    }

    @Override
    void corpo(Canvas c) {
        scala(c, -84, -8, vecchio ? Double.NaN : d.bg);
        scala(c, 8, 84, prevista);
        livello(c, -96, -150, iobTesto.equals("–") ? 0 : d.iob[d.iob.length - 1].u / iobTetto, BLU);
        double ultimo = 0;
        for (Dati.Bolo b : d.boli) if (b.smb && dentro(b.t)) ultimo = b.u;
        livello(c, 96, 150, smbMax == 0 ? 0 : ultimo / smbMax, ARANCIO);

        glicemia(c, C, 134, 96, 270, colore(BIANCO));
        adatta(c, riga(), C, 163, 23, 340, a, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), C, 189, 21, 350, b, CARTA);
        Piano q = Piano.dritto(40, 426, 198, 236), s = Piano.dritto(40, 426, 243, 270);
        glicemie(c, q, VERDE, 4.5f, NERO);
        smb(c, s, ARANCIO, 4);
        insulina(c, s, BLU, 0, 3, NERO);
        boli(c, s, .5f, 18, BIANCO, NERO);
        lato(c, 96, "IOB", iobTesto, "", TENUE, BLU);
        lato(c, 370, "SMB", smbTesto, "", TENUE, ARANCIO);
        adatta(c, previsione(), C, SOTTO, 20, 180, a, TENUE);
    }

    /** Scala da 40 a 300 con le tre zone e un indice sul valore. */
    private void scala(Canvas c, float da, float a, double v) {
        float g = (a - da) / 260;
        arco(c, 222, da, da + 30 * g, ROSSO, 12, false);
        arco(c, 222, da + 30 * g, da + 100 * g, VERDE, 12, false);
        arco(c, 222, da + 100 * g, da + 140 * g, GIALLO, 12, false);
        arco(c, 222, da + 140 * g, a, VIOLA, 12, false);
        if (Double.isNaN(v)) return;
        Piano q = Piano.anello(da, a, 222, 222);
        q.punto((float) Math.max(0, Math.min(1, (v - 40) / 260)), 0);
        riempi(NERO);
        c.drawCircle(q.x, q.y, 13, p);
        riempi(BIANCO);
        c.drawCircle(q.x, q.y, 9, p);
    }

    private void livello(Canvas c, float da, float a, double quanto, int colore) {
        arco(c, 222, Math.min(da, a), Math.max(da, a), 0xFF26282E, 12, true);
        float g = da + (a - da) * (float) Math.max(0, Math.min(1, quanto));
        if (g != da) arco(c, 222, Math.min(da, g), Math.max(da, g), colore, 12, true);
    }
}
