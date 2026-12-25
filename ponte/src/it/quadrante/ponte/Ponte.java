package it.quadrante.ponte;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import android.util.Log;

import java.io.IOException;

import it.quadrante.comune.Canale;

/** Servizio in primo piano: risponde via Bluetooth alle richieste dell'orologio. */
public final class Ponte extends Service {

    private static final String CANALE_NOTIFICA = "ponte";
    private static final int ID_NOTIFICA = 1;

    static volatile boolean attivo;
    static volatile long ultimoOrologio;
    static volatile String nomeOrologio = "";
    static volatile String errore;

    private volatile boolean fermo;
    private volatile BluetoothServerSocket ascolto;

    static boolean permessoBluetooth(Context c) {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    static void avvia(Context c) {
        if (attivo || !permessoBluetooth(c)) return;
        try {
            c.startForegroundService(new Intent(c, Ponte.class));
        } catch (RuntimeException e) {
            // Android vieta l'avvio dallo sfondo se l'app è soggetta al risparmio batteria.
            errore = "Avvio in sfondo bloccato: togli le restrizioni batteria";
            Log.w(Deposito.TAG, errore, e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE_NOTIFICA, "Collegamento orologio",
                NotificationManager.IMPORTANCE_MIN));
        ApriAaps.creaCanale(nm);
        PendingIntent apri = PendingIntent.getActivity(this, 0, new Intent(this, PaginaPrincipale.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CANALE_NOTIFICA)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Ponte Quadrante attivo")
                .setContentText("Invia i dati di AAPS all'orologio via Bluetooth")
                .setContentIntent(apri)
                .setOngoing(true)
                .build();
        startForeground(ID_NOTIFICA, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        attivo = true;
        errore = null;
        new Thread(this::ascolta, "ponte-bt").start();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        fermo = true;
        attivo = false;
        chiudi(ascolto);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    private void ascolta() {
        BluetoothAdapter bt = getSystemService(BluetoothManager.class).getAdapter();
        while (!fermo) {
            try {
                if (bt == null || !bt.isEnabled()) throw new IOException("Bluetooth spento");
                // Canale cifrato: possono collegarsi solo dispositivi già associati al telefono.
                ascolto = bt.listenUsingRfcommWithServiceRecord(Canale.NOME, Canale.SERVIZIO);
                errore = null;
                while (!fermo) {
                    BluetoothSocket s = ascolto.accept();
                    new Thread(() -> servi(s), "ponte-orologio").start();
                }
            } catch (IOException | SecurityException e) {
                if (fermo) return;
                errore = e.getMessage();
                Log.w(Deposito.TAG, "Ascolto interrotto, riprovo", e);
            } finally {
                chiudi(ascolto);
            }
            pausa(10_000);
        }
    }

    private void servi(BluetoothSocket s) {
        try {
            BluetoothDevice d = s.getRemoteDevice();
            if (d.getBondState() != BluetoothDevice.BOND_BONDED) return;
            nomeOrologio = d.getName() == null ? "" : d.getName();
            // La connessione resta aperta: l'orologio può chiedere più volte finché è acceso.
            while (!fermo) {
                int richiesta = Canale.attendiRichiesta(s.getInputStream());
                long adesso = System.currentTimeMillis();
                Canale.rispondi(s.getOutputStream(), richiesta == Canale.DATI
                        ? Deposito.apri(this).istantanea(adesso).inJson()
                        : ApriAaps.apri(this, richiesta == Canale.CALCOLATORE));
                ultimoOrologio = adesso;
            }
        } catch (IOException | SecurityException e) {
            Log.d(Deposito.TAG, "Orologio scollegato: " + e.getMessage());
        } finally {
            try {
                s.close();
            } catch (IOException ignorata) {
                // già chiuso
            }
        }
    }

    private static void chiudi(BluetoothServerSocket s) {
        if (s == null) return;
        try {
            s.close();
        } catch (IOException ignorata) {
            // già chiuso
        }
    }

    private static void pausa(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
