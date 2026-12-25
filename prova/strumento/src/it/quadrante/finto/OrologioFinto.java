package it.quadrante.finto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.escosis.hwtfaceswap.protocol.Core;
import io.github.escosis.hwtfaceswap.protocol.CryptoSession;
import io.github.escosis.hwtfaceswap.protocol.FrameCodec;
import io.github.escosis.hwtfaceswap.protocol.HuaweiCrypto;
import io.github.escosis.hwtfaceswap.protocol.MiniJson;
import io.github.escosis.hwtfaceswap.protocol.TlvView;
import io.github.escosis.hwtfaceswap.transport.LinkChannel;

/**
 * Orologio simulato: abbinamento con codice, sessione cifrata, quadrante Galleria e ricezione file.
 * Segue la descrizione del protocollo usata dall'app: dimostra che l'app la rispetta, non che un
 * GT 3 Pro vero si comporti così.
 */
public final class OrologioFinto implements LinkChannel {

    /** Quello che l'orologio ricorda fra un collegamento e l'altro, e come si comporta. */
    public static final class Memoria {
        public final List<byte[]> immagini = Collections.synchronizedList(new ArrayList<>());
        public final List<String> anomalie = Collections.synchronizedList(new ArrayList<>());
        public volatile int collegamenti, tipoImmagine = 2, opzione = -1, erroreFile, unita = 3000, finestra = 40_000;
        /** L'orologio vuole il file prima di confermare la nuova foto. */
        public volatile boolean chiedePrima;
        /** Dopo il .bin chiede anche la copia PNG. */
        public volatile boolean chiedePng;
        /** Cade una volta a metà del prossimo file. */
        public volatile boolean cadeAMeta;
        public volatile boolean senzaCifratura;
        public volatile boolean annuncia = true;
        /** Abbinamento HiChain, quello del GT 3 SE; altrimenti la versione "Lite". */
        public volatile boolean hichain = true;
        /** Chiave rilasciata all'app: null se l'orologio non la riconosce più. */
        public volatile byte[] chiave;
        public volatile int codiciChiesti;
        /** Huawei Health è in funzione sul telefono; collegata; o tanto ostinata da non cedere mai il posto. */
        public volatile boolean healthViva, healthCollegata, healthOstinata;
        public volatile boolean collegato;
        public volatile int rifiuti;
        public final List<String> notifiche = Collections.synchronizedList(new ArrayList<>());
        /** Come il GT 3 Pro vero: una foto nuova si aggiunge alle altre, fino a 20. */
        public final List<String> galleria = Collections.synchronizedList(new ArrayList<>(Collections.singletonList("vecchia.png")));
        public volatile OrologioFinto attuale;
        /**
         * Che cosa gli fa togliere le foto fuori elenco: 0 un elenco senza foto nuove, 1 solo una per volta, 2 lo stesso
         * elenco ma applicato con 27/03, 3 solo l'elenco vuoto, 4 niente. Non si sa quale sia il GT 3 Pro vero.
         */
        public volatile int toglie;
        /** Quante volte gli hanno chiesto i passi, se non risponde e che dato scrive sotto l'ora (8: niente). */
        public volatile int passiChiesti, datoSotto = 8;
        public volatile boolean senzaPassi;
        /** Difetti possibili: sparisce anche la foto giusta; il comando di togliere resta senza risposta; cade il collegamento. */
        public volatile boolean toglieTutto, muto, cadePulendo;
    }

    private final Memoria m;
    private final long epoca;
    private final boolean ble;
    private final Listener l;
    private final ExecutorService filo = Executors.newSingleThreadExecutor();
    private final FrameCodec.Decoder arrivo = new FrameCodec.Decoder();
    private final SecureRandom caso = new SecureRandom();
    private final byte[] nonce = new byte[16];
    private final byte[] codice = "482913".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ID = "b1946ac92492d2347c6235b4d2611184".getBytes();
    private byte[] chiaveScambio, idApp, psk, saleApp, saleMio, chiaveIso, nuovaChiave;
    private CryptoSession sessione;
    private volatile boolean chiuso;

    private String nome;
    private byte[] file, impronta;
    private int ricevuti, fineFinestra, sequenza;
    private boolean secondaCopia;
    private List<String> daApplicare;

