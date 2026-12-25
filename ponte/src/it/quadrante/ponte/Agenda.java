package it.quadrante.ponte;

import android.Manifest;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Events;
import android.util.Log;

import java.util.TimeZone;

import it.quadrante.comune.Dati;
import it.quadrante.comune.Messaggio;
import it.quadrante.comune.Stile;

/**
 * Tiene la glicemia in un solo evento di un calendario del telefono, per le app che portano il calendario
 * sull'orologio passando da Huawei Health (EasyCalendarGT, Events). Il calendario è di tipo locale: non
 * appartiene a un account e non viene sincronizzato in rete.
 */
final class Agenda {

    private static final String CONTO = "Ponte Quadrante";

    private Agenda() { }

    static boolean permessa(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean attiva(Context c) {
        return Notifiche.scelte(c).getBoolean("agenda", false) && permessa(c);
    }

    static void attiva(Context c, boolean si) {
        Notifiche.scelte(c).edit().putBoolean("agenda", si).remove("agendaLettura").apply();
        if (!si && permessa(c)) c.getContentResolver().delete(comeProprietario(Calendars.CONTENT_URI),
                Calendars.ACCOUNT_NAME + "=? AND " + Calendars.ACCOUNT_TYPE + "=?",
                new String[]{CONTO, CalendarContract.ACCOUNT_TYPE_LOCAL});
    }

    /** L'evento finisce quando la lettura scade: se i dati si fermano, sparisce da quelli in corso. */
    static void scrivi(Context c, Dati d) {
        SharedPreferences s = Notifiche.scelte(c);
        if (!attiva(c) || Double.isNaN(d.bg) || d.bgTempo <= s.getLong("agendaLettura", 0)
                || d.adesso - d.bgTempo > Stile.SCADENZA) return;
        try {
            long calendario = calendario(c);
            ContentValues v = new ContentValues();
            v.put(Events.TITLE, Messaggio.titolo(d));
            v.put(Events.DESCRIPTION, Messaggio.testo(d));
            v.put(Events.DTSTART, d.bgTempo);
            v.put(Events.DTEND, d.bgTempo + Stile.SCADENZA);
            v.put(Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
            v.put(Events.HAS_ALARM, 0);
            // Un evento solo, aggiornato: il calendario non si riempie di vecchie glicemie.
            if (c.getContentResolver().update(Events.CONTENT_URI, v, Events.CALENDAR_ID + "=?",
                    new String[]{String.valueOf(calendario)}) == 0) {
                v.put(Events.CALENDAR_ID, calendario);
                c.getContentResolver().insert(Events.CONTENT_URI, v);
            }
            s.edit().putLong("agendaLettura", d.bgTempo).apply();
        } catch (RuntimeException e) {
            Log.w(Deposito.TAG, "Calendario non aggiornato", e);
        }
    }

    private static long calendario(Context c) {
        try (Cursor q = c.getContentResolver().query(Calendars.CONTENT_URI, new String[]{Calendars._ID},
                Calendars.ACCOUNT_NAME + "=? AND " + Calendars.ACCOUNT_TYPE + "=?",
                new String[]{CONTO, CalendarContract.ACCOUNT_TYPE_LOCAL}, null)) {
            if (q != null && q.moveToFirst()) return q.getLong(0);
        }
        ContentValues v = new ContentValues();
        v.put(Calendars.ACCOUNT_NAME, CONTO);
        v.put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL);
        v.put(Calendars.NAME, "Glicemia");
        v.put(Calendars.CALENDAR_DISPLAY_NAME, "Glicemia");
        v.put(Calendars.CALENDAR_COLOR, 0xFF2F6FD6);
        v.put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER);
        v.put(Calendars.OWNER_ACCOUNT, CONTO);
        v.put(Calendars.VISIBLE, 1);
        v.put(Calendars.SYNC_EVENTS, 1);
        return ContentUris.parseId(c.getContentResolver().insert(comeProprietario(Calendars.CONTENT_URI), v));
    }

    private static Uri comeProprietario(Uri u) {
        return u.buildUpon().appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
                .appendQueryParameter(Calendars.ACCOUNT_NAME, CONTO)
                .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build();
    }
}
