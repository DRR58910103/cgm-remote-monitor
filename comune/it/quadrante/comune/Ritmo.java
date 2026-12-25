package it.quadrante.comune;

/**
 * Quando vale la pena di disturbare l'orologio. AAPS dà una lettura ogni 5 minuti: di più non serve mai. Se la
 * glicemia è ferma e nelle soglie una lettura su due si può saltare; mai due di fila, perché dopo 11 minuti il numero scade.
 */
public final class Ritmo {

    public static final int EQUILIBRATO = 0, OGNI_LETTURA = 1, RISPARMIO = 2;
    public static final String[] NOMI = {"Equilibrato", "Ogni lettura", "Risparmio"};
    /** Età della lettura al polso oltre la quale non si rimanda più. */
    public static final long LIMITE = 9 * Archivio.MINUTO;
    private static final long STESSA = 5 * Archivio.MINUTO / 2;
    /** Sotto questa carica dell'orologio ogni ritmo diventa risparmio, salvo "ogni lettura". */
    public static final int CARICA_BASSA = 20;

    private Ritmo() { }

    /**
     * @param polso  dati dell'immagine che è già sull'orologio
     * @param s      soglie scelte nell'app
     * @param ora    ora del giorno, da 0 a 23
     * @param carica batteria dell'orologio in percentuale, -1 se ignota
     * @return perché aggiornare adesso, null se si può aspettare la prossima lettura
     */
    public static String motivo(Dati d, Dati polso, Soglie s, int ritmo, long adesso, int ora, int carica) {
        // AAPS manda la stessa lettura due volte, a volte con l'ora un po' diversa: la seconda non è una novità.
        if (Math.abs(d.bgTempo - polso.bgTempo) < STESSA && s.fascia(d.bg) == s.fascia(polso.bg) && Math.abs(d.bg - polso.bg) < 10
                && d.altro.firma(adesso).equals(polso.altro.firma(adesso)) && adesso - polso.bgTempo < LIMITE) return null;
        if (ritmo == OGNI_LETTURA) return "ogni lettura";
        if (Double.isNaN(d.bg) || Double.isNaN(polso.bg) || adesso - polso.bgTempo >= LIMITE) return "lettura al polso vecchia";
        double prevista = d.prevista(d.bgTempo + Stile.ANTICIPO);
        if (d.bg < s.valori[0] + 10 || prevista < s.valori[0]) return "bassa o in arrivo";
        if (s.fascia(d.bg) != s.fascia(polso.bg)) return "soglia attraversata";
        if (!d.altro.firma(adesso).equals(polso.altro.firma(adesso))) return "target cambiato";
        if (ritmo == RISPARMIO || ora >= 23 || ora < 7 || carica >= 0 && carica <= CARICA_BASSA) return null;
        if (d.bg > s.valori[1] || prevista > s.valori[1]) return "alta o in arrivo";
        if (Math.abs(d.bg - polso.bg) >= 6 || Math.abs(d.delta) >= 4 || !d.freccia.equals(polso.freccia)) return "si muove";
        return null;
    }
}
