package it.quadrante.comune;

import android.graphics.Canvas;

/** Moduli in griglia; nella pagina dei grafici il grafico sta sopra e il numero accanto all'ora. */
final class StileModulare extends Stile {

    StileModulare(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        colori(BIANCO, 0xFFB0B0B8, 0xFF4DB5FF, 0xFFFF9F0A, 0xFF9BE7FF, 0xFF18181A);
    }

    @Override
    public String nome() {
        return "Modulare";
    }

    @Override
    void sguardo(Canvas c) {
        glicemia(c, C, 146, 146, 350, colore(testo));
        String v = validita(), q = previsione();
        int j = q.indexOf(" alle");
        modulo(c, 20, 162, 230, 214, assente ? "–" : vecchio ? "scaduta" : Double.isNaN(d.delta) ? "–" : Formati.variazione(d.delta, d.mmol), vecchio ? attento : testo);
        String s = riga();
        modulo(c, 236, 162, 446, 214, assente ? s : s.substring(s.lastIndexOf(' ') - (vecchio ? 5 : 3)), testo);
        modulo(c, 8, 220, 230, 272, vecchio ? v : v.replace("vale fino alle", "vale fino"), iob);
        modulo(c, 236, 220, 458, 272, j < 0 ? "–" : q.substring(9, j) + " tra 20 min", tenue);
    }

    private void modulo(Canvas c, float x0, float y0, float x1, float y1, String s, int colore) {
        riempi(sfondo);
        riquadro(c, x0, y0, x1, y1, 16);
        adatta(c, s, (x0 + x1) / 2, (y0 + y1) / 2 + 10, 29, x1 - x0 - 26, b, colore);
    }

    @Override
    void grafici(Canvas c) {
        int fondo = sfondo;
        sfondo = NERO;
        grafico(c, 84, 382, 40, 184);
        sfondo = fondo;
        riempi(sfondo);
        riquadro(c, 6, 194, 460, 273, 26);
        glicemia(c, 136, 260, 74, 200, colore(testo));
        String s = rigaBreve();
        int k = s.indexOf(", vale");
        adatta(c, k < 0 ? s : s.substring(0, k), 346, 226, 26, 196, b, vecchio ? attento : testo);
        if (k > 0) adatta(c, s.substring(k + 2), 346, 258, 24, 196, a, iob);
    }
}
