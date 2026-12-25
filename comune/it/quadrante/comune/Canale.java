package it.quadrante.comune;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Formato dello scambio Bluetooth: l'orologio chiede, il telefono risponde con un'istantanea. */
public final class Canale {

    public static final UUID SERVIZIO = UUID.fromString("7d0c5f7e-3b52-4a7e-9d0b-6a1f4c2e9b31");
    public static final String NOME = "QuadranteGlicemia";

    /** Richieste dell'orologio. Le ultime due aprono AAPS sul telefono: non inviano mai comandi terapeutici. */
    public static final int DATI = 0x51474C31; // "QGL1"
    public static final int CALCOLATORE = 0x51474C43; // "QGLC"
    public static final int TARGET = 0x51474C54; // "QGLT"

    private static final int RISPOSTA = 0x51474C32;  // "QGL2"
    private static final int MASSIMO = 256 * 1024;

    private Canale() { }

    public static void chiedi(OutputStream out, int richiesta) throws IOException {
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(richiesta);
        d.flush();
    }

    /** Attende una richiesta valida; un'intestazione diversa chiude la connessione. */
    public static int attendiRichiesta(InputStream in) throws IOException {
        int q = new DataInputStream(in).readInt();
        if (q != DATI && q != CALCOLATORE && q != TARGET) throw new IOException("Richiesta non riconosciuta");
        return q;
    }

    public static void rispondi(OutputStream out, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(RISPOSTA);
        d.writeInt(b.length);
        d.write(b);
        d.flush();
    }

    public static String leggiRisposta(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in);
        if (d.readInt() != RISPOSTA) throw new IOException("Risposta non riconosciuta");
        int n = d.readInt();
        if (n <= 0 || n > MASSIMO) throw new IOException("Lunghezza non valida: " + n);
        byte[] b = new byte[n];
        d.readFully(b);
        return new String(b, StandardCharsets.UTF_8);
    }
}
