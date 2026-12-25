package it.quadrante.orologio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import io.github.escosis.hwtfaceswap.protocol.Core;

/** Notifica per l'orologio (02/01), nel formato usato da Gadgetbridge e provato da HuaSideload su GT 3 SE. */
public final class Messaggi {

    public static final int SERVIZIO = 2, COMANDO = 1;
    private static final int TITOLO = 3, MITTENTE = 2, TESTO = 1;

    private Messaggi() { }

    public static byte[] notifica(int numero, String titolo, String mittente, String testo, String pacchetto, long adesso)
            throws IOException {
        byte[] voci = unisci(voce(TITOLO, titolo, 120), voce(MITTENTE, mittente, 60), voce(TESTO, testo, 480));
        int s = (int) (adesso / 1000);
        return unisci(
                Core.tlv(0x01, new byte[]{(byte) (numero >> 8), (byte) numero}),
                Core.tlv(0x02, new byte[]{0x7F}), // notifica di un'app
                Core.tlv(0x03, new byte[]{1}),
                Core.tlv(0x84, Core.tlv(0x8C, voci)),
                Core.tlv(0x11, taglia(pacchetto, 127)),
                Core.tlv(0x15, new byte[]{(byte) (s >> 24), (byte) (s >> 16), (byte) (s >> 8), (byte) s}));
    }

    private static byte[] voce(int tipo, String testo, int massimo) throws IOException {
        byte[] t = taglia(testo, massimo);
        byte[] v = unisci(Core.tlv(0x0E, new byte[]{(byte) tipo}), Core.tlv(0x0F, new byte[]{2}));
        return Core.tlv(0x8D, t.length == 0 ? v : unisci(v, Core.tlv(0x10, t)));
    }

    /** Primi byte UTF-8 senza spezzare un carattere. */
    static byte[] taglia(String s, int massimo) {
        byte[] b = (s == null ? "" : s).getBytes(StandardCharsets.UTF_8);
        if (b.length <= massimo) return b;
        int n = massimo;
        while (n > 0 && (b[n] & 0xC0) == 0x80) n--;
        return java.util.Arrays.copyOf(b, n);
    }

    private static byte[] unisci(byte[]... parti) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parti) o.write(p, 0, p.length);
        return o.toByteArray();
    }
}