    public OrologioFinto(Memoria m, long epoca, boolean ble, Listener l) {
        this.m = m;
        this.ble = ble;
        this.epoca = epoca;
        this.l = l;
        caso.nextBytes(nonce);
    }

    @Override
    public void connect() {
        if (ble || m.healthOstinata || m.healthCollegata) {
            // Come nel registro del GT 3 Pro vero: il primo tentativo cade, ma toglie il posto a Huawei Health.
            m.healthCollegata = m.healthOstinata;
            m.rifiuti++;
            filo.execute(() -> l.onFailure(epoca, ble ? "GATT_TIMEOUT_CONNECT" : "RFCOMM_CONNECT_FAILED phase=CONNECT"));
            return;
        }
        m.collegamenti++;
        m.collegato = true;
        m.attuale = this;
        filo.execute(() -> l.onOpen(epoca, "HUAWEI WATCH GT 3 Pro-F1A"));
    }

    @Override
    public void send(List<byte[]> pacchetti, int mtu, int intervallo) throws IOException {
        if (chiuso) throw new IOException("TRANSPORT_CLOSED");
        List<byte[]> copia = new ArrayList<>(pacchetti);
        filo.execute(() -> {
            for (byte[] b : copia) {
                if (chiuso) return;
                try {
                    int errori = arrivo.errors();
                    for (FrameCodec.Packet p : arrivo.receive(b, System.currentTimeMillis())) tratta(p.service, p.command, p.body());
                    if (arrivo.errors() != errori) m.anomalie.add("pacchetto rovinato: " + arrivo.lastError());
                } catch (Exception e) {
                    m.anomalie.add("messaggio non valido: " + e);
                }
            }
        });
    }

    @Override
    public void close() {
        if (!chiuso && m.attuale == this && m.collegato) libero();
        chiuso = true;
        filo.shutdown();
    }

    public void cade() {
        if (chiuso) return;
        chiuso = true;
        libero();
        l.onFailure(epoca, "RFCOMM_EOF phase=READ");
    }

    /** Appena l'orologio è libero Huawei Health si ricollega e, per farlo, sostituisce la chiave dell'app. */
    private void libero() {
        m.collegato = false;
        if (!m.healthViva) return;
        m.healthCollegata = true;
        m.chiave = null;
    }

    // ---- messaggi ----

    private void tratta(int s, int c, byte[] corpo) throws Exception {
        if (s == 0x28 && c == 0x06 && m.senzaCifratura) {
            pezzo(corpo);
            return;
        }
        if (sessione != null) {
            if (!CryptoSession.wrapped(corpo)) {
                m.anomalie.add(String.format("messaggio in chiaro %02X/%02X", s, c));
                return;
            }
            corpo = sessione.open(corpo);
        }
        if (s == 0x28 && c == 0x06) {
            pezzo(corpo);
            return;
        }
        List<TlvView.Part> f = TlvView.decode(corpo);
        if (s == 0x01) base(c, f);
        else if (s == 0x02 && c == 1) notifica(f);
        else if (s == 0x07 && c == 0x03) {
            m.passiChiesti++;
            if (!m.senzaPassi) rispondi(7, 3, tlv(0x81, unisci(tlv(0x83, unisci(tlv(4, 1), tlv(5, quattro(5_000)), tlv(6, due(200)))),
                    tlv(0x83, unisci(tlv(4, 2), tlv(5, quattro(581)))))));
        } else if (s == 0x27) quadranti(c, f);
        else if (s == 0x28) file(c, f);
        else if (s == 0x1A) m.anomalie.add("inviato un ID account");
        else rispondi(s, c, ok());
    }

    private void notifica(List<TlvView.Part> f) throws Exception {
        if (file != null && ricevuti < file.length) m.anomalie.add("notifica durante un invio");
        StringBuilder b = new StringBuilder(new String(valore(f, 0x11)));
        for (TlvView.Part v : TlvView.decode(valore(TlvView.decode(valore(f, 0x84)), 0x8C)))
            b.append('|').append(new String(valore(TlvView.decode(v.value), 0x10), StandardCharsets.UTF_8));
        m.notifiche.add(b.toString());
        rispondi(2, 1, ok());
    }

