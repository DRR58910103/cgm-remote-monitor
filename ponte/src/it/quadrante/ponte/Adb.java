package it.quadrante.ponte;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;

import javax.crypto.Cipher;

/**
 * Il minimo del protocollo ADB necessario per installare un APK sull'orologio via Wi-Fi: lo stesso
 * che fa "adb install" da un computer. Si collega solo all'indirizzo scritto dall'utente.
 */
final class Adb implements Closeable {

    interface Avanzamento {
        void passo(String testo);
    }

    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f,
            WRTE = 0x45545257, CLSE = 0x45534c43, STLS = 0x534c5453;
    private static final int VERSIONE = 0x01000000, BLOCCO = 4096, PEZZO = 64 * 1024;
    /** Intestazione DigestInfo di SHA-1: ADB firma il gettone come se fosse già un'impronta. */
    private static final byte[] SHA1 = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    private final Socket socket = new Socket();
    private DataInputStream in;
    private OutputStream out;
    private int massimo = BLOCCO, prossimo = 1;

    // Ultimo messaggio letto
    private int comando, arg0, arg1;
    private byte[] dati = new byte[0];

    /** @param attesaConsenso tempo concesso all'utente per accettare sull'orologio, in millisecondi */
    void collega(String indirizzo, int porta, KeyPair chiavi, int attesaConsenso, Avanzamento a) throws IOException {
        try {
            socket.connect(new InetSocketAddress(indirizzo, porta), 6_000);
        } catch (IOException e) {
            throw new IOException("Orologio non raggiungibile: controlla indirizzo, porta e che sia sulla stessa rete Wi-Fi", e);
        }
        socket.setSoTimeout(10_000);
        in = new DataInputStream(socket.getInputStream());
        out = socket.getOutputStream();
        manda(CNXN, VERSIONE, BLOCCO, "host::ponte\0".getBytes(StandardCharsets.UTF_8));
        boolean firmato = false, chiaveInviata = false;
        while (true) {
            try {
                leggi();
            } catch (SocketTimeoutException e) {
                throw new IOException(chiaveInviata ? "Consenso non arrivato: accetta la richiesta sull'orologio e riprova"
                        : "L'orologio non risponde come previsto: controlla che il debug Wi-Fi sia attivo", e);
            } catch (IOException e) {
                throw new IOException(chiaveInviata ? "Collegamento rifiutato dall'orologio"
                        : "L'orologio usa un collegamento che questa app non conosce (" + e.getMessage() + ")", e);
            }
            if (comando == CNXN) {
                massimo = Math.min(PEZZO, Math.max(BLOCCO, arg1));
                socket.setSoTimeout(60_000);
                return;
            }
            if (comando == STLS) throw new IOException("L'orologio chiede un codice di associazione: metodo non supportato");
            if (comando != AUTH || arg0 != 1) throw new IOException("Risposta inattesa dall'orologio");
            try {
                if (!firmato) {
                    manda(AUTH, 2, 0, firma(dati, chiavi));
                    firmato = true;
                } else if (!chiaveInviata) {
                    a.passo("Accetta la richiesta di debug sull'orologio");
                    manda(AUTH, 3, 0, (chiave((RSAPublicKey) chiavi.getPublic()) + " ponte@quadrante\0").getBytes(StandardCharsets.UTF_8));
                    chiaveInviata = true;
                    socket.setSoTimeout(attesaConsenso);
                }
            } catch (GeneralSecurityException e) {
                throw new IOException("Chiave non utilizzabile", e);
            }
        }
    }

    /** Copia un file sull'orologio con il servizio "sync:". */
    void copia(InputStream file, long lunghezza, String destinazione, Avanzamento a) throws IOException {
        int io = prossimo++;
        int suo = apri(io, "sync:");
        byte[] via = (destinazione + ",33188").getBytes(StandardCharsets.UTF_8); // 0100644
        scrivi(io, suo, sync("SEND", via.length, via, via.length));
        byte[] b = new byte[massimo - 8];
        long fatti = 0;
        int n, ultima = -1;
        while ((n = file.read(b)) > 0) {
            scrivi(io, suo, sync("DATA", n, b, n));
            fatti += n;
            int percento = (int) (fatti * 100 / Math.max(1, lunghezza));
            if (percento / 10 != ultima) {
                ultima = percento / 10;
                a.passo("Copio l'app sull'orologio: " + percento + "%");
            }
        }
        scrivi(io, suo, sync("DONE", (int) (System.currentTimeMillis() / 1000), new byte[0], 0));
        ByteArrayOutputStream r = new ByteArrayOutputStream();
        while (r.size() < 8) {
            attendi(io, WRTE);
            r.write(dati);
            manda(OKAY, io, suo, new byte[0]);
        }
        String esito = new String(r.toByteArray(), StandardCharsets.UTF_8);
        manda(CLSE, io, suo, new byte[0]);
        if (!esito.startsWith("OKAY")) throw new IOException("Copia rifiutata: " + esito.substring(8).trim());
    }

