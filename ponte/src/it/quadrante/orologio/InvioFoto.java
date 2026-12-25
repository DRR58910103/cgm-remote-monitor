package it.quadrante.orologio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import io.github.escosis.hwtfaceswap.protocol.Core;
import io.github.escosis.hwtfaceswap.protocol.TlvView;

/**
 * Sostituisce la foto del quadrante "Galleria" dell'orologio, come fa Huawei Health.
 *
 * Sequenza: lettura impostazioni (27/08), annuncio della nuova foto (27/09), richiesta del file da
 * parte dell'orologio (28/01), poi caricamento guidato dall'orologio (28/02…07).
 * Comandi e formato dell'immagine ricavati da HuaSideload (AGPL-3.0), provato dal suo autore su GT 3 SE.
 * Va usato da un solo thread. Non dipende da Android, così è verificabile con un orologio simulato.
 */
public final class InvioFoto {

    /** Verso l'orologio. */
    public interface Filo {
        void controllo(int servizio, int comando, byte[] corpo) throws IOException;

        void pezzo(byte[] corpo, boolean cifrato) throws IOException;

        void dopo(Runnable r, long ms);
    }

    public interface Immagine {
        byte[] bin(int formato);

        byte[] png();
    }

    public interface Esito {
        void fatto(boolean riuscito, String messaggio);
    }

    private static final int QUADRANTI = 0x27, FILE = 0x28, OK = 100000, SCONOSCIUTO = 140006;
    private static final int TIPO_FOTO = 3;
    private static final long PAZIENZA = 45_000;

    /** Motivo già scritto per chi legge. */
    private static final class Rifiuto extends IOException {
        Rifiuto(String motivo) {
            super(motivo);
        }
    }

    private enum Fase { FERMO, LEGGO, ANNUNCIO, ATTESA, CARICO }

    private final Filo filo;
    private Fase fase = Fase.FERMO;
    private Immagine[] immagini = new Immagine[0];
    private String[] nomi = new String[0];
    private boolean[] arrivate = new boolean[0];
    private Esito esito;
    private boolean contate;
    private int corrente;
    private int turno;

    // Impostazioni lette dall'orologio, da restituire uguali
    private int posizione = 1, stileOra, valore, tipoImmagine = 2, formato = -1;
    private int coloreStile, misuraOra;
    private byte[] coloreOra = new byte[0], coloreSfondo = new byte[0];

    /** Impostazioni del quadrante Galleria, per la diagnosi. */
    public String descrizione = "";
    /** Ultimo avviso di cambio quadrante dell'orologio, per la diagnosi. */
    public String conferma = "";
    private boolean caricata;

    // Caricamento in corso
    private byte[] file;
    private int idFile, unita;
    private boolean cifrato = true;
    private final ArrayDeque<byte[]> richieste = new ArrayDeque<>();

    public InvioFoto(Filo filo) {
        this.filo = filo;
    }

    public boolean occupato() {
        return fase != Fase.FERMO;
    }

    /** Quante delle foto annunciate l'orologio ha davvero preso. */
    public int prese() {
        int n = 0;
        for (boolean a : arrivate) if (a) n++;
        return n;
    }

    /**
     * Più immagini diventano più foto della Galleria, che si alternano toccando il quadrante.
     *
     * @param contate se nel primo campo dell'annuncio va il numero di foto; Huawei non lo documenta, si prova
     */
    public void invia(Immagine[] i, boolean contate, Esito e) {
        if (occupato()) {
            e.fatto(false, "Invio precedente ancora in corso");
            return;
        }
        immagini = i;
        nomi = new String[i.length];
        arrivate = new boolean[i.length];
        this.contate = contate;
        esito = e;
        richieste.clear();
        file = null;
        caricata = false;
        conferma = "";
        passa(Fase.LEGGO);
        try {
            filo.controllo(QUADRANTI, 0x08, unisci(tlv(1), tlv(2), tlv(3), tlv(4), tlv(8), tlv(9)));
        } catch (IOException x) {
            chiudi(false, "Collegamento perso: " + Core.code(x));
        }
    }

    public void interrotto(String motivo) {
        if (occupato()) chiudi(false, motivo);
    }

