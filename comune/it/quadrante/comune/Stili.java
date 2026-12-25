package it.quadrante.comune;

/** Elenco dei quadranti, nell'ordine in cui si scorrono con la pressione lunga. */
public final class Stili {

    public static final int QUANTI = 5;

    private Stili() { }

    public static Stile crea(int indice, Stile.Caratteri f) {
        switch (Math.floorMod(indice, QUANTI)) {
            case 0: return new StileVetro(f);
            case 1: return new StileEspressivo(f);
            case 2: return new StileBento(f);
            case 3: return new StileMatrice();
            default: return new StileIbrido(f);
        }
    }
}