    private void base(int c, List<TlvView.Part> f) throws Exception {
        switch (c) {
            case 0x01:
                rispondi(1, c, unisci(tlv(1, 1), tlv(2, due(4096)), tlv(3, due(990)), tlv(4, due(0)),
                        tlv(5, unisci(due(3), nonce)), tlv(7, 1), tlv(8, 1), tlv(9, 0), tlv(0x0C, 1)));
                break;
            case 0x16:
                rispondi(1, c, tlv(1, 1));
                break;
            case 0x33:
                idApp = valore(f, 5);
                rispondi(1, c, m.hichain ? unisci(tlv(1, 1), tlv(5, new String(new char[8]).replace("\0", "0A1B2C3D").getBytes())) : unisci(tlv(1, 0), tlv(2, 1)));
                break;
            case 0x28:
                hichain(f);
                break;
            case 0x2C:
                m.codiciChiesti++;
                byte[] iv = new byte[16];
                caso.nextBytes(iv);
                rispondi(1, c, unisci(tlv(1, HuaweiCrypto.aesGcmEncrypt(HuaweiCrypto.pinMagic(3), iv, codice, null)), tlv(2, iv)));
                break;
            case 0x13:
                byte[] v = valore(f, 2), n = unisci(nonce, Arrays.copyOfRange(v, 2, 18));
                byte[] p = HuaweiCrypto.pinBase(codice), k = HuaweiCrypto.pinMagic(3), radice = new byte[16];
                for (int i = 0; i < 16; i++) radice[i] = (byte) (p[i] ^ k[i]);
                byte[] a = deriva(unisci(radice, new byte[]{1, 0}), n), b = deriva(unisci(radice, new byte[]{1, 16}), n);
                if (!Arrays.equals(valore(f, 1), HuaweiCrypto.hmac(a, n))) throw new IOException("prova del codice errata");
                chiaveScambio = Arrays.copyOf(a, 16);
                rispondi(1, c, tlv(1, HuaweiCrypto.hmac(b, n)));
                break;
            case 0x0F:
                rispondi(1, c, unisci(tlv(1, 0), tlv(9, quattro(7))));
                break;
            case 0x0E:
                byte[] chiave = HuaweiCrypto.aesGcmDecrypt(chiaveScambio, valore(f, 7), valore(f, 6), null);
                rispondi(1, c, ok());
                sessione = new CryptoSession(chiave, 1, 1, 100, caso);
                break;
            case 0x02:
                byte[] si = new byte[valore(f, 1).length];
                Arrays.fill(si, (byte) 1);
                rispondi(1, c, tlv(2, si));
                break;
            case 0x03:
                ByteArrayOutputStream r = new ByteArrayOutputStream();
                int servizio = 0;
                for (TlvView.Part q : TlvView.decode(valore(f, 0x81))) {
                    if (q.tag == 2) servizio = q.value[0];
                    if (q.tag != 3) continue;
                    byte[] tutti = new byte[q.value.length];
                    Arrays.fill(tutti, (byte) 1);
                    r.write(tlv(2, servizio));
                    r.write(tlv(4, tutti));
                }
                rispondi(1, c, tlv(0x81, r.toByteArray()));
                break;
            case 0x37:
                byte[] bit = new byte[32];
                Arrays.fill(bit, (byte) 0xFF);
                rispondi(1, c, tlv(1, bit));
                break;
            case 0x07:
                rispondi(1, c, unisci(tlv(7, "4.0.0.120(C00M08)".getBytes()), tlv(9, "ABC123".getBytes()), tlv(0x0A, "FRG-B19".getBytes())));
                break;
            case 0x08:
                rispondi(1, c, tlv(1, 78));
                break;
            case 0x30:
                m.anomalie.add("accettate condizioni a nome dell'utente");
                break;
            default:
                rispondi(1, c, ok());
        }
    }