    /** Messaggi già decifrati dei servizi 27 e 28. */
    public void ricevi(int servizio, int comando, byte[] corpo) {
        try {
            if (servizio == FILE && comando == 0x01) {
                richiestaFile(corpo);
                return;
            }
            if (!occupato()) return;
            List<TlvView.Part> c = TlvView.decode(corpo);
            if (servizio == QUADRANTI && comando == 0x08 && fase == Fase.LEGGO) impostazioni(c);
            else if (servizio == QUADRANTI && comando == 0x09 && fase == Fase.ANNUNCIO) {
                if (errore(c) != OK) throw new Rifiuto("L'orologio ha rifiutato la nuova immagine (" + errore(c) + ")");
                passa(Fase.ATTESA);
            } else if (servizio == QUADRANTI && comando == 0x05 && caricata) {
                // L'orologio annuncia di aver cambiato la foto: non serve aspettare oltre.
                conferma = Core.hex(corpo);
                if (prese() == immagini.length) concludi(400);
            } else if (servizio == FILE && fase == Fase.CARICO) caricamento(comando, c);
        } catch (IOException x) {
            chiudi(false, x instanceof Rifiuto ? x.getMessage()
                    : x instanceof Core.Fault ? "Risposta non prevista: " + Core.code(x) : "Collegamento interrotto");
        }
    }

    private void impostazioni(List<TlvView.Part> c) throws IOException {
        if (errore(c) != OK) throw new Rifiuto("Il quadrante Galleria non è disponibile (" + errore(c) + ")");
        posizione = numero(c, 8, 1);
        stileOra = numero(c, 9, 0);
        valore = numero(c, 0x0A, 0);
        tipoImmagine = numero(c, 3, 2);
        formato = numero(c, 0x0B, -1);
        TlvView.Part elenco = TlvView.first(c, 0x84);
        TlvView.Part prima = elenco == null ? null : TlvView.first(TlvView.decode(elenco.value), 0x85);
        if (prima != null) {
            List<TlvView.Part> f = TlvView.decode(prima.value);
            coloreStile = numero(f, 0x0E, 0);
            misuraOra = numero(f, 0x29, 0);
            coloreOra = valore(f, 0x0F);
            coloreSfondo = valore(f, 0x10);
        }
        // Stile 6 = solo foto, senza ora: con un dato che invecchia l'ora deve sempre esserci.
        if (stileOra == 6) stileOra = 0;
        descrizione = "tipo=" + tipoImmagine + " formato=" + formato + " posizione=" + posizione + " stile=" + stileOra
                + " valore=" + valore + " massimo=" + numero(c, 1, 0);
        byte[] foto = new byte[0];
        long ora = System.currentTimeMillis();
        for (int i = 0; i < nomi.length; i++) {
            nomi[i] = new SimpleDateFormat("yyyyMMddHHmmssSSS", Locale.ROOT).format(new Date(ora + i)) + ".png";
            foto = unisci(foto, tlv(0x83, unisci(tlv(4, i), tlv(5, nomi[i].getBytes(StandardCharsets.UTF_8)),
                    tlv(0x0A, 1), // sul GT 3 Pro mette data, ora e dato in basso: vedi Stile.SOPRA_ORA
                    tlv(0x0B, 0), tlv(0x0C, coloreStile), tlv(0x0D, coloreOra), tlv(0x0E, coloreSfondo),
                    tlv(0x29, misuraOra), tlv(0x15, 0), tlv(0x16, 0), tlv(0x17, 0), tlv(0x1C, 0))));
        }
        passa(Fase.ANNUNCIO);
        filo.controllo(QUADRANTI, 0x09, unisci(tlv(1, contate ? nomi.length : 1), tlv(0x82, foto), tlv(6, posizione),
                tlv(7, stileOra), tlv(9, valore), tlv(0x0F, 0), tlv(0x10, 0), tlv(0x1C, 0)));
    }

