package it.quadrante.comune;

/** Le tre soglie della glicemia, in mg/dL, e i colori delle quattro fasce che delimitano: le sceglie chi usa l'app. */
public final class Soglie {

    public static final String[] NOMI_COLORI = {"Verde", "Acqua", "Azzurro", "Blu", "Viola", "Rosa", "Rosso", "Arancio", "Giallo", "Bianco"};
    /** Tutti leggibili sul nero. */
    public static final int[] COLORI = {0xFF30D158, 0xFF5CE6D0, 0xFF64C8FF, 0xFF5E8BFF, 0xFFB07CFF, 0xFFFF6FB5, 0xFFFF453A, 0xFFFF9F0A,
            0xFFFFD60A, 0xFFF2F2F7};
    public static final Soglie PREDEFINITE = new Soglie(70, 140, 180, COLORI[6], COLORI[0], COLORI[8], COLORI[6]);

    /** Da sinistra: bassa, alta, molto alta. */
    public final double[] valori;
    /** Colori sotto la bassa, fra bassa e alta, fra alta e molto alta, sopra. */
    public final int[] colori;

    public Soglie(double bassa, double alta, double moltoAlta, int... colori) {
        valori = new double[]{bassa, alta, moltoAlta};
        this.colori = colori;
    }

    /** Limiti entro cui si può spostare una soglia: mai sotto 55, mai meno di 20 fra bassa e alta e di 10 fra le altre due. */
    public int minimo(int quale) {
        return (int) (quale == 0 ? 55 : valori[quale - 1] + (quale == 1 ? 20 : 10));
    }

    public int massimo(int quale) {
        return (int) (quale == 0 ? Math.min(100, valori[1] - 20) : quale == 1 ? valori[2] - 10 : 300);
    }

    /** 0 sotto la bassa, 1 nelle soglie, 2 alta, 3 molto alta. Un valore pari alla soglia sta ancora dentro. */
    public int fascia(double mgdl) {
        return mgdl < valori[0] ? 0 : mgdl > valori[2] ? 3 : mgdl > valori[1] ? 2 : 1;
    }

    /** Cambia quando il quadrante va ridisegnato. */
    public String firma() {
        StringBuilder b = new StringBuilder();
        for (double v : valori) b.append((int) v).append(',');
        for (int k : colori) b.append(Integer.toHexString(k)).append(',');
        return b.toString();
    }
}
