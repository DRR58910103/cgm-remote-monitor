package it.quadrante.comune;

/** Dove finisce un punto del grafico: t e v vanno da 0 a 1, tempo e valore. Dritto o piegato ad anello. */
abstract class Piano {

    /** Risultato dell'ultima chiamata a {@link #punto}. */
    float x, y;

    abstract void punto(float t, float v);

    /** In quante parti dividere un tratto lungo dt perché segua la curva del piano. */
    abstract int parti(float dt);

    /** Lunghezza dell'asse del tempo all'altezza v. */
    abstract float lungo(float v);

    /** Inclinazione di un testo che segue l'asse, in gradi. */
    abstract float gradi(float t);

    static Piano dritto(final float x0, final float x1, final float alto, final float basso) {
        return new Piano() {
            @Override
            void punto(float t, float v) {
                x = x0 + t * (x1 - x0);
                y = basso - v * (basso - alto);
            }

            @Override
            int parti(float dt) {
                return 1;
            }

            @Override
            float lungo(float v) {
                return x1 - x0;
            }

            @Override
            float gradi(float t) {
                return 0;
            }
        };
    }

    /** Angoli in gradi dalle 12, in senso orario; il valore cresce da un raggio all'altro. */
    static Piano anello(final float g0, final float g1, final float dentro, final float fuori) {
        return new Piano() {
            @Override
            void punto(float t, float v) {
                double g = Math.toRadians(g0 + t * (g1 - g0)), k = dentro + v * (fuori - dentro);
                x = Stile.C + (float) (k * Math.sin(g));
                y = Stile.C - (float) (k * Math.cos(g));
            }

            @Override
            int parti(float dt) {
                return Math.max(1, (int) Math.ceil(Math.abs(dt * (g1 - g0)) / 2));
            }

            @Override
            float lungo(float v) {
                return (float) Math.toRadians(g1 - g0) * (dentro + v * (fuori - dentro));
            }

            @Override
            float gradi(float t) {
                float g = g0 + t * (g1 - g0);
                return Math.abs(g) > 105 ? g + 180 : g; // in basso il testo resta leggibile
            }
        };
    }
}
