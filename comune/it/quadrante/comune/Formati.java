package it.quadrante.comune;

import java.util.Locale;

/** Numeri e testi come li legge una persona, separati dalla grafica. */
public final class Formati {

    private Formati() { }

    public static String valore(double mgdl, boolean mmol) {
        return mmol ? String.format(Locale.ITALY, "%.1f", mgdl / Archivio.MGDL_PER_MMOL)
                : String.valueOf(Math.round(mgdl));
    }

    /** Delta su 5 minuti senza unità: il quadrante mostra già l'unità di AAPS nel valore. */
    static String variazione(double mgdl, boolean mmol) {
        double v = mmol ? mgdl / Archivio.MGDL_PER_MMOL : mgdl;
        String s = mmol ? String.format(Locale.ITALY, "%.1f", Math.abs(v)) : String.valueOf(Math.round(Math.abs(v)));
        boolean zero = s.equals("0") || s.equals("0,0");
        return (zero ? "±" : v > 0 ? "+" : "–") + s;
    }

    static String numero(double u) {
        String s = String.format(Locale.ITALY, "%.2f", u);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        return s.endsWith(",") ? s.substring(0, s.length() - 1) : s;
    }

    /** Etichetta di boli vicini: due si scrivono "4+1,5", da tre in su il totale, "13,5 in 3". */
    static String dosi(String finora, double altra, double somma, int quanti) {
        return quanti == 2 ? numero(altra) + "+" + finora : numero(somma) + " in " + quanti;
    }

    static String unita(double u) {
        return String.format(Locale.ITALY, "%.2f U", u).replace('-', '–');
    }

    static String durata(long ms) {
        long m = Math.max(0, ms / Archivio.MINUTO);
        if (m < 60) return m + " min";
        if (m < 48 * 60) return m / 60 + " h" + (m % 60 == 0 ? "" : " " + m % 60);
        return m / (24 * 60) + " giorni";
    }

    /** Primo valore "tondo" non inferiore a v, per il massimo della scala. */
    static double tetto(double v) {
        double[] passi = {0.5, 1, 2, 3, 5, 8, 10, 15, 20, 30, 50};
        for (double q : passi) if (v <= q) return q;
        return Math.ceil(v / 50) * 50;
    }

    /** Rotazione della freccia, 0 = orizzontale verso destra; MAX_VALUE = nessuna freccia. */
    static int gradi(String nome) {
        switch (nome) {
            case "TripleUp":
            case "DoubleUp":
            case "SingleUp": return -90;
            case "FortyFiveUp": return -45;
            case "Flat": return 0;
            case "FortyFiveDown": return 45;
            case "SingleDown":
            case "DoubleDown":
            case "TripleDown": return 90;
            default: return Integer.MAX_VALUE;
        }
    }
}