    /** Esegue un comando e restituisce ciò che stampa. */
    String esegui(String comandoShell) throws IOException {
        int io = prossimo++;
        int suo = apri(io, "shell:" + comandoShell);
        ByteArrayOutputStream r = new ByteArrayOutputStream();
        while (true) {
            leggi();
            if (arg1 != io) continue;
            if (comando == WRTE) {
                r.write(dati);
                manda(OKAY, io, suo, new byte[0]);
            } else if (comando == CLSE) {
                manda(CLSE, io, suo, new byte[0]);
                return new String(r.toByteArray(), StandardCharsets.UTF_8).trim();
            }
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    // ---- messaggi ----

    private int apri(int io, String servizio) throws IOException {
        manda(OPEN, io, 0, (servizio + "\0").getBytes(StandardCharsets.UTF_8));
        attendi(io, OKAY);
        return arg0;
    }

    private void scrivi(int io, int suo, byte[] b) throws IOException {
        manda(WRTE, io, suo, b);
        attendi(io, OKAY);
    }

    /** Legge finché arriva il comando atteso per il flusso; i messaggi di altri flussi si ignorano. */
    private void attendi(int io, int atteso) throws IOException {
        while (true) {
            leggi();
            if (arg1 != io) continue;
            if (comando == atteso) return;
            if (comando == CLSE) throw new IOException("L'orologio ha chiuso l'operazione");
        }
    }

    private static byte[] sync(String id, int valore, byte[] b, int n) {
        return ByteBuffer.allocate(8 + n).order(ByteOrder.LITTLE_ENDIAN)
                .put(id.getBytes(StandardCharsets.US_ASCII)).putInt(valore).put(b, 0, n).array();
    }

    private void manda(int cmd, int a0, int a1, byte[] b) throws IOException {
        int somma = 0;
        for (byte x : b) somma += x & 0xff;
        out.write(ByteBuffer.allocate(24 + b.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(cmd).putInt(a0).putInt(a1).putInt(b.length).putInt(somma).putInt(~cmd).put(b).array());
        out.flush();
    }

    private void leggi() throws IOException {
        byte[] t = new byte[24];
        in.readFully(t);
        ByteBuffer q = ByteBuffer.wrap(t).order(ByteOrder.LITTLE_ENDIAN);
        comando = q.getInt();
        arg0 = q.getInt();
        arg1 = q.getInt();
        int n = q.getInt();
        q.getInt();
        if (q.getInt() != ~comando || n < 0 || n > 1024 * 1024) throw new IOException("protocollo diverso da ADB");
        dati = new byte[n];
        in.readFully(dati);
    }

    // ---- chiavi ----

    static byte[] firma(byte[] gettone, KeyPair k) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        c.init(Cipher.ENCRYPT_MODE, k.getPrivate());
        c.update(SHA1);
        return c.doFinal(gettone);
    }

    /** Chiave pubblica RSA a 2048 bit nel formato binario di Android, in Base64. */
    static String chiave(RSAPublicKey k) {
        BigInteger n = k.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        BigInteger rr = BigInteger.ONE.shiftLeft(4096).mod(n);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(r32.subtract(n.modInverse(r32)).intValue());
        b.put(rovescia(n)).put(rovescia(rr)).putInt(k.getPublicExponent().intValue());
        return Base64.getEncoder().encodeToString(b.array());
    }

    private static byte[] rovescia(BigInteger v) {
        byte[] g = v.toByteArray(), l = new byte[256];
        for (int i = 0; i < l.length && i < g.length; i++) l[i] = g[g.length - 1 - i];
        return l;
    }
}