    /** I quattro passi descritti da HuaSideload, visti dal lato dell'orologio; operazione 1 = abbina, 2 = apri sessione. */
    private void hichain(List<TlvView.Part> f) throws Exception {
        Map<String, Object> msg = MiniJson.parseObject(valore(f, 1));
        @SuppressWarnings("unchecked") Map<String, Object> p = (Map<String, Object>) msg.get("payload");
        int op = valore(f, 2)[0], passo = ((Long) msg.get("message")).intValue() & 0x0F;
        if (op == 2 != ((Long) msg.get("message") & 0x10) > 0) m.anomalie.add("operazione e messaggio discordi");
        if (passo == 1) {
            if (op == 2 && m.chiave == null) {
                rispondi(1, 0x28, unisci(tlv(1, "{\"groupErrorMsg\":4098}\0".getBytes()), tlv(4, 0)));
                return;
            }
            byte[] base = op == 2 ? m.chiave : MessageDigest.getInstance("SHA-256").digest(Core.hex(codice).toUpperCase().getBytes());
            psk = mac(base, esa(p, "seed"));
            saleApp = esa(p, "isoSalt");
            saleMio = new byte[16];
            caso.nextBytes(saleMio);
            if (!Arrays.equals(esa(p, "peerAuthId"), idApp)) m.anomalie.add("identità diversa da quella dichiarata");
            json(1, op, "\"isoSalt\":\"" + Core.hex(saleMio) + "\",\"peerAuthId\":\"" + Core.hex(ID) + "\",\"token\":\""
                    + Core.hex(mac(psk, unisci(saleMio, saleApp, idApp, ID))) + "\"");
        } else if (passo == 2) {
            if (!Arrays.equals(esa(p, "token"), mac(psk, unisci(saleApp, saleMio, ID, idApp)))) throw new IOException("token dell'app errato");
            byte[] prk = mac(unisci(saleApp, saleMio), psk);
            chiaveIso = mac(prk, unisci("hichain_iso_session_key".getBytes(), new byte[]{1}));
            json(2, op, "\"returnCodeMac\":\"" + Core.hex(mac(psk, new byte[4])) + "\"");
        } else if (p.containsKey("encData")) {
            byte[] sfida = gcm(false, esa(p, "nonce"), esa(p, "encData"), "hichain_iso_exchange".getBytes()), n = new byte[12];
            nuovaChiave = new byte[16];
            caso.nextBytes(nuovaChiave);
            caso.nextBytes(n);
            json(3, op, "\"nonce\":\"" + Core.hex(n) + "\",\"encAuthToken\":\"" + Core.hex(gcm(true, n, nuovaChiave, sfida)) + "\"");
        } else {
            if (!Arrays.equals(new byte[4], gcm(false, esa(p, "nonce"), esa(p, "encResult"), "hichain_iso_result".getBytes())))
                throw new IOException("esito errato");
            rispondi(1, 0x28, unisci(tlv(1, "ok".getBytes()), tlv(4, 1)));
            if (op == 1) m.chiave = nuovaChiave;
            else sessione = new CryptoSession(mac(mac(unisci(saleApp, saleMio), chiaveIso),
                    unisci("hichain_return_key".getBytes(), new byte[]{1})), 1, 1, 100, caso);
        }
    }

    private void json(int passo, int op, String campi) throws IOException {
        // Come i messaggi veri, finisce con uno zero.
        rispondi(1, 0x28, unisci(tlv(1, ("{\"authForm\":0,\"payload\":{" + campi + "},\"message\":" + (0x8000 | passo | (op == 2 ? 0x10 : 0))
                + "}\0").getBytes()), tlv(4, 0)));
    }

    private byte[] gcm(boolean cifra, byte[] n, byte[] dati, byte[] aad) throws Exception {
        javax.crypto.Cipher k = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        k.init(cifra ? 1 : 2, new javax.crypto.spec.SecretKeySpec(chiaveIso, "AES"), new javax.crypto.spec.GCMParameterSpec(128, n));
        k.updateAAD(aad);
        return k.doFinal(dati);
    }

    private static byte[] mac(byte[] chiave, byte[] dati) throws Exception {
        javax.crypto.Mac k = javax.crypto.Mac.getInstance("HmacSHA256");
        k.init(new javax.crypto.spec.SecretKeySpec(chiave, "HmacSHA256"));
        return k.doFinal(dati);
    }

    private static byte[] esa(Map<String, Object> p, String campo) throws IOException {
        return Core.unhex((String) p.get(campo));
    }

