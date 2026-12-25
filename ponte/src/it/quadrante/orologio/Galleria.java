package it.quadrante.orologio;

import android.content.Context;
import android.content.SharedPreferences;

/** Quante foto ci sono nella Galleria dell'orologio e se l'app può tenerci soltanto il quadrante attuale. */
public final class Galleria {

    private Galleria() { }

    /** Foto rimaste dopo l'ultimo invio, 0 se l'orologio non l'ha ancora detto. */
    public static int quante(Context c) {
        return scelte(c).getInt("foto", 0);
    }

    /** Togliere le altre cancella anche foto messe dall'utente: si fa solo dopo il suo sì. */
    public static boolean pulisci(Context c) {
        return scelte(c).getBoolean("pulisci", false);
    }

    /** Consenso, o nuovo tentativo dopo che nessun modo aveva funzionato. */
    public static void consenti(Context c) {
        scelte(c).edit().putBoolean("pulisci", true).putInt("modo91", InvioFoto.SINGOLO).apply();
    }

    /** L'app ha provato in tutti i modi e l'orologio tiene le foto: vanno tolte da Huawei Health. */
    public static boolean aMano(Context c) {
        return pulisci(c) && quante(c) > 1 && modo(c) == InvioFoto.NESSUNO;
    }

    static int modo(Context c) {
        return scelte(c).getInt("modo91", InvioFoto.SINGOLO);
    }

    /** Dove l'orologio scrive l'ora e con che aspetto: da cambiare solo se copre il quadrante. */
    public static int ora(Context c, boolean posto) {
        return scelte(c).getInt(posto ? "posto" : "aspetto", posto ? InvioFoto.IN_BASSO : InvioFoto.STILE);
    }

    public static void ora(Context c, boolean posto, int valore) {
        scelte(c).edit().putInt(posto ? "posto" : "aspetto", valore).apply();
    }

    static void ricorda(Context c, InvioFoto f) {
        SharedPreferences.Editor e = scelte(c).edit().putInt("modo91", f.modo());
        if (f.inGalleria >= 0) e.putInt("foto", f.inGalleria);
        e.apply();
    }

    private static SharedPreferences scelte(Context c) {
        return c.getSharedPreferences("galleria", Context.MODE_PRIVATE);
    }
}
