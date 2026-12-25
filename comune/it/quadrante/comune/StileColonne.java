package it.quadrante.comune;

import android.graphics.Canvas;

/** Una colonna per lettura, dalla soglia dei 70: sotto scende in rosso, sopra i 140 continua in giallo e sopra i 180 in viola. */
final class StileColonne extends Stile {

    private static final int VERDE = 0xFF35C46A, BLU = 0xFF7CC7FF, LAMPONE = 0xFFFF6FA3, TENUE = 0xFFA6A9B0;

    StileColonne(Caratteri f) {
        super(f, "bricolage-500", "bricolage-800");
    }

    @Override
    public String nome() {
        return "Colonne";
    }

    @Override
    void corpo(Canvas c) {
        adatta(c, validita(), C, 42, 20, 200, a, BLU);
        glicemia(c, C, 116, 96, 280, colore(BIANCO));
        adatta(c, riga(), C, 143, 23, 340, a, vecchio ? GIALLO : BIANCO);
        Piano q = Piano.dritto(16, 450, 152, 240);
        float largo = Math.max(2.5f, 434f * 5 * Archivio.MINUTO / (fine - inizio) - 3), zero = quantaGlicemia(BASSA);
        for (Dati.Punto u : d.letture) if (dentro(u.t)) colonna(c, q, u, largo, zero, true);
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            long t = d.bgTempo + i * ANTICIPO / 4;
            if (!Double.isNaN(d.prevista(t))) colonna(c, q, new Dati.Punto(t, d.prevista(t)), largo, zero, false);
        }
        soglie(c, q);
        Piano s = Piano.dritto(16, 450, 246, 271);
        smb(c, s, LAMPONE, largo);
        insulina(c, s, BLU, 0, 3, NERO);
        boli(c, s, .5f, 18, BIANCO, NERO);
        lati(c, TENUE, BLU, LAMPONE);
        adatta(c, previsione(), C, SOTTO, 20, 185, a, TENUE);
    }

    private void colonna(Canvas c, Piano q, Dati.Punto u, float largo, float zero, boolean piena) {
        float t = quando(u.t), v = quantaGlicemia(u.u);
        if (!piena) {
            traccia(zona(u.u, VERDE), largo, false);
            asta(c, q, t, Math.max(0, v - .06f), v);
            return;
        }
        traccia(u.u < BASSA ? ROSSO : VERDE, largo, false);
        asta(c, q, t, zero, Math.min(v, quantaGlicemia(ALTA)));
        if (u.u <= ALTA) return;
        traccia(GIALLO, largo, false);
        asta(c, q, t, quantaGlicemia(ALTA), Math.min(v, quantaGlicemia(MOLTO_ALTA)));
        if (u.u <= MOLTO_ALTA) return;
        traccia(VIOLA, largo, false);
        asta(c, q, t, quantaGlicemia(MOLTO_ALTA), v);
    }
}
