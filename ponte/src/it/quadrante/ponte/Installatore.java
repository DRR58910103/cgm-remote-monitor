package it.quadrante.ponte;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Collections;

/** Installa sull'orologio l'app contenuta in questa. */
final class Installatore {

    private static final String TEMPORANEO = "/data/local/tmp/quadrante.apk";
    private static final String APP = "it.quadrante.orologio";

    private Installatore() { }

    /** Da chiamare fuori dal thread dell'interfaccia. */
    static void installa(Context c, String indirizzo, int porta, Adb.Avanzamento a) throws IOException {
        a.passo("Mi collego all'orologio…");
        try (Adb adb = new Adb(); InputStream apk = c.getAssets().open("orologio.apk")) {
            adb.collega(indirizzo, porta, chiavi(c), 60_000, a);
            adb.copia(apk, apk.available(), TEMPORANEO, a);
            a.passo("Installo…");
            String esito = adb.esegui("pm install -r " + TEMPORANEO);
            adb.esegui("rm -f " + TEMPORANEO);
            if (!esito.contains("Success")) throw new IOException(spiega(esito));
            adb.esegui("am start -n " + APP + "/.Quadrante");
        }
        a.passo("Installato. Il quadrante si è aperto sull'orologio: ora puoi spegnere il debug.");
    }

    static String spiega(String esito) {
        if (esito.contains("UPDATE_INCOMPATIBLE")) return "Sull'orologio c'è una versione con un'altra firma: disinstallala e riprova";
        if (esito.contains("INSUFFICIENT_STORAGE")) return "Spazio insufficiente sull'orologio";
        if (esito.contains("VERIFICATION") || esito.contains("ABORTED") || esito.contains("USER_RESTRICTED"))
            return "Installazione bloccata: nelle opzioni sviluppatore dell'orologio disattiva \"Monitora installazione ADB\"";
        return "Installazione non riuscita: " + (esito.isEmpty() ? "nessuna risposta" : esito);
    }

    /** Inizio dell'indirizzo Wi-Fi del telefono, per esempio "192.168.1.", da completare. */
    static String reteLocale() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || !(n.getName().startsWith("wlan") || n.getName().startsWith("ap"))) continue;
                for (InetAddress i : Collections.list(n.getInetAddresses())) {
                    String s = i.getHostAddress();
                    if (i instanceof Inet4Address) return s.substring(0, s.lastIndexOf('.') + 1);
                }
            }
        } catch (SocketException e) {
            return "";
        }
        return "";
    }

    /** La stessa chiave a ogni aggiornamento: l'orologio chiede il consenso una volta sola. */
    private static KeyPair chiavi(Context c) throws IOException {
        File f = new File(c.getFilesDir(), "adb.chiave");
        try {
            if (f.exists()) {
                byte[] b = Files.readAllBytes(f.toPath());
                int n = ByteBuffer.wrap(b).getInt();
                KeyFactory k = KeyFactory.getInstance("RSA");
                return new KeyPair(k.generatePublic(new X509EncodedKeySpec(Arrays.copyOfRange(b, 4, 4 + n))),
                        k.generatePrivate(new PKCS8EncodedKeySpec(Arrays.copyOfRange(b, 4 + n, b.length))));
            }
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            KeyPair k = g.generateKeyPair();
            byte[] a = k.getPublic().getEncoded(), b = k.getPrivate().getEncoded();
            Files.write(f.toPath(), ByteBuffer.allocate(4 + a.length + b.length).putInt(a.length).put(a).put(b).array());
            return k;
        } catch (GeneralSecurityException e) {
            throw new IOException("Chiave non utilizzabile", e);
        }
    }
}
