package it.quadrante.comune;

import java.util.Locale;

/** Batteria dell'orologio, letta a ogni collegamento: misura quanto consuma davvero il ritmo scelto. */
public final class Carica {

    private static final long ORA = 60 * Archivio.MINUTO;

    private Carica() { }

    /** @param s misure precedenti, "minuto:percento" separate da spazi */
    public static String aggiungi(String s, long t, int percento) {
        String[] v = s.isEmpty() ? new String[0] : s.split(" ");
        // Una carica azzera il conto: si riparte dal livello raggiunto.
        if (v.length > 0 && percento > livello(v[v.length - 1])) v = new String[0];
        if (v.length > 1 && livello(v[v.length - 1]) == percento && livello(v[v.length - 2]) == percento) v[v.length - 1] = null;
        StringBuilder b = new StringBuilder();
        for (String q : v) if (q != null && tempo(q) > t - 72 * ORA) b.append(q).append(' ');
        return b.append(t / Archivio.MINUTO).append(':').append(percento).toString();
    }

    /** "circa 7% al giorno, misurato in 14 ore", oppure quanto manca per saperlo. */
    public static String consumo(String s) {
        String[] v = s.isEmpty() ? new String[0] : s.split(" ");
        long durata = v.length < 2 ? 0 : tempo(v[v.length - 1]) - tempo(v[0]);
        if (durata < 6 * ORA) return "lo so dopo 6 ore di misura";
        int perso = livello(v[0]) - livello(v[v.length - 1]);
        return String.format(Locale.ITALY, "circa %.0f%% al giorno, misurato in %d ore", perso * 24.0 * ORA / durata, durata / ORA);
    }

    private static int livello(String q) {
        return Integer.parseInt(q.substring(q.indexOf(':') + 1));
    }

    private static long tempo(String q) {
        return Long.parseLong(q.substring(0, q.indexOf(':'))) * Archivio.MINUTO;
    }
}
