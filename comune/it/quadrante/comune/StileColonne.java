package it.quadrante.comune;

import android.graphics.Canvas;

/** Una colonna per lettura, dalla soglia bassa: sotto scende, sopra cambia colore a ogni soglia. */
final class StileColonne extends Stile {

    StileColonne(Caratteri f) {
        super(f, "bricolage-500", "bricolage-800");
        colori(BIANCO, 0xFFB3B6BE, 0xFF7CC7FF, 0xFFFF6FA3, 0xFFD3F5DD, NERO);
    }

    @Override
    public String nome() {
        return "Colonne";
    }

    private void colonne(Canvas c, Piano q) {
        float largo = Math.max(2.5f, q.lungo(0) * 5 * Archivio.MINUTO / (fine - inizio) - 3);
        for (Dati.Punto u : d.letture) if (dentro(u.t)) colonna(c, q, u, largo, true);
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            long t = d.bgTempo + i * ANTICIPO / 4;
            if (!Double.isNaN(d.prevista(t))) colonna(c, q, new Dati.Punto(t, d.prevista(t)), largo, false);
        }
        soglie(c, q);
    }

    private void colonna(Canvas c, Piano q, Dati.Punto u, float largo, boolean piena) {
        float t = quando(u.t), v = quantaGlicemia(u.u);
        if (!piena) {
            traccia(zona(u.u), largo, false);
            asta(c, q, t, Math.max(0, v - .06f), v);
            return;
        }
        if (u.u < soglie[0]) {
            traccia(fasce[0], largo, false);
            asta(c, q, t, v, quantaGlicemia(soglie[0]));
        }
        for (int i = 0; i < 3; i++) {
            if (u.u <= soglie[i]) break;
            traccia(fasce[i + 1], largo, false);
            asta(c, q, t, quantaGlicemia(soglie[i]), i < 2 ? Math.min(v, quantaGlicemia(soglie[i + 1])) : v);
        }
    }

    @Override
    void sguardo(Canvas c) {
        adatta(c, validita(), C, 51, 25, 220, a, iob);
        glicemia(c, C, 159, 138, 360, colore(testo));
        adatta(c, riga(), C, 192, 30, 400, a, vecchio ? attento : testo);
        adatta(c, previsione(), C, 221, 26, 420, a, tenue);
        colonne(c, Piano.dritto(14, 452, 230, 273));
    }

    @Override
    void grafici(Canvas c) {
        testata(c, colore(testo), iob);
        colonne(c, Piano.dritto(24, 442, 118, 216));
        insulinici(c, Piano.dritto(16, 450, 230, 271));
    }
}
