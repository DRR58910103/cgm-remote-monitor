package it.quadrante.comune;

import android.graphics.Canvas;

/** Tre anelli: tempo passato nelle soglie, IOB rispetto al massimo della finestra, SMB rispetto al massimo. */
final class StileAnelli extends Stile {

    private static final int VERDE = IN_SOGLIA, CIANO = 0xFF3BDDE8, ROSA = 0xFFFF3F7F, TENUE = 0xFFB5B5BD;

    StileAnelli(Caratteri f) {
        super(f, "nunito-600", "nunito-800");
    }

    @Override
    public String nome() {
        return "Anelli";
    }

    @Override
    void corpo(Canvas c) {
        int basse = 0, dentro = 0, alte = 0, moltoAlte = 0;
        for (Dati.Punto q : d.letture) {
            if (!dentro(q.t)) continue;
            if (q.u < BASSA) basse++;
            else if (q.u > MOLTO_ALTA) moltoAlte++;
            else if (q.u > ALTA) alte++;
            else dentro++;
        }
        float tutte = Math.max(1, basse + dentro + alte + moltoAlte), g = 360 * dentro / tutte;
        arco(c, 225, 0, 360, 0xFF1D2B0C, 13, false);
        arco(c, 225, 0, g, VERDE, 13, false);
        // Basse e molto alte sono entrambe rosse: in mezzo ci sono le gialle, o almeno un distacco.
        float g1 = g + 360 * basse / tutte, g2 = g1 + 360 * alte / tutte;
        arco(c, 225, g, g1, ROSSO, 13, false);
        arco(c, 225, g1, g2, GIALLO, 13, false);
        if (moltoAlte > 0) arco(c, 225, basse > 0 && alte == 0 ? g2 + 2 : g2, 360, ROSSO, 13, false);
        double iob = d.iob.length == 0 ? 0 : d.iob[d.iob.length - 1].u, ultimo = 0;
        for (Dati.Bolo b : d.boli) if (b.smb && dentro(b.t)) ultimo = b.u;
        arco(c, 209, 0, 360, 0xFF0B2A2D, 13, false);
        if (!iobTesto.equals("–")) arco(c, 209, 0, 360 * (float) Math.max(0, iob / iobTetto), CIANO, 13, true);
        arco(c, 193, -100, 100, 0xFF33101C, 13, true);
        if (smbMax > 0) arco(c, 193, -100, -100 + 200 * (float) (ultimo / smbMax), ROSA, 13, true);

        glicemia(c, C, 146, 92, 230, colore(BIANCO));
        adatta(c, riga(), C, 174, 22, 270, a, vecchio ? GIALLO : BIANCO);
        adatta(c, validita(), C, 199, 20, 290, b, CIANO);
        glicemie(c, Piano.dritto(76, 390, 208, 240), VERDE, 4, NERO);
        smb(c, Piano.dritto(76, 390, 248, 270), ROSA, 4);
        lato(c, 105, "IOB", iobTesto, "", TENUE, CIANO);
        lato(c, 361, "SMB", smbTesto, "", TENUE, ROSA);
        if (basse + dentro + alte + moltoAlte > 0) adatta(c, Math.round(100 * dentro / tutte) + "%", C, 430, 21, 70, b, VERDE);
    }
}
