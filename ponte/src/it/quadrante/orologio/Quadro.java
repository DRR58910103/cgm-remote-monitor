package it.quadrante.orologio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;

import java.io.ByteArrayOutputStream;

import it.quadrante.comune.Aspetto;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Stile;
import it.quadrante.comune.Stili;

/** Disegna il quadrante alla misura dell'orologio, con lo stesso codice dell'anteprima. */
final class Quadro implements InvioFoto.Immagine {

    static final int LATO = 466;

    private final Bitmap b;

    /** @param pausa testo da mostrare al posto dei dati, oppure null */
    Quadro(Context c, Aspetto a, Dati d, long adesso, String pausa) {
        b = Bitmap.createBitmap(LATO, LATO, Bitmap.Config.ARGB_8888);
        Stile s = Stili.crea(a.stile, f -> Typeface.createFromAsset(c.getAssets(), f));
        s.disegna(new Canvas(b), LATO, d, adesso, a, pausa);
    }

    /**
     * Cambia quando sull'orologio andrebbe mostrato altro.
     *
     * @param aspetto stile e opzioni scelti dall'utente
     * @param boli    se anche un nuovo bolo fra due letture merita un invio
     */
    static String firma(Dati d, String aspetto, long adesso, boolean boli) {
        boolean vecchio = Double.isNaN(d.bg) || adesso - d.bgTempo > Stile.SCADENZA;
        long bolo = d.boli.length == 0 ? 0 : d.boli[d.boli.length - 1].t;
        return aspetto + "|" + d.bgTempo + "|" + vecchio + (vecchio || !boli ? "" : "|" + bolo);
    }

    @Override
    public byte[] bin(int formato) {
        int[] px = new int[LATO * LATO];
        b.getPixels(px, 0, LATO, 0, 0, LATO, LATO);
        return InvioFoto.codifica(px, LATO, LATO, formato);
    }

    @Override
    public byte[] png() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        return o.toByteArray();
    }
}