    private void quadranti(int c, List<TlvView.Part> f) throws Exception {
        if (c == 0x08) {
            byte[] elenco = new byte[0];
            List<String> g = new ArrayList<>(m.galleria);
            for (int i = 0; i < g.size(); i++) {
                byte[] foto = unisci(tlv(6, i), tlv(7, g.get(i).getBytes()));
                if (i == 0) foto = unisci(foto, tlv(0x0C, 2), tlv(0x0D, 0), tlv(0x0E, 3),
                        tlv(0x0F, "#FFFFFF".getBytes()), tlv(0x10, "#000000".getBytes()), tlv(0x29, 1));
                elenco = unisci(elenco, tlv(0x85, foto));
            }
            byte[] r = unisci(tlv(1, 20), tlv(3, m.tipoImmagine), tlv(0x84, elenco), tlv(8, 1), tlv(9, 6), tlv(0x0A, m.datoSotto));
            rispondi(0x27, c, m.opzione < 0 ? r : unisci(r, tlv(0x0B, m.opzione)));
        } else if (c == 0x09) {
            List<String> chieste = new ArrayList<>();
            byte[] elenco = valore(f, 0x82);
            for (TlvView.Part q : elenco == null ? new ArrayList<TlvView.Part>() : TlvView.decode(elenco)) {
                List<TlvView.Part> una = TlvView.decode(q.value);
                if (valore(una, 4)[0] != chieste.size()) m.anomalie.add("ordine delle foto");
                if (valore(una, 0x0A)[0] != 1) m.anomalie.add("ora non in alto");
                if (valore(una, 0x0C)[0] != 3 && !m.toglieTutto) m.anomalie.add("stile dell'ora cambiato");
                chieste.add(new String(valore(una, 5), StandardCharsets.UTF_8));
            }
            if (valore(f, 1)[0] != chieste.size()) m.anomalie.add("numero delle foto");
            if (valore(f, 7)[0] == 6) m.anomalie.add("foto senza ora");
            m.datoSotto = valore(f, 9)[0];
            List<String> nuove = new ArrayList<>(chieste);
            nuove.removeAll(m.galleria);
            if (nuove.isEmpty()) {
                if (m.muto) return;
                if (m.cadePulendo) {
                    m.cadePulendo = false;
                    cade();
                    return;
                }
                if (m.toglieTutto) m.galleria.clear();
                else if (m.toglie == 2) daApplicare = chieste;
                else if (m.toglie == 0 && !chieste.isEmpty() || m.toglie == 1 && chieste.size() == m.galleria.size() - 1 || m.toglie == 3 && chieste.isEmpty())
                    m.galleria.retainAll(chieste);
                rispondi(0x27, c, unisci(ok(), tlv(8, 0)));
                return;
            }
            nome = nuove.get(0);
            if (nuove.size() > 1) m.anomalie.add("più foto nuove");
            if (!nome.matches("[0-9]{17}\\.png")) m.anomalie.add("nome foto " + nome);
            secondaCopia = false;
            if (m.chiedePrima) chiedi(0);
            rispondi(0x27, c, unisci(ok(), tlv(8, 1)));
            if (!m.chiedePrima) chiedi(0);
        } else if (c == 0x03) {
            if (!"101452649".equals(new String(valore(f, 1))) || valore(f, 3)[0] != 1) m.anomalie.add("quadrante applicato sbagliato");
            if (daApplicare != null) m.galleria.retainAll(daApplicare);
            daApplicare = null;
            rispondi(0x27, c, tlv(0x7F, quattro(0)));
        } else if (c == 0x05) {
            if (!Arrays.equals(valore(f, 0x7F), quattro(100000))) m.anomalie.add("conferma 27/05");
        } else {
            m.anomalie.add("comando imprevisto 27/" + c);
        }
    }

    private void chiedi(int risorsa) throws IOException {
        rispondi(0x28, 1, unisci(tlv(1, nome.getBytes()), tlv(2, 3), tlv(5, risorsa)));
    }

    private void file(int c, List<TlvView.Part> f) throws Exception {
        switch (c) {
            case 0x01:
                if (!Arrays.equals(valore(f, 0x7F), quattro(100000))) m.anomalie.add("file rifiutato dal telefono");
                break;
            case 0x02:
                if (!nome.equals(new String(valore(f, 1)))) m.anomalie.add("nome del file diverso");
                if (valore(f, 3)[0] != 3) m.anomalie.add("tipo di file " + valore(f, 3)[0]);
                if (m.erroreFile != 0) {
                    rispondi(0x28, 2, tlv(0x7F, quattro(m.erroreFile)));
                    break;
                }
                file = new byte[(int) Core.number(valore(f, 2))];
                ricevuti = 0;
                rispondi(0x28, 2, ok());
                rispondi(0x28, 3, tlv(1, 9));
                break;
            case 0x03:
                impronta = valore(f, 3);
                byte[] r = unisci(tlv(1, 9), tlv(5, due(m.unita)));
                rispondi(0x28, 4, m.senzaCifratura ? unisci(r, tlv(9, 1)) : r);
                break;
            case 0x04:
                finestra();
                break;
            case 0x07:
                if (!secondaCopia && m.chiedePng) {
                    secondaCopia = true;
                    chiedi(1);
                }
                break;
            default:
                m.anomalie.add("comando imprevisto 28/" + c);
        }
    }

