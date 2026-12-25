package it.quadrante.comune;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Notifica per l'orologio. Una volta al polso il testo non cambia più, quindi riporta sempre l'ora
 * della lettura e mai "x minuti fa".
 */
public final class Messaggio {

    /** Cadenze in minuti: 0 = ogni lettura, -1 = solo quando si attraversa una soglia. */
    public static final int[] CADENZE = {15, 30, -1, 0};

    private Messaggio() { }

    public static String titolo(Dati d) {
        String s = d.bg < d.bassa ? "BASSA " : d.bg > d.alta ? "ALTA " : "";
        s += Formati.valore(d.bg, d.mmol) + freccia(d.freccia);
        return Double.isNaN(d.delta) ? s : s + " " + Formati.variazione(d.delta, d.mmol);
    }

    public static String testo(Dati d) {
        String s = "ore " + ora(d.bgTempo);
        if (d.iob.length > 0) {
            Dati.Punto q = d.iob[d.iob.length - 1];
            if (d.adesso - q.t <= Stile.SCADENZA) s += ", IOB " + Formati.unita(q.u);
        }
        for (int i = d.boli.length - 1; i >= 0; i--) {
            if (!d.boli[i].smb) continue;
            return s + ", SMB " + Formati.unita(d.boli[i].u) + " alle " + ora(d.boli[i].t);
        }
        return s;
    }

    /** -1 sotto la soglia bassa, 1 sopra quella alta, 0 altrimenti (anche se le soglie mancano). */
    public static int stato(Dati d) {
        return d.bg < d.bassa ? -1 : d.bg > d.alta ? 1 : 0;
    }

    /**
     * @param ultimaLettura ora della lettura già inviata, 0 se nessuna
     * @param ultimoStato   stato di quella lettura
     */
    public static boolean daInviare(Dati d, long ultimaLettura, int ultimoStato, int cadenza) {
        if (Double.isNaN(d.bg) || d.adesso - d.bgTempo > Stile.SCADENZA || d.bgTempo <= ultimaLettura) return false;
        if (ultimaLettura == 0 || stato(d) != ultimoStato) return true;
        // Un minuto di margine: le letture del sensore non arrivano a intervalli perfetti.
        return cadenza >= 0 && d.bgTempo - ultimaLettura >= (cadenza - 1) * Archivio.MINUTO;
    }

    public static String nomeCadenza(int cadenza) {
        return cadenza == 0 ? "ogni lettura" : cadenza < 0 ? "solo se esco o rientro dalle soglie"
                : "ogni " + cadenza + " minuti e se esco o rientro dalle soglie";
    }

    private static String freccia(String nome) {
        switch (nome) {
            case "TripleUp":
            case "DoubleUp": return " ↑↑";
            case "SingleUp": return " ↑";
            case "FortyFiveUp": return " ↗";
            case "Flat": return " →";
            case "FortyFiveDown": return " ↘";
            case "SingleDown": return " ↓";
            case "DoubleDown":
            case "TripleDown": return " ↓↓";
            default: return "";
        }
    }

    private static String ora(long t) {
        return new SimpleDateFormat("HH:mm", Locale.ITALY).format(new Date(t));
    }
}
