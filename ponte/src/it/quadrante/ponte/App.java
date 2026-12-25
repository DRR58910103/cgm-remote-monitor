package it.quadrante.ponte;

import android.app.Application;

import it.quadrante.orologio.Diario;

public final class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Diario.sorveglia(this);
        Diario.scrivi(this, "App avviata");
    }
}
