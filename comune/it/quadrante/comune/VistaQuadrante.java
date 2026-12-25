package it.quadrante.comune;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** Vista usata sia dall'orologio sia dall'anteprima sul telefono. */
public final class VistaQuadrante extends View {

    /** I due pulsanti del quadrante. */
    public interface Comandi {
        void calcolatore();

        void target();
    }

    /** Raggio sensibile dei pulsanti: circa il doppio del disegno, perché sono molto piccoli. */
    private static final float TOCCO = 37;

    private Stile stile;
    private int indiceStile;
    private Dati dati = Dati.vuoti(0);
    private long scarto;
    private int finestra;
    private String avviso;
    private float dx, dy, toccoX, toccoY;

    public VistaQuadrante(Context c) {
        super(c);
        stile(0);
    }

    public void comandi(Comandi k) {
        setOnClickListener(v -> {
            float[] q = stile.pulsanti();
            double a = Math.hypot(toccoX - q[0], toccoY - q[1]), b = Math.hypot(toccoX - q[2], toccoY - q[3]);
            if (Math.min(a, b) > TOCCO) finestra(finestra + 1);
            else if (a < b) k.calcolatore();
            else k.target();
        });
    }

    /** @param scarto differenza fra l'orologio del telefono e quello di questo dispositivo */
    public void mostra(Dati d, long scarto) {
        this.dati = d;
        this.scarto = scarto;
        invalidate();
    }

    public void avviso(String testo) {
        avviso = testo;
        invalidate();
    }

    public void finestra(int indice) {
        finestra = Math.floorMod(indice, Stile.FINESTRE_ORE.length);
        invalidate();
    }

    public int finestra() {
        return finestra;
    }

    public void stile(int indice) {
        indiceStile = Math.floorMod(indice, Stili.QUANTI);
        stile = Stili.crea(indiceStile, f -> Typeface.createFromAsset(getContext().getAssets(), f));
        invalidate();
    }

    public int stile() {
        return indiceStile;
    }

    public String nomeStile() {
        return stile.nome();
    }

    /** Vero se l'ultimo tocco era nella metà superiore. */
    public boolean toccoInAlto() {
        return toccoY < Stile.LATO / 2;
    }

    /** Piccolo spostamento contro la persistenza delle immagini sull'AMOLED. */
    public void sposta(float x, float y) {
        dx = x;
        dy = y;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            float scala = Stile.LATO / Math.min(getWidth(), getHeight());
            toccoX = e.getX() * scala;
            toccoY = e.getY() * scala;
        }
        return super.onTouchEvent(e);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int lato = MeasureSpec.getSize(w);
        if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) lato = Math.min(lato, MeasureSpec.getSize(h));
        setMeasuredDimension(lato, lato);
    }

    @Override
    protected void onDraw(Canvas c) {
        long ora = System.currentTimeMillis();
        c.translate(dx, dy);
        stile.disegna(c, Math.min(getWidth(), getHeight()), dati, ora, ora + scarto,
                Stile.FINESTRE_ORE[finestra], avviso);
    }
}
