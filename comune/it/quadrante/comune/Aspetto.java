package it.quadrante.comune;

/** Che cosa mostrare e come: tutto scelto nell'app, l'orologio non cambia niente da solo. */
public final class Aspetto {

    public final int stile, pagina, ore;
    public final Soglie soglie;
    /** I passi li scrive l'orologio al suo posto, piccoli: serve se non accetta di toglierli. */
    public final boolean passiOrologio;

    /** @param pagina {@link Stile#SGUARDO} o {@link Stile#GRAFICI} */
    public Aspetto(int stile, int pagina, int ore, Soglie soglie, boolean passiOrologio) {
        this.stile = stile;
        this.pagina = pagina;
        this.ore = ore;
        this.soglie = soglie;
        this.passiOrologio = passiOrologio;
    }

    public Aspetto conStile(int altro) {
        return new Aspetto(altro, pagina, ore, soglie, passiOrologio);
    }

    public String firma() {
        return stile + "/" + pagina + "/" + ore + "/" + soglie.firma() + passiOrologio;
    }
}
