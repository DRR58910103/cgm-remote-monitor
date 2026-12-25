package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Ispirato al linguaggio Apple: vetro traslucido su luce colorata, cifre arrotondate. */
final class StileVetro extends Stile {

    private static final int TENUE = 0xFFC9D2E6;
    private final Typeface a, b;

    StileVetro(Caratteri f) {
        a = f.apri("nunito-600.ttf");
        b = f.apri("nunito-800.ttf");
    }

    @Override
    public String nome() {
        return "Vetro";
    }

    @Override
    public float[] pulsanti() {
        return new float[]{193, 409, 273, 409};
    }

    @Override
    void corpo(Canvas c) {
        luce(c, 80, 130, 250, 0xB01F4FE0);
        luce(c, 400, 110, 230, 0xA07B2FD0);
        luce(c, 250, 430, 260, 0x9000929C);

        testo(c, dataTesto, C, 46, 22, a, TENUE, Paint.Align.CENTER);
        testo(c, oraTesto, C, 92, 50, b, BIANCO, Paint.Align.CENTER);
        glicemia(c, C, 186, 112, 330, b, stato(BIANCO, 0xFFFF8A8A, 0xFFFFCB52, 0xFFB9C0CE));
        adatta(c, riga(), C, 221, 24, 350, a, vecchio && !assente ? 0xFFFFCB52 : BIANCO);

        vetro(c, 56, 236, 410, 374, 36);
        coppia(c, "IOB", iobTesto, 82, 264, 21, a, b, TENUE, BIANCO);
        float w = misura("SMB ", 21, a) + misura(smbTesto, 21, b);
        coppia(c, "SMB", smbTesto, 384 - w, 264, 21, a, b, TENUE, BIANCO);
        testo(c, ore + " h", C, 264, 21, a, TENUE, Paint.Align.CENTER);
        float zero = y(0, 276, 322);
        riempi(0x40FFFFFF);
        c.drawRect(82, zero, 384, zero + 1.5f, p);
        c.drawRect(82, 360, 384, 361.5f, p);
        curva(c, 82, 384, 276, 322, 0xFF7CC4FF, 0x557CC4FF, 0xFF1C3A66, 3.5f);
        rombi(c, 82, 384, 313, b, 19, BIANCO);
        barre(c, 82, 384, 332, 360, 0xFFFFB05C, 4);

        float[] q = pulsanti();
        vetro(c, q[0] - 22, q[1] - 22, q[0] + 22, q[1] + 22, 22);
        vetro(c, q[2] - 22, q[3] - 22, q[2] + 22, q[3] + 22, 22);
        iconaCalcolatore(c, q[0], q[1], 11, BIANCO);
        iconaCorsa(c, q[2], q[3], 12, BIANCO);
    }

    @Override
    void corpoPolso(Canvas c) {
        glicemiaPolso(c, 249, 112, 340, b, stato(BIANCO, 0xFFFF8A8A, 0xFFFFCB52, 0xFFB9C0CE));
        adatta(c, rigaPolso(), C, 283, 25, 380, a, vecchio ? 0xFFFFCB52 : BIANCO);
        adatta(c, validita(), C, 310, 23, 360, b, 0xFF8FD0FF);
        riempi(0xFF1A2338);
        riquadro(c, 68, 322, 398, 420, 48);
        coppia(c, "IOB", iobTesto, 96, 347, 20, a, b, TENUE, BIANCO);
        float w = misura("SMB ", 20, a) + misura(smbTesto, 20, b);
        coppia(c, "SMB", smbTesto, 370 - w, 347, 20, a, b, TENUE, BIANCO);
        testo(c, ore + " h", C, 347, 20, a, TENUE, Paint.Align.CENTER);
        curva(c, 96, 370, 357, 389, 0xFF7CC4FF, 0xFF2F4C70, 0xFF1A2338, 3.5f);
        rombi(c, 96, 370, 379, b, 18, BIANCO);
        barre(c, 110, 356, 394, 416, 0xFFFFB05C, 4);
    }

    private void luce(Canvas c, float x, float y, float raggio, int colore) {
        sfuma(new RadialGradient(x, y, raggio, colore, colore & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, raggio, p);
    }

    private void vetro(Canvas c, float x0, float y0, float x1, float y1, float raggio) {
        sfuma(new LinearGradient(x0, y0, x0, y1, 0x38FFFFFF, 0x18FFFFFF, Shader.TileMode.CLAMP));
        riquadro(c, x0, y0, x1, y1, raggio);
        traccia(BIANCO, 1.8f, false);
        p.setShader(new LinearGradient(x0, y0, x1, y1, 0xB0FFFFFF, 0x20FFFFFF, Shader.TileMode.CLAMP));
        riquadro(c, x0 + 1, y0 + 1, x1 - 1, y1 - 1, raggio - 1);
        p.setShader(null);
    }
}
