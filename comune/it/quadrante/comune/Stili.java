package it.quadrante.comune;

/** Elenco dei quadranti. L'ordine non va cambiato: la scelta dell'utente è salvata come numero. */
public final class Stili {

    public static final int QUANTI = 15;

    private Stili() { }

    public static Stile crea(int indice, Stile.Caratteri f) {
        switch (Math.floorMod(indice, QUANTI)) {
            case 0: return new StileVetro(f);
            case 1: return new StileEspressivo(f);
            case 2: return new StileBento(f);
            case 3: return new StileMatrice();
            case 4: return new StileIbrido(f);
            case 5: return new StileAnelli(f);
            case 6: return new StileOrbita(f);
            case 7: return new StileOnda(f);
            case 8: return new StileModulare(f);
            case 9: return new StileInfografico(f);
            case 10: return new StileMinimale(f);
            case 11: return new StileStrumento(f);
            case 12: return new StileColonne(f);
            case 13: return new StileNeon(f);
            default: return new StileNotte(f);
        }
    }
}
