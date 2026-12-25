package it.quadrante.comune;

import android.graphics.Canvas;

/** Un raggio per lettura, lungo quanto la glicemia; i raggi vuoti sono la previsione, i puntini gli SMB. */
final class StileOrbita extends Stile {

    private static final int VERDE = 0xFF5BE7B0, BLU = 0xFF7FA6FF, ORO = 0xFFFFB454, TENUE = 0xFF9FA7BD;

    StileOrbita(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
    }

    @Override
    public String nome() {
        return "Orbita";
    }

    @Override
    void corpo(Canvas c) {
        Piano raggi = Piano.anello(-143, 143, 166, 231);
        soglie(c, raggi, 0xFF252A3A);
        float largo = Math.max(3, Math.min(9, raggi.lungo(0) * 5 * Archivio.MINUTO / (fine - inizio) - 3));
        for (Dati.Punto q : d.letture) {
            if (!dentro(q.t)) continue;
            traccia(zona(q.u, VERDE), largo, false);
            asta(c, raggi, quando(q.t), 0, Math.max(.05f, quantaGlicemia(q.u)));
        }
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            double v = d.prevista(d.bgTempo + i * ANTICIPO / 4);
            if (Double.isNaN(v)) continue;
            traccia(zona(v, VERDE), largo, false);
            float t = quando(d.bgTempo + i * ANTICIPO / 4), h = quantaGlicemia(v);
            asta(c, raggi, t, Math.max(0, h - .1f), h);
        }
        Piano orbita = Piano.anello(-143, 143, 158, 158);
        riempi(ORO);
        for (Dati.Bolo b : d.boli) {
            if (!b.smb || !dentro(b.t)) continue;
            orbita.punto(quando(b.t), 0);
            c.drawCircle(orbita.x, orbita.y, 2.5f + 3 * (float) (b.u / smbMax), p);
        }
        glicemia(c, C, 172, 92, 240, colore(BIANCO));
        adatta(c, riga(), C, 202, 22, 268, a, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), C, 228, 21, 280, b, BLU);
        coppia(c, "IOB", iobTesto.replace(" U", ""), C - 66, 259, 21, TENUE, BLU);
        coppia(c, "SMB", smbTesto.replace(" U", ""), C + 66, 259, 21, TENUE, ORO);
        adatta(c, previsione(), C, SOTTO, 20, 180, a, TENUE);
    }
}
