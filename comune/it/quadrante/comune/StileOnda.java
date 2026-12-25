package it.quadrante.comune;

import android.graphics.Canvas;
import android.graphics.Path;

/** La glicemia è un'onda piena da bordo a bordo, colorata nei tratti fuori soglia. */
final class StileOnda extends Stile {

    private static final int MARE = 0xFF1FA6A0, SABBIA = 0xFFFFC27A, TENUE = 0xFF9FC6C6;
    private final Path tondo = new Path();

    StileOnda(Caratteri f) {
        super(f, "jost-400", "jost-500");
        tondo.addCircle(C, C, 233, Path.Direction.CW);
    }

    @Override
    public String nome() {
        return "Onda";
    }

    @Override
    void corpo(Canvas c) {
        adatta(c, validita(), C, 42, 21, 200, b, 0xFF6FE0DA);
        glicemia(c, C, 120, 100, 290, colore(BIANCO));
        adatta(c, riga(), C, 148, 24, 330, a, vecchio ? GIALLO : BIANCO);
        c.save();
        c.clipPath(tondo);
        Piano q = Piano.dritto(0, 466, 158, 272);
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
                alone = true; // la stessa tinta della linea, più scura
                riempi(zona((u.u + w.u) / 2, MARE));
                alone = false;
                c.drawPath(via, p);
            }
        glicemie(c, q, MARE, 5, NERO);
        smb(c, Piano.dritto(0, 466, 236, 272), SABBIA, 5);
        insulina(c, Piano.dritto(0, 466, 200, 270), BIANCO, 0, 2.5f, NERO);
        c.restore();
        boli(c, Piano.dritto(30, 436, 222, 262), .3f, 19, BIANCO, NERO);
        lati(c, TENUE, BIANCO, SABBIA);
        adatta(c, previsione(), C, SOTTO, 21, 182, a, TENUE);
    }
}
