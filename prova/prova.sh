#!/usr/bin/env bash
# Prova su emulatore: percorso completo contro un orologio simulato, guida a passi, avvisi, registro e calendario.
P=it.quadrante.ponte; F=info.nightscout.androidaps; R=risultati; mkdir -p $R; guasti=0
esito() { if [ "$1" = 0 ]; then echo "OK      $2"; else echo "FALLITA $2"; guasti=$((guasti+1)); fi; }
notifica() { adb shell dumpsys notification --noredact | tr -d '\r' | awk "/NotificationRecord.*pkg=$P/{f=1} f&&/android.title=|android.text=/{print} /NotificationRecord/&&!/pkg=$P/{f=0}"; }
manda() { adb shell am start -W -n $F/.Trasmetti --ei bg "$1" >/dev/null; sleep 6; }
foto() { adb exec-out screencap -p > "$R/$1.png"; }
pagina() { for t in 1 2 3; do adb shell uiautomator dump /sdcard/u.xml 2>/dev/null | grep -q dumped && break; sleep 1; done; adb shell cat /sdcard/u.xml | tr '>' '\n'; }
vede() { pagina | grep -qF "$1"; }
apri() { adb shell am start -W -n $P/.PaginaPrincipale >/dev/null; sleep 3; }
tocca() { pagina | grep -F "text=\"$1" | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' | { read a b c d; [ -n "$d" ] && adb shell input tap $(((a+c)/2)) $(((b+d)/2)); }; }
# Scorre finché il pulsante è bene in vista.
cerca() { for k in $(seq 1 16); do Y=$(pagina | grep -F "text=\"$1" | head -1 | sed -E 's/.*bounds="\[[0-9]+,([0-9]+)\]\[[0-9]+,([0-9]+)\]".*/\1 \2/'); set -- "$1" $Y; [ -n "$3" ] && [ "$2" -gt 150 ] && [ "$3" -lt 2280 ] && [ $(($3-$2)) -gt 30 ] && return 0; adb shell input swipe 500 1700 500 900 500; sleep 1; done; return 1; }

adb install -r apk/Ponte-Quadrante.apk; esito $? "installazione"
for a in Finto-Aaps Finta-Health Orologio-finto; do adb install -r apk/$a.apk >/dev/null; esito $? "installazione $a"; done
adb shell appops set $P GET_USAGE_STATS allow
adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb shell pm grant $P android.permission.BLUETOOTH_CONNECT; adb shell pm grant $F android.permission.POST_NOTIFICATIONS
adb shell dumpsys deviceidle whitelist +$P >/dev/null
! adb shell dumpsys package $P | grep -q "NotificationListenerService"; esito $? "non chiede di leggere le notifiche"

echo "--- Quadrante contro un orologio simulato ---"
adb logcat -c; adb shell am instrument -w it.quadrante.finto/.Prova | tr -d '\r' > /tmp/strumento; grep -vE "^INSTRUMENTATION_CODE" /tmp/strumento | sed 's/^INSTRUMENTATION_RESULT: stream=//'
grep -q "prove fallite: 0" /tmp/strumento; esito $? "percorso completo fino all'orologio simulato"
adb logcat -d | tr -d '\r' | grep -E "PonteQuadrante|FATAL" | tail -110 | cut -c1-260
adb pull /sdcard/Android/data/$P/files/. $R/ >/dev/null

echo "--- Fine della guida e pannello ---"
apri; foto guida-8-galleria; vede "Passo 8 di 9"; esito $? "la guida riprende dal passo giusto"
tocca "Sì, lo vedo"; sleep 3; foto guida-9-health; vede "Passo 9 di 9"; esito $? "dopo la conferma attiva da sola il quadrante"
tocca "Sì, è collegato"; sleep 3; foto pannello; vede "Tutto a posto"; esito $? "finita la guida compare il pannello"
cerca "Foto nella Galleria"; Y=$(pagina | grep -F 'text="Espressivo"' | head -1 | sed -E 's/.*bounds="\[[0-9]+,([0-9]+)\].*/\1/')
for s in Espressivo Bento Matrice Ibrido Anelli Orbita Onda Modulare Infografico Minimale Strumento Colonne Neon Notte; do
  for k in 1 2 3; do X=$(pagina | grep -F "text=\"$s\"" | head -1 | sed -E 's/.*bounds="\[([0-9]+),[0-9]+\]\[([0-9]+),[0-9]+\]".*/\2/'); [ -n "$X" ] && [ "$X" -lt 1000 ] && break; adb shell input swipe 850 $((Y-90)) 450 $((Y-90)) 400; sleep 1; done
  tocca "$s\""; ok=1; for k in $(seq 1 10); do sleep 1; [ "$(pagina | grep -cF "text=\"$s\"")" = 2 ] && { ok=0; break; }; done; esito $ok "stile $s (dopo $k s)"; case $s in Ibrido|Neon|Strumento) foto stile-$s;; esac
done
sleep 3; apri; cerca "Foto nella Galleria"; foto galleria-1; tocca "Foto nella Galleria"; sleep 1; vede "solo il quadrante attuale"; esito $? "la pagina dice che c'è una foto sola"; tocca "Chiudi" || tocca "CHIUDI"; sleep 1
adb shell am instrument -w -e galleria 20 it.quadrante.finto/.Prova >/dev/null; apri; foto galleria-20; vede "ci sono 20 foto"; esito $? "con venti foto chiede da sola se toglierle"
tocca "Lascia solo questo" || tocca "LASCIA SOLO QUESTO"; sleep 2; ! vede "Vuoi che l"; esito $? "consenso dato"; apri; ! vede "Vuoi che l"; esito $? "non lo chiede più"
adb shell am instrument -w -e galleria 1 it.quadrante.finto/.Prova >/dev/null; apri
cerca "Che cosa mostrare"; tocca "Grafici"; sleep 2; foto pagina-grafici; adb shell input swipe 540 700 540 1500 400; sleep 1; foto pagina-grafici-2; esito 0 "scelta della pagina"
cerca "Soglie e colori"; cerca "Torna ai valori iniziali"; foto soglie; vede "Da 70 a 140"; esito $? "soglie e colori nella pagina"
tocca "Bassa"; sleep 1; foto soglia; tocca "Imposta" || tocca "IMPOSTA"; sleep 1; vede "Da 70 a 140"; esito $? "impostare la soglia che c'è non cambia niente"
tocca "Da 70 a 140"; sleep 1; foto tavolozza; vede 'text="Azzurro"'; esito $? "tavolozza"; tocca "Azzurro"; sleep 2; ! vede 'text="Azzurro"'; esito $? "colore scelto"; foto soglie-2
tocca "Torna ai valori iniziali"; sleep 2; vede "Da 70 a 140"; esito $? "valori iniziali"
cerca "Risparmio"; tocca "Risparmio"; sleep 1; cerca "Ogni 10 minuti, ma"; foto ritmo; vede "Ogni 10 minuti, ma"; esito $? "scelta del ritmo"; tocca "Equilibrato"
cerca "Consumo"; foto batteria; vede "78%"; esito $? "batteria dell'orologio nella pagina"
cerca "Guida alle funzioni"; tocca "Guida alle funzioni"; sleep 2; foto spiegazioni; vede "Numero e freccia"; esito $? "spiegazione delle funzioni"; tocca "Chiudi"; sleep 1
cerca "Copia il registro"; tocca "Copia il registro"; sleep 2; esito $? "copia del registro"; foto registro
cerca "Invia il registro"; tocca "Invia il registro"; sleep 3; foto invio; adb shell dumpsys activity activities | grep -qi "chooser\|ResolverActivity"; esito $? "invio del registro"; adb shell input keyevent BACK; sleep 1
adb shell am force-stop $P; adb shell cmd uimode night yes >/dev/null; sleep 1; apri; foto scuro-1; cerca "Convivenza"; foto scuro-2; vede "Convivenza"; esito $? "aspetto scuro"; adb shell cmd uimode night no >/dev/null; sleep 1
adb shell pm grant $P android.permission.READ_CALENDAR; adb shell pm grant $P android.permission.WRITE_CALENDAR
eventi() { adb shell content query --uri content://com.android.calendar/events --projection title:dtstart:dtend | tr -d '\r'; }
manda 64; apri
cerca "Glicemia nel calendario"; tocca "Glicemia nel calendario"; sleep 2; tocca "Attiva" || tocca "ATTIVA"; sleep 4; E=$(eventi); echo "$E" | grep -q "title=BASSA 64"; esito $? "la glicemia compare nel calendario"
manda 133; E=$(eventi); echo "$E"; [ "$(echo "$E" | grep -c "title=")" = 1 ] && echo "$E" | grep -q "title=133"; esito $? "un solo evento, aggiornato alla lettura nuova"

echo "--- Installazione nuova: guida dall'inizio e avvisi ---"
adb shell pm clear $P >/dev/null; adb shell dumpsys deviceidle whitelist -$P >/dev/null
adb shell cmd notification allow_listener $F/$F.FintoHuaweiHealth; sleep 3; adb logcat -c
apri; foto guida-1-permessi; vede "Passo 1 di 9"; esito $? "si parte dai permessi"
tocca "Consenti"; sleep 3; for t in 1 2 3; do pagina | grep -oE 'resource-id="com.android.permissioncontroller:id/permission_allow_button".*bounds="[^"]*"' | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' | { read a b c d; [ -n "$d" ] && adb shell input tap $(((a+c)/2)) $(((b+d)/2)); }; sleep 2; done
vede "Passo 2 di 9"; esito $? "concessi i permessi va avanti da sola"; foto guida-2-batteria
adb shell dumpsys deviceidle whitelist +$P >/dev/null; sleep 3; vede "Passo 4 di 9"; esito $? "batteria riconosciuta, poi AAPS"; foto guida-4-glicemia
adb shell input keyevent HOME; sleep 2; adb shell am kill $P; sleep 1; [ -z "$(adb shell pidof $P)" ]; esito $? "app chiusa prima dei dati"
manda 118; N=$(notifica); echo "$N"
echo "$N" | grep -q "118 ↗ +4"; esito $? "ad app chiusa, i dati di AAPS diventano avviso"
echo "$N" | grep -q "IOB 1,85 U, SMB 0,10 U alle"; esito $? "testo con IOB e ultimo SMB"
manda 121; notifica | grep -q "118 ↗ +4"; esito $? "nessun nuovo avviso prima della cadenza"
manda 64; notifica | grep -q "BASSA 64 ↓ –7"; esito $? "avviso immediato sotto soglia"
apri; foto guida-6-orologio; vede "Passo 6 di 9"; esito $? "arrivati i dati passa all'orologio"
tocca "Scegli dall'elenco"; sleep 2; vede "Nessun orologio trovato"; esito $? "avviso se nessun orologio è associato"; adb shell input keyevent BACK
adb logcat -d | tr -d '\r' > /tmp/log
for t in "118 ↗ +4 | ore" "BASSA 64 ↓ –7 | ore"; do grep -qF "AL POLSO $t" /tmp/log; esito $? "inoltro a un finto Huawei Health: $t"; done
! grep "AL POLSO 121" /tmp/log; esito $? "la lettura fuori cadenza non viene inoltrata"
! grep -A12 "FATAL EXCEPTION" /tmp/log | tee $R/arresti.txt | grep -q "Process: $P"; esito $? "nessun arresto anomalo"
echo "Prove fallite: $guasti"; exit $guasti
