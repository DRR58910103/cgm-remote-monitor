package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Path;

/** La glicemia è un'onda piena da bordo a bordo, colorata nei tratti fuori soglia. */
final class StileOnda extends Stile {

    private final Path tondo = new Path();

    StileOnda(Caratteri f) {
        super(f, "jost-400", "jost-500");
        colori(BIANCO, 0xFFA9CFCF, 0xFFE8F6FF, 0xFFFFC27A, 0xFFA8F0E8, NERO);
        tondo.addCircle(C, C, 233, Path.Direction.CW);
    }

    @Override
    public String nome() {
        return "Onda";
    }

    private void onda(Canvas c, Piano q) {
        alone = true; // la tinta della linea, più scura
        for (int[] t : tratti(d.letture))
            for (int k = t[0]; k < t[1]; k++) {
                Dati.Punto u = d.letture[k], w = d.letture[k + 1];
                via.reset();
                q.punto(quando(u.t), 0);
                via.moveTo(q.x - .5f, q.y);
                q.punto(quando(u.t), quantaGlicemia(u.u));
                via.lineTo(q.x - .5f, q.y);
                q.punto(quando(w.t), quantaGlicemia(w.u));
                via.lineTo(q.x + .5f, q.y);
                q.punto(quando(w.t), 0);
                via.lineTo(q.x + .5f, q.y);
                via.close();
                riempi(zona((u.u + w.u) / 2));
                c.drawPath(via, p);
            }
        alone = false;
        glicemie(c, q, 5, sfondo);
    }

    @Override
    void sguardo(Canvas c) {
        adatta(c, validita(), C, 51, 25, 220, b, evidenza);
        glicemia(c, C, 161, 140, 370, colore(testo));
        adatta(c, riga(), C, 195, 31, 400, a, vecchio ? attento : testo);
        adatta(c, previsione(), C, 224, 27, 420, a, tenue);
        c.save();
        c.clipPath(tondo);
        onda(c, Piano.dritto(0, 466, 232, 273));
        c.restore();
    }

    @Override
    void grafici(Canvas c) {
        testata(c, colore(testo), evidenza);
        c.save();
        c.clipPath(tondo);
        onda(c, Piano.dritto(0, 466, 116, 273));
        Piano q = Piano.dritto(0, 466, 218, 273);
        smb(c, q, smb, 6);
        insulina(c, q, iob, 0, 3, sfondo);
        c.restore();
        segni(c, Piano.dritto(26, 440, 200, 260), .1f, 23, testo, sfondo, false);
        segni(c, Piano.dritto(26, 440, 200, 260), .75f, 23, GRANO, sfondo, true);
    }
}
