package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.Calendar;

/**
 * Lancette e dati insieme. I grafici stanno sul bordo, nel punto in cui si trovava la lancetta: con
 * 3 o 6 ore vale quella delle ore, con 1 ora quella dei minuti. Le lancette non coprono mai i numeri.
 */
final class StileIbrido extends Stile {

    private static final int AVORIO = 0xFFF2ECDF, TENUE = 0xFFA9A79F, FILO = 0xFF45463F;
    private static final int IOB = 0xFF5FA8EE, SMB = 0xFFE8864A;
    private static final float DA = 164, A = 197, SMB_DA = 202, SMB_A = 224;
    /** Fine del grafico nella versione per l'orologio, in gradi dalle 12; l'inizio è simmetrico. */
    private static final float ESTREMO = 100;
    private final Typeface a, b;
    private final Calendar cal = Calendar.getInstance();

    StileIbrido(Caratteri f) {
        a = f.apri("jost-400.ttf");
        b = f.apri("jost-500.ttf");
    }

    @Override
    public String nome() {
        return "Ibrido";
    }

    @Override
    public float[] pulsanti() {
        return new float[]{199, 331, 267, 331};
    }

    @Override
    void corpo(Canvas c) {
        cal.setTimeInMillis(ora);
        float minuti = cal.get(Calendar.MINUTE), oreG = cal.get(Calendar.HOUR) * 30 + minuti / 2;
        float fine = ore == 1 ? minuti * 6 : oreG, ampiezza = ore == 1 ? 360 : ore * 30;

        for (int i = 0; i < 60; i++) {
            float dietro = ((fine - i * 6) % 360 + 360) % 360;
            if (dietro < ampiezza + 4 || dietro > 356) continue; // il posto dei grafici
            boolean ora5 = i % 5 == 0;
            traccia(ora5 ? AVORIO : FILO, ora5 ? 4 : 2, false);
            raggio(c, i * 6, ora5 ? 198 : 212, 222);
        }
        grafici(c, fine, ampiezza);

        lancetta(c, oreG, 130, 178, 13);
        lancetta(c, minuti * 6, 130, 222, 7);

        testo(c, dataTesto, C, 146, 20, a, TENUE, Paint.Align.CENTER);
        glicemia(c, C, 217, d.mmol ? 76 : 88, 226, b, stato(AVORIO, 0xFFFF7D74, 0xFFFFC554, 0xFF9B9A93));
        adatta(c, riga(), C, 247, 21, 226, a, vecchio && !assente ? 0xFFFFC554 : AVORIO);
        legenda(c, "IOB", iobTesto, 274, IOB);
        legenda(c, "SMB", smbTesto + (smbQuando.isEmpty() ? "" : "  " + smbQuando), 299, SMB);

        float[] q = pulsanti();
        traccia(0xFF77766E, 1.8f, false);
        c.drawCircle(q[0], q[1], 18, p);
        c.drawCircle(q[2], q[3], 18, p);
        iconaCalcolatore(c, q[0], q[1], 9, AVORIO);
        iconaCorsa(c, q[2], q[3], 10, AVORIO);
    }

    /** Sul polso l'ora è scritta dall'orologio: il grafico occupa il bordo alto, dal passato a sinistra a ora a destra. */
    @Override
    void corpoPolso(Canvas c) {
        grafici(c, ESTREMO, 2 * ESTREMO);
        glicemiaPolso(c, 176, 88, 226, b, stato(AVORIO, 0xFFFF7D74, 0xFFFFC554, 0xFF9B9A93));
        adatta(c, rigaPolso(), C, 205, 22, 256, a, vecchio ? 0xFFFFC554 : AVORIO);
        adatta(c, validita(), C, 232, 22, 270, b, IOB);
        float w = 30 + misura("IOB SMB ", 19, a) + misura(iobTesto + smbTesto, 19, b) + 18, x = C - w / 2;
        riempi(IOB);
        c.drawCircle(x + 5, 253, 5, p);
        x = coppia(c, "IOB", iobTesto, x + 15, 260, 19, a, b, TENUE, AVORIO) + 18;
        riempi(SMB);
        c.drawCircle(x + 5, 253, 5, p);
        coppia(c, "SMB", smbTesto, x + 15, 260, 19, a, b, TENUE, AVORIO);
    }

    private void legenda(Canvas c, String nome, String valore, float y, int colore) {
        float w = 15 + misura(nome + " ", 20, a) + misura(valore, 20, b), x = C - w / 2;
        riempi(colore);
        c.drawCircle(x + 5, y - 7, 5, p);
        coppia(c, nome, valore, x + 15, y, 20, a, b, TENUE, AVORIO);
    }

