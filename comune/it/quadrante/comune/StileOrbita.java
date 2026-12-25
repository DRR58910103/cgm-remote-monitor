package it.quadrante.comune;

import android.graphics.Canvas;

/** Un raggio per lettura, lungo quanto la glicemia; i trattini finali sono la previsione, i puntini gli SMB. */
final class StileOrbita extends Stile {

    StileOrbita(Caratteri f) {
        super(f, "manrope-500", "manrope-800");
        colori(BIANCO, 0xFFAEB6CB, 0xFF8FB2FF, 0xFFFFB454, 0xFFBFE9FF, NERO);
    }

    @Override
    public String nome() {
        return "Orbita";
    }

    private void raggi(Canvas c, Piano q) {
        soglie(c, q);
        float largo = Math.max(3, Math.min(9, q.lungo(0) * 5 * Archivio.MINUTO / (fine - inizio) - 3));
        for (Dati.Punto x : d.letture) {
            if (!dentro(x.t)) continue;
            traccia(zona(x.u), largo, false);
            asta(c, q, quando(x.t), 0, Math.max(.05f, quantaGlicemia(x.u)));
        }
        for (int i = 1; i <= 4 && !Double.isNaN(prevista); i++) {
            long t = d.bgTempo + i * ANTICIPO / 4;
            double v = d.prevista(t);
            if (Double.isNaN(v)) continue;
            traccia(zona(v), largo, false);
            asta(c, q, quando(t), Math.max(0, quantaGlicemia(v) - .1f), quantaGlicemia(v));
        }
    }

    @Override
    void sguardo(Canvas c) {
        libero = 190;
        raggi(c, Piano.anello(-104, 104, 196, 231));
        glicemia(c, C, 153, 122, 280, colore(testo));
        adatta(c, riga(), C, 191, 30, 320, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 225, 26, 340, b, iob);
        adatta(c, previsione(), C, 257, 26, 340, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        libero = 110;
        raggi(c, Piano.anello(-104, 104, 176, 231));
        Piano q = Piano.anello(-104, 104, 166, 166);
        riempi(smb);
        for (Dati.Bolo x : d.boli) {
            if (!x.smb || !dentro(x.t)) continue;
            q.punto(quando(x.t), 0);
            c.drawCircle(q.x, q.y, 3 + 4 * (float) (x.u / smbMax), p);
        }
        segni(c, Piano.anello(-104, 104, 148, 148), 0, 23, testo, sfondo, false);
        segni(c, Piano.anello(-104, 104, 123, 123), 0, 23, GRANO, sfondo, true);
        glicemia(c, C, 200, 70, 190, colore(testo));
        String s = rigaBreve();
        int k = s.indexOf(", vale");
        adatta(c, k < 0 ? s : s.substring(0, k), C, 228, 25, 210, a, vecchio ? attento : testo);
        if (k > 0) adatta(c, s.substring(k + 2), C, 255, 25, 214, a, iob);
    }
}
