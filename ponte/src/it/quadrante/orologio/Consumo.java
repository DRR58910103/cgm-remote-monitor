package it.quadrante.orologio;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.TimeZone;

import it.quadrante.comune.Carica;
import it.quadrante.comune.Ritmo;

/** Quanto si disturba l'orologio e quanto gli costa: invii del giorno e batteria letta a ogni collegamento. */
public final class Consumo {

    private Consumo() { }

    private static SharedPreferences memoria(Context c) {
        return c.getSharedPreferences("consumo", Context.MODE_PRIVATE);
    }

    public static int ritmo(Context c) {
        return memoria(c).getInt("ritmo", Ritmo.EQUILIBRATO);
    }

    /** Cambiando ritmo la misura riparte, così il consumo mostrato è quello del ritmo in uso. */
    public static void ritmo(Context c, int ritmo) {
        memoria(c).edit().putInt("ritmo", ritmo).remove("misure").apply();
        Diario.scrivi(c, "Ritmo scelto: " + Ritmo.NOMI[ritmo]);
    }

    /** Percentuale dell'ultimo collegamento, -1 se ignota. */
    public static int carica(Context c) {
        return memoria(c).getInt("carica", -1);
    }

    static void carica(Context c, int percento) {
        SharedPreferences m = memoria(c);
        m.edit().putInt("carica", percento)
                .putString("misure", Carica.aggiungi(m.getString("misure", ""), System.currentTimeMillis(), percento)).apply();
    }

    public static String testo(Context c) {
        return Carica.consumo(memoria(c).getString("misure", ""));
    }

    static void invio(Context c) {
        SharedPreferences m = memoria(c);
        long oggi = giorno();
        SharedPreferences.Editor e = m.edit().putInt("invii", invii(c) + 1);
        if (m.getLong("giorno", 0) != oggi) e.putInt("ieri", inviiIeri(c)).putLong("giorno", oggi);
        e.apply();
    }

    public static int invii(Context c) {
        return memoria(c).getLong("giorno", 0) == giorno() ? memoria(c).getInt("invii", 0) : 0;
    }

    static int inviiIeri(Context c) {
        long g = memoria(c).getLong("giorno", 0);
        return g == giorno() ? memoria(c).getInt("ieri", 0) : g == giorno() - 1 ? memoria(c).getInt("invii", 0) : 0;
    }

    private static long giorno() {
        long t = System.currentTimeMillis();
        return (t + TimeZone.getDefault().getOffset(t)) / 86_400_000L;
    }
}
