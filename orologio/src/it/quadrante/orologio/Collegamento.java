package it.quadrante.orologio;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

import org.json.JSONException;

import it.quadrante.comune.Canale;
import it.quadrante.comune.Dati;

/** Cerca il telefono fra i dispositivi già associati e gli chiede i dati. Usare da un solo thread. */
final class Collegamento {

    private static final long ATTESA_MS = 12_000;

    private BluetoothSocket canale;
    /** Indirizzo dell'ultimo telefono che ha risposto: viene provato per primo. */
    String preferito;

    Dati dati() throws IOException {
        try {
            return Dati.daJson(chiedi(Canale.DATI));
        } catch (JSONException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    String chiedi(int richiesta) throws IOException {
        if (canale != null) {
            try {
                return scambia(richiesta);
            } catch (IOException e) {
                chiudi(); // il telefono si era allontanato: si riprova da capo
            }
        }
        BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        if (bt == null) throw new IOException("Bluetooth non disponibile");
        if (!bt.isEnabled()) throw new IOException("Bluetooth spento");
        List<BluetoothDevice> candidati = new ArrayList<>();
        for (BluetoothDevice d : bt.getBondedDevices()) {
            if (d.getAddress().equals(preferito)) candidati.add(0, d);
            else candidati.add(d);
        }
        if (candidati.isEmpty()) throw new IOException("Nessun telefono associato");
        IOException ultimo = null;
        for (BluetoothDevice d : candidati) {
            try {
                canale = d.createRfcommSocketToServiceRecord(Canale.SERVIZIO);
                Timer t = sveglia();
                try {
                    canale.connect();
                } finally {
                    t.cancel();
                }
                String risposta = scambia(richiesta);
                preferito = d.getAddress();
                return risposta;
            } catch (IOException e) {
                ultimo = e;
                chiudi();
            }
        }
        throw new IOException("Telefono non raggiungibile", ultimo);
    }

    void chiudi() {
        BluetoothSocket s = canale;
        canale = null;
        if (s == null) return;
        try {
            s.close();
        } catch (IOException ignorata) {
            // già chiuso
        }
    }

    private String scambia(int richiesta) throws IOException {
        Timer t = sveglia();
        try {
            Canale.chiedi(canale.getOutputStream(), richiesta);
            return Canale.leggiRisposta(canale.getInputStream());
        } finally {
            t.cancel();
        }
    }

    /** connect() e read() Bluetooth non hanno un tempo massimo: chiudere il canale li sblocca. */
    private Timer sveglia() {
        final BluetoothSocket s = canale;
        Timer t = new Timer(true);
        t.schedule(new TimerTask() {
            @Override
            public void run() {
                try {
                    s.close();
                } catch (IOException ignorata) {
                    // già chiuso
                }
            }
        }, ATTESA_MS);
        return t;
    }
}
