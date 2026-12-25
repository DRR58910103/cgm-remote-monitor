package it.quadrante.ponte;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import org.json.JSONException;

import it.quadrante.comune.Archivio;

/** Un solo archivio per processo, salvato su file perché MIUI/HyperOS può chiudere l'app. */
public final class Deposito {

    public static final String TAG = "PonteQuadrante";
    private static Archivio archivio;

    private Deposito() { }

    public static synchronized Archivio apri(Context c) {
        if (archivio != null) return archivio;
        archivio = new Archivio();
        File f = file(c);
        if (f.exists()) {
            try {
                String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                archivio.ripristina(s, System.currentTimeMillis());
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Archivio illeggibile, riparto da zero", e);
                archivio = new Archivio();
            }
        }
        return archivio;
    }

    static synchronized void salva(Context c) {
        File f = file(c), nuovo = new File(f.getPath() + ".nuovo");
        try {
            Files.write(nuovo.toPath(), apri(c).salva(System.currentTimeMillis()).getBytes(StandardCharsets.UTF_8));
            Files.move(nuovo.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Log.w(TAG, "Salvataggio non riuscito", e);
        }
    }

    private static File file(Context c) {
        return new File(c.getFilesDir(), "archivio.json");
    }
}