    /** L'orologio chiede un file per nome: può farlo anche prima di confermare l'annuncio. */
    private void richiestaFile(byte[] corpo) throws IOException {
        List<TlvView.Part> c = TlvView.decode(corpo);
        String chiesto = new String(valore(c, 1), StandardCharsets.UTF_8);
        int tipo = numero(c, 2, TIPO_FOTO);
        int quale = Arrays.asList(nomi).indexOf(chiesto);
        if (!occupato() || quale < 0) {
            filo.controllo(FILE, 0x01, unisci(tlv(1, valore(c, 1)), tlv(2, tipo), tlv(0x7F, quattro(SCONOSCIUTO))));
            return;
        }
        if (fase == Fase.CARICO) {
            richieste.add(corpo);
            return;
        }
        int risorsa = numero(c, 5, -1);
        byte[] r = unisci(tlv(1, valore(c, 1)), tlv(2, tipo));
        if (TlvView.first(c, 5) != null) r = unisci(r, tlv(5, valore(c, 5)));
        filo.controllo(FILE, 0x01, unisci(r, tlv(0x7F, quattro(OK))));

        caricata = false;
        corrente = quale;
        file = risorsa == 1 || tipoImmagine != 2 ? immagini[quale].png() : immagini[quale].bin(formato);
        unita = 0;
        idFile = 0;
        cifrato = true;
        passa(Fase.CARICO);
        filo.controllo(FILE, 0x02, unisci(tlv(1, valore(c, 1)), tlv(2, quattro(file.length)), tlv(3, TIPO_FOTO)));
    }

    private void caricamento(int comando, List<TlvView.Part> c) throws IOException {
        passa(Fase.CARICO); // ogni messaggio rinnova l'attesa
        switch (comando) {
            case 0x02:
                if (errore(c) != OK) throw new Rifiuto(spiega(errore(c)));
                break;
            case 0x03:
                idFile = numero(c, 1, 0);
                filo.controllo(FILE, 0x03, unisci(tlv(1, idFile), tlv(3, impronta(file))));
                break;
            case 0x04:
                unita = numero(c, 5, 0);
                cifrato = numero(c, 9, 0) != 1;
                byte[] r = unisci(tlv(0x7F, quattro(OK)), tlv(1, idFile));
                filo.controllo(FILE, 0x04, cifrato ? r : unisci(r, tlv(9, 1)));
                break;
            case 0x05:
                pezzi(numero(c, 2, 0), numero(c, 3, 0));
                break;
            case 0x07:
                filo.controllo(FILE, 0x07, unisci(tlv(0x7F, quattro(OK)), tlv(1, idFile)));
                passa(Fase.ATTESA);
                caricata = arrivate[corrente] = true;
                // Può chiedere subito anche la seconda copia (PNG): si aspetta un attimo.
                if (richieste.isEmpty()) concludi(prese() < immagini.length ? 5_000 : 2_500);
                else richiestaFile(richieste.poll());
                break;
            case 0x08:
                throw new Rifiuto(spiega(errore(c)));
            default:
                break;
        }
    }

    private void concludi(long fra) {
        int mio = turno;
        filo.dopo(() -> {
            if (turno == mio && fase == Fase.ATTESA) chiudi(true, "Quadrante aggiornato");
        }, fra);
    }

    private void pezzi(int da, int quanti) throws IOException {
        if (unita <= 0 || da < 0 || quanti <= 0 || da >= file.length)
            throw new Rifiuto("Richiesta di dati non valida dall'orologio");
        int fine = (int) Math.min((long) da + quanti, file.length), numero = 0;
        for (int p = da; p < fine; p += unita) {
            int n = Math.min(unita, fine - p);
            byte[] b = new byte[n + 6];
            b[0] = (byte) idFile;
            b[1] = (byte) numero++;
            System.arraycopy(quattro(p), 0, b, 2, 4);
            System.arraycopy(file, p, b, 6, n);
            filo.pezzo(b, cifrato);
        }
    }

    private void passa(Fase f) {
        fase = f;
        int mio = ++turno;
        filo.dopo(() -> {
            if (turno == mio && fase == f) chiudi(false, f == Fase.ATTESA ? "L'orologio non ha chiesto l'immagine"
                    : "L'orologio non risponde");
        }, PAZIENZA);
    }

    private void chiudi(boolean riuscito, String messaggio) {
        fase = Fase.FERMO;
        turno++;
        file = null;
        richieste.clear();
        Esito e = esito;
        esito = null;
        if (e != null) e.fatto(riuscito, messaggio);
    }

    private static String spiega(int codice) {
        switch (codice) {
            case 140004: return "Troppi quadranti o file sull'orologio";
            case 140009: return "Spazio esaurito sull'orologio";
            default: return "Errore dell'orologio " + codice;
        }
    }

