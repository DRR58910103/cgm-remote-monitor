package it.quadrante.comune;

import android.graphics.Canvas;

/** Prima il grafico, poi il numero accanto all'ora: come i quadranti a moduli, ma con il grafico in testa. */
final class StileModulare extends Stile {

    private static final int VERDE = 0xFF30D158, BLU = 0xFF0A9BFF, ARANCIO = 0xFFFF9F0A, TENUE = 0xFFA1A1A8, MODULO = 0xFF18181A;

    StileModulare(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
    }

    @Override
    public String nome() {
        return "Modulare";
    }

    @Override
    void corpo(Canvas c) {
        adatta(c, previsione().isEmpty() ? "ultime " + ore + " ore" : previsione(), C, 36, 19, 190, a, TENUE);
        Piano q = Piano.dritto(100, 366, 52, 110), s = Piano.dritto(70, 396, 118, 147);
        soglie(c, q, 0xFF2E2E31);
        glicemie(c, q, VERDE, 4.5f, NERO);
        insulina(c, s, BLU, 0xFF08334F, 3, NERO);
        smb(c, s, ARANCIO, 4);
        boli(c, s, .5f, 18, BIANCO, NERO);
        riempi(MODULO);
        riquadro(c, 8, 156, 458, 272, 30);
        glicemia(c, 142, 238, 92, 216, colore(BIANCO));
        adatta(c, riga(), 350, 200, 22, 190, b, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), 350, 230, 20, 190, a, BLU);
        lati(c, TENUE, BLU, ARANCIO);
        adatta(c, "SMB in " + ore + (ore == 1 ? " ora " : " ore ") + Formati.numero(smbSomma) + " U", C, SOTTO, 19, 180, a, TENUE);
    }
}