    private void grafici(Canvas c, float fine, float ampiezza) {
        float zero = raggioIob(0);
        traccia(FILO, 1.5f, false);
        r.set(C - zero, C - zero, C + zero, C + zero);
        c.drawArc(r, fine - ampiezza - 90, ampiezza, false, p);
        for (int[] t : tratti()) {
            if (t[0] == t[1]) {
                riempi(IOB);
                float g = angolo(d.iob[t[0]].t, fine, ampiezza), k = raggioIob(d.iob[t[0]].u);
                c.drawCircle(px(g, k), py(g, k), 5, p);
                continue;
            }
            via.reset();
            arco(t, fine, ampiezza);
            float g1 = angolo(d.iob[t[1]].t, fine, ampiezza), g0 = angolo(d.iob[t[0]].t, fine, ampiezza);
            for (float g = g1; g > g0; g -= 2) vai(g, zero, false);
            vai(g0, zero, false);
            via.close();
            riempi(0x5A5FA8EE);
            c.drawPath(via, p);
            via.reset();
            arco(t, fine, ampiezza);
            traccia(IOB, 3.5f, true);
            c.drawPath(via, p);
        }
        float largo = Math.min(6, Math.max(3, 5 * ampiezza / (ore * 60) * 3.7f - 2));
        for (Dati.Bolo x : d.boli) {
            if (!dentro(x.t)) continue;
            float g = angolo(x.t, fine, ampiezza);
            if (x.smb) {
                traccia(SMB, largo, false);
                raggio(c, g, SMB_DA, SMB_DA + Math.max(3, (float) (x.u / smbMax) * (SMB_A - SMB_DA)));
            }
        }
        int i = d.boli.length - 1;
        while (i >= 0) {
            Dati.Bolo x = d.boli[i--];
            if (x.smb || !dentro(x.t)) continue;
            float g = angolo(x.t, fine, ampiezza), primo = g;
            String s = Formati.numero(x.u);
            double somma = x.u;
            int quanti = 1;
            rombo(c, px(g, 181), py(g, 181), 7, BIANCO);
            for (; i >= 0 && dentro(d.boli[i].t); i--) {
                if (d.boli[i].smb) continue;
                float k = angolo(d.boli[i].t, fine, ampiezza);
                if (g - k > 16) break;
                primo = k;
                rombo(c, px(k, 181), py(k, 181), 7, BIANCO);
                somma += d.boli[i].u;
                s = Formati.dosi(s, d.boli[i].u, somma, ++quanti);
            }
            if (fine == ESTREMO && ampiezza == 2 * ESTREMO) {
                doseSulBordo(c, s, g, primo, fine);
                continue;
            }
            g = Math.min(g, fine - 15); // la dose non finisce sotto la lancetta
            testo(c, s, px(g, 146), py(g, 146) + 7, 19, b, BIANCO, Paint.Align.CENTER);
        }
    }

    /** Sul polso le dosi seguono l'arco accanto al rombo: più all'interno coprirebbero la glicemia. */
    private void doseSulBordo(Canvas c, String s, float ultimo, float primo, float fine) {
        float w = misura(s, 18, b), mezzo = (float) Math.toDegrees((w / 2 + 14) / 181);
        float g = ultimo + 2 * mezzo > fine ? primo - mezzo : ultimo + mezzo, x = px(g, 181), y = py(g, 181);
        c.save();
        c.rotate(g, x, y);
        riempi(NERO);
        riquadro(c, x - w / 2 - 4, y - 10, x + w / 2 + 4, y + 10, 6);
        testo(c, s, x, y + 6.5f, 18, b, BIANCO, Paint.Align.CENTER);
        c.restore();
    }

    /** Curva IOB sul bordo: fra due misure segue l'arco invece di tagliarlo con una corda. */
    private void arco(int[] t, float fine, float ampiezza) {
        for (int k = t[0]; k <= t[1]; k++) {
            float g = angolo(d.iob[k].t, fine, ampiezza), q = raggioIob(d.iob[k].u);
            if (k > t[0]) {
                float g0 = angolo(d.iob[k - 1].t, fine, ampiezza), q0 = raggioIob(d.iob[k - 1].u);
                for (float h = g0 + 3; h < g; h += 3) vai(h, q0 + (q - q0) * (h - g0) / (g - g0), false);
            }
            vai(g, q, k == t[0]);
        }
    }

    private void lancetta(Canvas c, float g, float da, float a, float spessore) {
        traccia(NERO, spessore + 6, true);
        raggio(c, g, da, a);
        traccia(AVORIO, spessore, true);
        raggio(c, g, da, a);
    }

    private void raggio(Canvas c, float g, float da, float a) {
        c.drawLine(px(g, da), py(g, da), px(g, a), py(g, a), p);
    }

    private void vai(float g, float k, boolean primo) {
        if (primo) via.moveTo(px(g, k), py(g, k));
        else via.lineTo(px(g, k), py(g, k));
    }

    private float angolo(long t, float fine, float ampiezza) {
        return fine - ampiezza * Math.max(0, adesso - t) / (float) (adesso - inizio);
    }

    private float raggioIob(double u) {
        return DA + (float) ((u - iobFondo) / (iobTetto - iobFondo)) * (A - DA);
    }

    private static float px(float g, float k) {
        return C + k * (float) Math.sin(Math.toRadians(g));
    }

    private static float py(float g, float k) {
        return C - k * (float) Math.cos(Math.toRadians(g));
    }
}
