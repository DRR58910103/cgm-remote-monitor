package it.quadrante.orologio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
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
 * Il GT 3 Pro aggiunge la foto a quelle che ha già, fino a 20, e toccandolo mostra le altre: glicemie vecchie.
 * Perciò dopo ogni invio si tolgono, e si rilegge l'elenco per sapere se è riuscito.
 * Comandi e formato dell'immagine ricavati da HuaSideload (AGPL-3.0), provato dal suo autore su GT 3 SE;
 * elenco, cancellazione e applicazione da joyofit (AGPL-3.0), che descrive Huawei Health con un Watch Fit 4 Pro.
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
    /** Dato scritto dall'orologio sotto l'ora: niente, oppure quello di fabbrica, i passi. */
    private static final int NIENTE = 8, DI_FABBRICA = 0;
    private static final String FATTO = "Quadrante aggiornato";
    private static final int TIPO_FOTO = 3;
    private static final long PAZIENZA = 45_000, PAZIENZA_PULIZIA = 4_000;

    /** Modi di togliere le foto vecchie, dal più semplice: quale valga su questo orologio non è documentato, si prova. */
    public static final int ELENCO = 0, UNA_ALLA_VOLTA = 1, COME_HEALTH = 2, SVUOTA = 3, NESSUNO = 4;

    /** Motivo già scritto per chi legge. */
    private static final class Rifiuto extends IOException {
        Rifiuto(String motivo) {
            super(motivo);
        }
    }

    private enum Fase { FERMO, LEGGO, ANNUNCIO, ATTESA, CARICO, SVUOTO, TOLGO, APPLICO, CONTO }

    private final Filo filo;
    private Fase fase = Fase.FERMO;
    private Immagine immagine;
    private String nome = "";
    private Esito esito;
    private int turno;

    // Pulizia della Galleria
    private List<String> elenco = new ArrayList<>();
    private boolean pulisci, consegnata, pulendo, rimandata;
    private int modo, prima;
    /** Foto rimaste nella Galleria dopo l'ultimo invio, -1 se l'orologio non l'ha detto. */
    public int inGalleria = -1;
    /** Che cosa è successo alla Galleria, per la diagnosi. */
    public String galleria = "";

    // Impostazioni lette dall'orologio, da restituire uguali
    private int posizione = 1, stileOra, valore, tipoImmagine = 2, formato = -1;
    private int coloreStile, misuraOra;
    private byte[] coloreOra = new byte[0], coloreSfondo = new byte[0];

    /** Se vero l'orologio non scrive niente sotto l'ora: i passi sono già nell'immagine. */
    public boolean senzaDato;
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

    /** Modo di pulire da usare la prossima volta: quello riuscito, o il successivo se non ha funzionato. */
    public int modo() {
        return modo;
    }

    /**
     * @param pulisci se lasciare nella Galleria soltanto questa immagine
     * @param modo    da quale modo cominciare
     */
    public void invia(Immagine i, boolean pulisci, int modo, Esito e) {
        if (occupato()) {
            e.fatto(false, "Invio precedente ancora in corso");
            return;
        }
        immagine = i;
        esito = e;
        this.pulisci = pulisci;
        this.modo = modo;
        inGalleria = -1;
        galleria = "";
        prima = 0;
        richieste.clear();
        file = null;
        caricata = consegnata = pulendo = rimandata = false;
        conferma = "";
        try {
            leggi(Fase.LEGGO);
        } catch (IOException x) {
            chiudi(false, "Collegamento perso: " + Core.code(x));
        }
    }

    private void leggi(Fase f) throws IOException {
        passa(f);
        filo.controllo(QUADRANTI, 0x08, unisci(tlv(1), tlv(2), tlv(3), tlv(4), tlv(8), tlv(9)));
    }

    public void interrotto(String motivo) {
        if (occupato()) rinuncia(motivo);
    }

    /** L'immagine già consegnata resta un invio riuscito, anche se la pulizia non è arrivata in fondo. */
    private void rinuncia(String motivo) {
        if (!consegnata) {
            chiudi(false, motivo);
            return;
        }
        galleria += ", interrotta";
        if (pulendo) modo = Math.min(modo + 1, NESSUNO);
        chiudi(true, FATTO);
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
            else if (servizio == QUADRANTI && comando == 0x08 && fase == Fase.CONTO) conta(c);
            else if (servizio == QUADRANTI && comando == 0x09 && fase == Fase.SVUOTO) annuncia();
            else if (servizio == QUADRANTI && comando == 0x09 && fase == Fase.TOLGO) tolte(c);
            else if (servizio == QUADRANTI && comando == 0x03 && fase == Fase.APPLICO) leggi(Fase.CONTO);
            else if (servizio == QUADRANTI && comando == 0x09 && fase == Fase.ANNUNCIO) {
                if (errore(c) != OK) throw new Rifiuto("L'orologio ha rifiutato la nuova immagine (" + errore(c) + ")");
                passa(Fase.ATTESA);
            } else if (servizio == QUADRANTI && comando == 0x05 && caricata) {
                // L'orologio annuncia di aver cambiato la foto: non serve aspettare oltre.
                conferma = Core.hex(corpo);
                concludi(400);
            } else if (servizio == FILE && fase == Fase.CARICO) caricamento(comando, c);
        } catch (IOException x) {
            rinuncia(x instanceof Rifiuto ? x.getMessage()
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
        TlvView.Part lista = TlvView.first(c, 0x84);
        TlvView.Part una = lista == null ? null : TlvView.first(TlvView.decode(lista.value), 0x85);
        if (una != null) {
            List<TlvView.Part> f = TlvView.decode(una.value);
            coloreStile = numero(f, 0x0E, 0);
            misuraOra = numero(f, 0x29, 0);
            coloreOra = valore(f, 0x0F);
            coloreSfondo = valore(f, 0x10);
        }
        // Stile 6 = solo foto, senza ora: con un dato che invecchia l'ora deve sempre esserci.
        if (stileOra == 6) stileOra = 0;
        descrizione = "tipo=" + tipoImmagine + " formato=" + formato + " posizione=" + posizione + " stile=" + stileOra
                + " valore=" + valore + " massimo=" + numero(c, 1, 0);
        elenco = foto(c);
        galleria = elenco.size() + " foto";
        if (elenco.size() > 1) galleria += " (da " + senzaPng(Collections.min(elenco)) + " a " + senzaPng(Collections.max(elenco)) + ")";
        if (pulisci && modo == SVUOTA && !elenco.isEmpty()) {
            passa(Fase.SVUOTO);
            salva(new ArrayList<>());
        } else {
            annuncia();
        }
    }

    private void annuncia() throws IOException {
        nome = new SimpleDateFormat("yyyyMMddHHmmssSSS", Locale.ROOT).format(new Date()) + ".png";
        consegnata = false;
        passa(Fase.ANNUNCIO);
        salva(Collections.singletonList(nome));
    }

    /** Manda all'orologio l'elenco delle foto della Galleria con le impostazioni lette da lui. */
    private void salva(List<String> nomi) throws IOException {
        byte[] foto = new byte[0];
        for (int i = 0; i < nomi.size(); i++) {
            foto = unisci(foto, tlv(0x83, unisci(tlv(4, i), tlv(5, nomi.get(i).getBytes(StandardCharsets.UTF_8)),
                    tlv(0x0A, 1), // sul GT 3 Pro mette data, ora e dato in basso: vedi Stile.SOPRA_ORA
                    tlv(0x0B, 0), tlv(0x0C, coloreStile), tlv(0x0D, coloreOra), tlv(0x0E, coloreSfondo),
                    tlv(0x29, misuraOra), tlv(0x15, 0), tlv(0x16, 0), tlv(0x17, 0), tlv(0x1C, 0))));
        }
        filo.controllo(QUADRANTI, 0x09, unisci(tlv(1, nomi.size()), nomi.isEmpty() ? foto : tlv(0x82, foto), tlv(6, posizione),
                tlv(7, stileOra), tlv(9, senzaDato ? NIENTE : valore == NIENTE ? DI_FABBRICA : valore), tlv(0x0F, 0), tlv(0x10, 0), tlv(0x1C, 0)));
    }

    private static List<String> foto(List<TlvView.Part> c) throws IOException {
        List<String> l = new ArrayList<>();
        TlvView.Part e = TlvView.first(c, 0x84);
        if (e == null) return l;
        for (TlvView.Part f : TlvView.decode(e.value))
            if (f.tag == 0x85) l.add(new String(valore(TlvView.decode(f.value), 7), StandardCharsets.UTF_8));
        return l;
    }

    private static String senzaPng(String s) {
        return s.replaceAll("[^0-9A-Za-z_-].*", "");
    }

    // ---- pulizia della Galleria ----

    /** L'orologio ha detto quali foto ha adesso: se ce n'è una sola si è finito, altrimenti si prova a togliere le altre. */
    private void conta(List<TlvView.Part> c) throws IOException {
        elenco = foto(c);
        int n = elenco.size();
        galleria += (pulendo ? ", modo " + modo + ": " : ", poi ") + n;
        inGalleria = n;
        if (pulendo && !elenco.contains(nome) && !rimandata) {
            // È sparita anche la foto giusta: la si rimanda subito.
            rimandata = true;
            if (modo != SVUOTA || n > 0) modo = n == 0 ? SVUOTA : modo + 1;
            pulendo = false;
            annuncia();
            return;
        }
        if (n <= 1 || !pulisci) {
            chiudi(true, FATTO);
            return;
        }
        if (pulendo && n >= prima) modo++;
        if (modo >= NESSUNO) {
            modo = NESSUNO;
            chiudi(true, FATTO);
            return;
        }
        prima = n;
        pulendo = true;
        List<String> restano = new ArrayList<>();
        if (modo == UNA_ALLA_VOLTA) {
            // Come Huawei Health quando si tocca la croce su una foto: l'elenco intero meno la più vecchia.
            restano.addAll(elenco);
            restano.remove(nome);
            restano.remove(Collections.min(restano));
            restano.add(nome);
        } else if (modo != SVUOTA) {
            restano.add(nome);
        }
        passa(Fase.TOLGO);
        salva(restano);
    }

    private void tolte(List<TlvView.Part> c) throws IOException {
        if (errore(c) == OK && numero(c, 8, 0) > 0) {
            passa(Fase.ATTESA); // rivuole il file
        } else if (modo == COME_HEALTH && !conferma.isEmpty()) {
            List<TlvView.Part> q = TlvView.decode(Core.unhex(conferma));
            byte[] chi = unisci(tlv(1, valore(q, 1)), tlv(2, valore(q, 2)));
            filo.controllo(QUADRANTI, 0x05, unisci(chi, tlv(0x7F, quattro(OK))));
            passa(Fase.APPLICO);
            filo.controllo(QUADRANTI, 0x03, unisci(chi, tlv(3, 1)));
        } else {
            leggi(Fase.CONTO);
        }
    }

    /** L'orologio chiede un file per nome: può farlo anche prima di confermare l'annuncio. */
    private void richiestaFile(byte[] corpo) throws IOException {
        List<TlvView.Part> c = TlvView.decode(corpo);
        String chiesto = new String(valore(c, 1), StandardCharsets.UTF_8);
        int tipo = numero(c, 2, TIPO_FOTO);
        if (!occupato() || !chiesto.equals(nome)) {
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

        caricata = consegnata = false;
        file = risorsa == 1 || tipoImmagine != 2 ? immagine.png() : immagine.bin(formato);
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
                caricata = true;
                // Può chiedere subito anche la seconda copia (PNG): si aspetta un attimo.
                if (richieste.isEmpty()) concludi(2_500);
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
            if (turno != mio || fase != Fase.ATTESA) return;
            consegnata = true;
            try {
                leggi(Fase.CONTO);
            } catch (IOException x) {
                rinuncia("");
            }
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
            if (turno == mio && fase == f) rinuncia(f == Fase.ATTESA ? "L'orologio non ha chiesto l'immagine"
                    : "L'orologio non risponde");
        }, consegnata || f == Fase.SVUOTO ? PAZIENZA_PULIZIA : PAZIENZA);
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
