#!/usr/bin/env bash
# Prova su emulatore: installa le app, trasmette dati come AAPS e controlla notifiche e schermate.
P=it.quadrante.ponte; F=info.nightscout.androidaps; R=risultati; mkdir -p $R; guasti=0
esito() { if [ "$1" = 0 ]; then echo "OK      $2"; else echo "FALLITA $2"; guasti=$((guasti+1)); fi; }
notifica() { adb shell dumpsys notification --noredact | tr -d '\r' | awk "/NotificationRecord.*pkg=$P/{f=1} f&&/android.title=|android.text=/{print} /NotificationRecord/&&!/pkg=$P/{f=0}"; }
manda() { adb shell am start -W -n $F/.Trasmetti --ei bg "$1" >/dev/null; sleep 6; }
adb install -r apk/Ponte-Quadrante.apk; esito $? "installazione"
adb install -r apk/Finto-Aaps.apk >/dev/null; esito $? "installazione finto AAPS"
adb install -r apk/Finta-Health.apk >/dev/null; esito $? "installazione finta Huawei Health"
adb shell appops set $P GET_USAGE_STATS allow
adb install -r apk/Orologio-finto.apk >/dev/null; esito $? "installazione orologio simulato"
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell pm grant $P android.permission.BLUETOOTH_CONNECT
adb shell dumpsys deviceidle whitelist +$P >/dev/null
adb shell pm grant $F android.permission.POST_NOTIFICATIONS
adb shell cmd notification allow_listener $P/it.quadrante.orologio.InoltroNotifiche; sleep 2
echo "--- Quadrante dal vivo contro un orologio simulato ---"
adb logcat -c; adb shell am instrument -w it.quadrante.finto/.Prova | tr -d '\r' > /tmp/strumento; grep -vE "^INSTRUMENTATION_CODE" /tmp/strumento | sed 's/^INSTRUMENTATION_RESULT: stream=//'
grep -q "prove fallite: 0" /tmp/strumento; esito $? "percorso completo fino all'orologio simulato"
adb logcat -d | tr -d '\r' > $R/log-orologio-tutto.txt; grep -E "PonteQuadrante|FATAL|InoltroNotifiche" $R/log-orologio-tutto.txt | tail -60 | cut -c1-220; rm $R/log-orologio-tutto.txt
adb pull /sdcard/Android/data/$P/files/. $R/ >/dev/null; ls $R
adb shell cmd notification disallow_listener $P/it.quadrante.orologio.InoltroNotifiche; adb shell pm clear $P >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb shell pm grant $P android.permission.BLUETOOTH_CONNECT
echo "--- Notifiche e schermate ---"
adb shell cmd notification allow_listener $F/$F.FintoHuaweiHealth; sleep 3
adb logcat -c
adb shell am start -W -n $P/.PaginaPrincipale | grep -q "Status: ok"; esito $? "apertura"
sleep 4; adb exec-out screencap -p > $R/1-vuota.png
adb shell input keyevent HOME; sleep 2; adb shell am kill $P; sleep 1
[ -z "$(adb shell pidof $P)" ]; esito $? "app chiusa prima dei dati"
manda 118; N=$(notifica); echo "$N"
echo "$N" | grep -q "118 ↗ +4"; esito $? "ad app chiusa, i dati di AAPS diventano notifica"
echo "$N" | grep -q "IOB 1,85 U, SMB 0,10 U alle"; esito $? "testo con IOB e ultimo SMB"
manda 121; notifica | grep -q "118 ↗ +4"; esito $? "nessun nuovo invio prima della cadenza"
manda 64; N=$(notifica); echo "$N"; echo "$N" | grep -q "BASSA 64 ↓ –7"; esito $? "invio immediato sotto soglia"
adb shell cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > $R/2-notifica.png; adb shell cmd statusbar collapse
adb shell am start -W -n $P/.PaginaPrincipale >/dev/null; sleep 4; adb exec-out screencap -p > $R/3-dati.png
tocca() { # testo del pulsante
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -F "text=\"$1" | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' | { read a b c d; [ -n "$d" ] && adb shell input tap $(((a+c)/2)) $(((b+d)/2)); }; }
cerca() { for k in 1 2 3 4 5 6 7 8 9; do adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; B=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -F "text=\"$1" | head -1); T=$(echo "$B" | sed -E 's/.*bounds="\[[0-9]+,([0-9]+)\]\[[0-9]+,([0-9]+)\]".*/\1/'); [ -n "$B" ] && [ "$T" -gt 150 ] && return 0; adb shell input swipe 500 1500 500 900 400; sleep 1; done; return 1; }
cerca "Scegli l'orologio"; esito $? "pulsante per scegliere l'orologio"; tocca "Scegli l'orologio"; sleep 2; adb exec-out screencap -p > $R/5-scelta.png; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -q "Nessun orologio trovato"; esito $? "avviso se nessun orologio è associato"; adb shell input keyevent BACK; sleep 1
cerca "Stile:"; adb exec-out screencap -p > $R/6-passo3.png
for s in Espressivo Bento Matrice Ibrido Vetro; do
  tocca "Stile:"; sleep 2; adb exec-out screencap -p > $R/stile-$s.png
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -q "Stile: $s"; esito $? "stile $s"
done
cerca "Sospendi"
tocca "Invia una prova"; sleep 3; notifica | grep -q "android.title=String (Prova)"; esito $? "pulsante di prova"
tocca "Invio:"; sleep 2; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -q "ogni 30 minuti"; esito $? "cambio cadenza"
adb shell pm grant $P android.permission.READ_CALENDAR; adb shell pm grant $P android.permission.WRITE_CALENDAR
eventi() { adb shell content query --uri content://com.android.calendar/events --projection title:description:dtstart:dtend | tr -d '\r'; }
cerca "Scrivi la glicemia"; tocca "Scrivi la glicemia"; sleep 2; tocca "Attiva" || tocca "ATTIVA"; sleep 4; E=$(eventi); echo "$E"
echo "$E" | grep -q "title=BASSA 64"; esito $? "la glicemia compare nel calendario"
manda 133; E=$(eventi); echo "$E"; [ "$(echo "$E" | grep -c "title=")" = 1 ] && echo "$E" | grep -q "title=133"; esito $? "un solo evento, aggiornato alla lettura nuova"
adb shell am start -W -n $P/.PaginaPrincipale >/dev/null; sleep 3; cerca "Togli la glicemia"; adb exec-out screencap -p > $R/7-calendario.png; tocca "Togli la glicemia"; sleep 3; eventi | grep -q "title=133"; [ $? = 1 ]; esito $? "togliendola il calendario sparisce"
for i in 1 2 3 4; do adb shell input swipe 500 1500 500 300 300; done; sleep 2; adb exec-out screencap -p > $R/4-quadrante.png
adb logcat -d | tr -d '\r' > /tmp/log; grep -E "FintoHealth|FintoAaps|PonteQuadrante" /tmp/log | cut -c1-200
for t in "118 ↗ +4 | ore" "BASSA 64 ↓ –7 | ore" "Prova |"; do grep -qF "AL POLSO $t" /tmp/log; esito $? "inoltro a un finto Huawei Health: $t"; done
! grep "AL POLSO 121" /tmp/log; esito $? "la lettura fuori cadenza non viene inoltrata"
! grep -A12 "FATAL EXCEPTION" /tmp/log | tee $R/arresti.txt | grep -q "Process: $P"; esito $? "nessun arresto anomalo"
echo "Prove fallite: $guasti"; exit $guasti
