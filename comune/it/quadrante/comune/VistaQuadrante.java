package it.quadrante.comune;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Anteprima dell'immagine per l'orologio, con data, ora e passi dove li scriverà lui. */
public final class VistaQuadrante extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tondo = new Path();
    private Stile stile;
    private int indice = -1, ore = 3;
    private Dati dati = Dati.vuoti(0);

    public VistaQuadrante(Context c, int stile) {
        super(c);
        stile(stile);
    }

    public void mostra(Dati d, int ore) {
        dati = d;
        this.ore = ore;
        invalidate();
    }

    public void stile(int quale) {
        if (quale == indice) return;
        indice = quale;
        stile = Stili.crea(quale, f -> Typeface.createFromAsset(getContext().getAssets(), f));
        setContentDescription("Quadrante " + stile.nome());
        invalidate();
    }

    public String nomeStile() {
        return stile.nome();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int lato = MeasureSpec.getSize(w);
        if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) lato = Math.min(lato, MeasureSpec.getSize(h));
        setMeasuredDimension(lato, lato);
    }

    @Override
    protected void onDraw(Canvas c) {
        float lato = getWidth(), k = lato / Stile.LATO;
        long ora = System.currentTimeMillis();
        c.save();
        tondo.reset();
        tondo.addCircle(lato / 2, lato / 2, lato / 2, Path.Direction.CW);
        c.clipPath(tondo);
        stile.disegna(c, lato, dati, ora, ore, null);
        c.restore();
        p.setColor(0xFFD9DCE3);
        p.setTextAlign(Paint.Align.CENTER);
        // Misure prese sulla foto di un GT 3 Pro.
        scrivi(c, "EEE d", ora, 298, 27, 1, k);
        scrivi(c, "HH:mm", ora, 372, 90, .72f, k);
        scrivi(c, "'passi'", ora, 410, 27, 1, k);
    }

    private void scrivi(Canvas c, String formato, long ora, float base, float corpo, float stretto, float k) {
        p.setTextSize(corpo * k);
        p.setTextScaleX(stretto);
        c.drawText(new SimpleDateFormat(formato, Locale.ITALY).format(new Date(ora)), 229 * k, base * k, p);
    }
}