    // ---- formato dell'immagine ----

    /**
     * Pixel ARGB in uno dei tre formati dell'orologio, con le sequenze uguali compresse.
     * Senza indicazione dell'orologio si usa quello a 24 bit, l'unico che un GT 3 SE mostra.
     */
    public static byte[] codifica(int[] px, int w, int h, int formato) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(w * h);
        byte[] testa = formato == 0 ? new byte[]{0x45, 0x23, (byte) 0x88, (byte) 0x88}
                : formato == 2 ? new byte[]{0x45, 0x23, 0x65, (byte) 0xF5} : new byte[]{0x45, 0x23, (byte) 0x88, 0x08};
        o.write(testa, 0, 4);
        piccolo(o, w, 2);
        piccolo(o, h, 2);
        if (formato == 2) {
            // 16 bit: le sequenze sono contate a coppie di pixel.
            for (int i = 0; i < px.length; ) {
                int n = 1;
                while (i + n < px.length && c565(px[i + n]) == c565(px[i])) n++;
                n -= n % 2;
                if (n >= 8) {
                    piccolo(o, 0x23456789, 4);
                    piccolo(o, c565(px[i]), 2);
                    piccolo(o, c565(px[i]), 2);
                    piccolo(o, n / 2, 4);
                    i += n;
                } else {
                    piccolo(o, c565(px[i]), 2);
                    piccolo(o, i + 1 < px.length ? c565(px[i + 1]) : 0, 2);
                    i += 2;
                }
            }
            return o.toByteArray();
        }
        int byteColore = formato == 0 ? 4 : 3, segno = formato == 0 ? 0x23456789 : 0x456789;
        for (int i = 0; i < px.length; ) {
            int c = formato == 0 ? px[i] | 0xFF000000 : px[i] & 0xFFFFFF, n = 1;
            while (i + n < px.length && (px[i + n] & 0xFFFFFF) == (px[i] & 0xFFFFFF)) n++;
            if (n >= 4 || c == segno) {
                piccolo(o, segno, byteColore);
                piccolo(o, c, byteColore);
                piccolo(o, n, byteColore);
            } else {
                for (int k = 0; k < n; k++) piccolo(o, c, byteColore);
            }
            i += n;
        }
        return o.toByteArray();
    }

    private static int c565(int c) {
        return (c >> 19 & 31) << 11 | (c >> 10 & 63) << 5 | c >> 3 & 31;
    }

    private static void piccolo(ByteArrayOutputStream o, int v, int byteTotali) {
        for (int k = 0; k < byteTotali; k++) o.write(v >>> 8 * k);
    }

    // ---- TLV ----

    private static byte[] tlv(int tag) throws IOException {
        return Core.tlv(tag, new byte[0]);
    }

    private static byte[] tlv(int tag, int unByte) throws IOException {
        return Core.tlv(tag, new byte[]{(byte) unByte});
    }

    private static byte[] tlv(int tag, byte[] v) throws IOException {
        return Core.tlv(tag, v);
    }

    private static byte[] quattro(int v) {
        return new byte[]{(byte) (v >> 24), (byte) (v >> 16), (byte) (v >> 8), (byte) v};
    }

    private static byte[] unisci(byte[]... parti) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parti) o.write(p, 0, p.length);
        return o.toByteArray();
    }

    private static byte[] valore(List<TlvView.Part> c, int tag) {
        TlvView.Part p = TlvView.first(c, tag);
        return p == null ? new byte[0] : p.value;
    }

    private static int numero(List<TlvView.Part> c, int tag, int assente) throws IOException {
        TlvView.Part p = TlvView.first(c, tag);
        return p == null || p.value.length == 0 ? assente : (int) Core.number(p.value);
    }

    /** Codice d'errore del messaggio; assente o 0 valgono come riuscito. */
    private static int errore(List<TlvView.Part> c) throws IOException {
        int e = numero(c, 0x7F, OK);
        return e == 0 ? OK : e;
    }

    private static byte[] impronta(byte[] b) throws IOException {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (GeneralSecurityException e) {
            throw new java.io.UncheckedIOException(new IOException(e));
        }
    }
}
