package it.quadrante.comune;

import android.graphics.Canvas;

/** Il grafico sta sul bordo, dalle 3 ore fa a sinistra fino alla previsione a destra: fuori la glicemia, dentro IOB e SMB. */
final class StileIbrido extends Stile {

    StileIbrido(Caratteri f) {
        super(f, "jost-400", "jost-500");
        colori(0xFFF2ECDF, 0xFFB7B4AA, 0xFF6DB3F5, 0xFFF0955A, 0xFFE9D8A6, NERO);
    }

    @Override
    public String nome() {
        return "Ibrido";
    }

    @Override
    void sguardo(Canvas c) {
        libero = 192;
        glicemie(c, Piano.anello(-104, 104, 198, 230), 6, sfondo);
        glicemia(c, C, 153, 128, 300, colore(testo));
        adatta(c, riga(), C, 192, 31, 330, a, vecchio ? attento : testo);
        adatta(c, validita(), C, 226, 27, 350, b, iob);
        adatta(c, previsione(), C, 258, 27, 350, a, tenue);
    }

    @Override
    void grafici(Canvas c) {
        Piano q = Piano.anello(-104, 104, 140, 170);
        insulina(c, q, iob, 0xFF243B51, 3, sfondo);
        smb(c, q, smb, 5);
        segni(c, q, .5f, 23, testo, sfondo, false);
        glicemie(c, Piano.anello(-104, 104, 178, 230), 6, sfondo);
        segni(c, Piano.anello(-104, 104, 124, 124), 0, 23, GRANO, sfondo, true);
        libero = 110;
        glicemia(c, C, 200, 74, 200, colore(testo));
        String s = rigaBreve();
        int k = s.indexOf(", vale");
        adatta(c, k < 0 ? s : s.substring(0, k), C, 228, 25, 214, a, vecchio ? attento : testo);
        if (k > 0) adatta(c, s.substring(k + 2), C, 255, 25, 214, a, iob);
    }
}
