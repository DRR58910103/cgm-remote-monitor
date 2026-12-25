package it.quadrante.ponte;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import it.quadrante.comune.Archivio;
import it.quadrante.comune.Aspetto;
import it.quadrante.comune.Dati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.Soglie;
import it.quadrante.comune.Stile;
import it.quadrante.orologio.Galleria;
import it.quadrante.orologio.ServizioOrologio;

/** Notifiche che Huawei Health inoltra all'orologio. Sul telefono sono silenziose. */
public final class Notifiche {

    private static final String CANALE = "orologio";

    private Notifiche() { }

    public static SharedPreferences scelte(Context c) {
        return c.getSharedPreferences("notifiche", Context.MODE_PRIVATE);
    }

    public static int stile(Context c) {
        return scelte(c).getInt("stile", 0);
    }

    /** Tutto quello che decide l'immagine, tranne i dati. */
    public static Aspetto aspetto(Context c) {
        SharedPreferences s = scelte(c);
        return new Aspetto(stile(c), s.getInt("pagina", Stile.GRAFICI), ore(c), soglie(c), s.getBoolean("passiOrologio", false) || !Galleria.pulisci(c)); // toglierli può sostituire le foto: serve il consenso
    }

    public static Soglie soglie(Context c) {
        SharedPreferences s = scelte(c);
        Soglie x = Soglie.PREDEFINITE;
        int[] k = new int[4];
        for (int i = 0; i < 4; i++) k[i] = s.getInt("colore" + i, x.colori[i]);
        return new Soglie(s.getInt("soglia0", (int) x.valori[0]), s.getInt("soglia1", (int) x.valori[1]), s.getInt("soglia2", (int) x.valori[2]), k);
    }

    /** Ore mostrate dai grafici. */
    public static int ore(Context c) {
        return scelte(c).getInt("ore", 3);
    }

    static int cadenza(Context c) {
        return scelte(c).getInt("cadenza", Messaggio.CADENZE[0]);
    }

    /** Da chiamare a ogni dato ricevuto: decide da sola se è il momento di inviare. */
    static synchronized void valuta(Context c, Dati d) {
        SharedPreferences s = scelte(c);
        if (!s.getBoolean("attive", true)) return;
        // Con il quadrante dal vivo la glicemia è già al polso: si avvisa solo quando si attraversa una soglia.
        boolean vivo = diretta(c);
        long prima = s.getLong("lettura", 0);
        if (!Messaggio.daInviare(d, prima, s.getInt("stato", 0), vivo ? -1 : cadenza(c))) return;
        if (vivo && prima == 0 && Messaggio.stato(d) == 0) return;
        invia(c, Messaggio.titolo(d), Messaggio.testo(d));
        // Huawei Health non la inoltra sempre: finché si aggiorna il quadrante la manda anche l'app. Meglio due che nessuna.
        if (vivo)
            ServizioOrologio.notifica(c, Messaggio.titolo(d), "Ponte Quadrante", Messaggio.testo(d), c.getPackageName());
        s.edit().putLong("lettura", d.bgTempo).putInt("stato", Messaggio.stato(d))
                .putLong("inviata", d.adesso).apply();
    }

    /** In pausa, o con l'orologio lasciato a Huawei Health, l'app non lo tocca: gli avvisi li porta solo Health. */
    private static boolean diretta(Context c) {
        return ServizioOrologio.attivo(c) && !ServizioOrologio.ceduto(c) && ServizioOrologio.pausa(c) == 0;
    }

    /** Due strade, due testi: così si sa quale funziona. */
    static void prova(Context c) {
        invia(c, "Prova Huawei Health", "Questa è passata da Huawei Health");
        if (diretta(c)) ServizioOrologio.notifica(c, "Prova diretta", "Ponte Quadrante", "Questa è arrivata direttamente dall'app", c.getPackageName());
    }

    static void invia(Context c, String titolo, String testo) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(CANALE, "Glicemia sull'orologio",
                NotificationManager.IMPORTANCE_DEFAULT);
        k.setSound(null, null);
        k.enableVibration(false);
        nm.createNotificationChannel(k);
        PendingIntent apri = PendingIntent.getActivity(c, 0, new Intent(c, PaginaPrincipale.class),
                PendingIntent.FLAG_IMMUTABLE);
        nm.cancel(1); // una notifica solo aggiornata non verrebbe mostrata di nuovo al polso
        nm.notify(1, new Notification.Builder(c, CANALE)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(titolo)
                .setContentText(testo)
                .setContentIntent(apri)
                .setAutoCancel(true)
                .setTimeoutAfter(35 * Archivio.MINUTO)
                .build());
    }
}