    private void finestra() throws IOException {
        int n = Math.min(m.finestra, file.length - ricevuti);
        fineFinestra = ricevuti + n;
        sequenza = 0;
        rispondi(0x28, 5, unisci(tlv(1, 9), tlv(2, quattro(ricevuti)), tlv(3, quattro(n))));
    }

    private void pezzo(byte[] b) throws Exception {
        int da = (int) Core.number(Arrays.copyOfRange(b, 2, 6)), n = b.length - 6;
        if (b[0] != 9 || (b[1] & 255) != (sequenza++ & 255) || da != ricevuti || n > m.unita || da + n > fineFinestra) {
            m.anomalie.add("pezzo fuori posto: " + da + " invece di " + ricevuti);
            return;
        }
        System.arraycopy(b, 6, file, da, n);
        ricevuti += n;
        if (m.cadeAMeta && ricevuti > file.length / 2) {
            m.cadeAMeta = false;
            cade();
            return;
        }
        if (ricevuti < fineFinestra) return;
        if (ricevuti < file.length) {
            finestra();
            return;
        }
        if (!Arrays.equals(MessageDigest.getInstance("SHA-256").digest(file), impronta)) m.anomalie.add("impronta diversa");
        m.immagini.add(file);
        if (!m.galleria.contains(nome)) m.galleria.add(nome);
        if (m.galleria.size() > 20) m.galleria.remove(0);
        rispondi(0x28, 7, unisci(tlv(1, 9), tlv(2, 1)));
        // Il GT 3 Pro vero annuncia due volte il cambio di quadrante.
        for (int i = 0; m.annuncia && i < 2; i++) rispondi(0x27, 5, unisci(tlv(1, "101452649".getBytes()), tlv(2, "2.1.9004".getBytes()), tlv(3, 4), tlv(4, 0)));
    }

    private void rispondi(int s, int c, byte[] corpo) throws IOException {
        if (chiuso) return;
        byte[] b = sessione == null ? corpo : sessione.seal(corpo);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : FrameCodec.encode(s, c, b, 400)) o.write(p);
        byte[] tutto = o.toByteArray();
        // Consegna a bocconi di misura irregolare, come fa il Bluetooth.
        for (int i = 0; i < tutto.length; ) {
            int n = Math.min(1 + caso.nextInt(300), tutto.length - i);
            l.onBytes(epoca, Arrays.copyOfRange(tutto, i, i + n));
            i += n;
        }
    }

    // ---- utilità ----

    private static byte[] deriva(byte[] chiave, byte[] n) throws Exception {
        char[] w = Core.hex(chiave).toUpperCase().toCharArray();
        return javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new javax.crypto.spec.PBEKeySpec(
                w, Core.hex(n).toUpperCase().getBytes(StandardCharsets.UTF_8), 1000, 256)).getEncoded();
    }

    private static byte[] ok() throws IOException {
        return tlv(0x7F, quattro(100000));
    }

    private static byte[] tlv(int t, int v) throws IOException {
        return Core.tlv(t, new byte[]{(byte) v});
    }

    private static byte[] tlv(int t, byte[] v) throws IOException {
        return Core.tlv(t, v);
    }

    private static byte[] due(int v) {
        return new byte[]{(byte) (v >> 8), (byte) v};
    }

    private static byte[] quattro(int v) {
        return new byte[]{(byte) (v >> 24), (byte) (v >> 16), (byte) (v >> 8), (byte) v};
    }

    private static byte[] valore(List<TlvView.Part> f, int t) {
        TlvView.Part p = TlvView.first(f, t);
        return p == null ? new byte[0] : p.value;
    }

    private static byte[] unisci(byte[]... parti) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parti) o.write(p, 0, p.length);
        return o.toByteArray();
    }
}
