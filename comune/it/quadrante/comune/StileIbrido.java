package it.quadrante.comune;

import android.graphics.Canvas;

/** Tutto il bordo è grafico: fuori la glicemia, dentro IOB con gli SMB. Il tempo gira in senso orario fino a ora. */
final class StileIbrido extends Stile {

    private static final int AVORIO = 0xFFF2ECDF, TENUE = 0xFFA9A79F, FILO = 0xFF3A3B36, BLU = 0xFF5FA8EE, RAME = 0xFFE8864A;
    private static final float ESTREMO = 146;

    StileIbrido(Caratteri f) {
        super(f, "jost-400", "jost-500");
    }

    @Override
    public String nome() {
        return "Ibrido";
    }

    @Override
    void corpo(Canvas c) {
        Piano fuori = Piano.anello(-ESTREMO, ESTREMO, 192, 230), dentro = Piano.anello(-ESTREMO, ESTREMO, 158, 186);
        soglie(c, fuori, FILO);
        orizzonte(c, dentro, 0, FILO, 1.5f);
        insulina(c, dentro, BLU, 0xFF22405C, 3.5f, NERO);
        smb(c, dentro, RAME, 6);
        boli(c, dentro, .5f, 19, BIANCO, NERO);
        glicemie(c, fuori, AVORIO, 5, NERO);

        glicemia(c, C, 174, 96, 246, colore(AVORIO));
        adatta(c, riga(), C, 204, 23, 268, a, vecchio ? GIALLO : AVORIO);
        adatta(c, validita(), C, 230, 22, 280, b, BLU);
        coppia(c, "IOB", iobTesto.replace(" U", ""), C - 66, 259, 22, TENUE, BLU);
        coppia(c, "SMB", smbTesto.replace(" U", ""), C + 66, 259, 22, TENUE, RAME);
        adatta(c, previsione(), C, SOTTO, 22, 182, a, AVORIO);
    }
}
