# Quadrante glicemia per Huawei Watch 3 Pro

Cinque stili: Vetro (ispirato ad Apple), Espressivo, Bento, Matrice, Ibrido. Tutti mostrano ora, glicemia
con freccia e delta, grafico dell'insulina attiva (IOB) e degli SMB, e due piccoli pulsanti verso AAPS.
Funziona senza internet: `BYODA → AAPS → Ponte Quadrante (telefono) → Bluetooth → Quadrante (orologio)`.
I dati passano solo via Bluetooth. L'app dell'orologio non ha il permesso di rete; quella del telefono lo
chiede soltanto per installare l'app sull'orologio via Wi-Fi.

## Prima di usarlo

- **Non è ancora stato provato su un Watch 3 Pro reale.** Il punto incerto è se l'orologio lascia aprire
  un canale Bluetooth verso il telefono a un'app installata via ADB.
- È un'app a schermo intero, non un quadrante di sistema: non compare nell'elenco dei quadranti Huawei,
  che accetta solo dati di sistema (passi, battito, batteria, meteo…).
- Non ha allarmi. Per allarmi e decisioni di terapia restano validi AAPS, BYODA e il glucometro.

## Installazione

Serve un solo file, `telefono-ponte.apk`: contiene anche l'app dell'orologio.

1. **Telefono:** installa e apri *Ponte Quadrante*. L'app guida in quattro passi e verifica ciascuno.
2. **AAPS 4.x:** in *Configurazione → Sincronizzazione* attiva *App companion esterne* (glicemia, IOB; prima
   si chiamava Samsung Tizen) e *xDrip+* (boli e SMB). Nella scheda xDrip+ lancia *Sincronizzazione completa*
   per recuperare gli SMB dell'ultimo giorno. Se usi xDrip+, anche lui riceverà questi dati.
3. **Orologio, una volta sola:** in *Impostazioni → Informazioni* tocca più volte il numero di versione; nelle
   opzioni sviluppatore attiva *Debug HDC* e *Debug via Wi-Fi*. Stessa rete Wi-Fi del telefono.
4. In *Ponte Quadrante* scrivi l'indirizzo mostrato dall'orologio, tocca *Installa sull'orologio* e accetta
   la richiesta che compare al polso. Alla fine spegni il debug.

La curva IOB parte vuota e si riempie da quando installi l'app: AAPS trasmette solo il valore attuale.

Se l'installazione viene bloccata, disattiva *Monitora installazione ADB* nelle opzioni sviluppatore. In
alternativa si installa `orologio-quadrante.apk` da computer: `adb connect INDIRIZZO:PORTA`, poi
`adb install -r orologio-quadrante.apk`.

## Compilare gli APK

Su GitHub ogni caricamento nel ramo `quadrante` compila le app e mette gli APK nel ramo `quadrante-apk`. In locale servono
Android SDK (piattaforma 34 o successiva) e JDK 17: `ANDROID_HOME=/percorso/sdk bash costruisci.sh`.

## Uso

| Gesto o segno | Significato |
|---|---|
| Tocco | grafico a 3, 6 o 1 ora |
| Pressione lunga in alto | stile successivo |
| Pressione lunga in basso | schermo sempre acceso sì/no (consuma molta batteria) |
| Pulsante calcolatrice | porta AAPS in primo piano sul telefono, per il Calcolatore |
| Pulsante corsa | porta AAPS in primo piano sul telefono, per il target temporaneo (Attività) |
| Area o barre blu (viola in Espressivo) | IOB totale; il numero accanto è il valore attuale |
| Barre arancioni | SMB; il numero accanto è l'ultimo erogato |
| Rombo o colonna bianca | bolo non SMB, con la dose; "2+8" = due boli vicini |
| Glicemia grigia e barrata | lettura di oltre 11 minuti fa, da non usare |

I grafici mostrano l'andamento: l'altezza si adatta al massimo della finestra scelta. In Matrice ogni
colonna somma gli SMB caduti in quell'intervallo. In Ibrido i dati stanno sul bordo nel punto in cui si
trovava la lancetta: quella delle ore con 3 e 6 ore, quella dei minuti con 1 ora.

Glicemia rossa o ambra: sotto o sopra le soglie impostate nella schermata principale di AAPS.
L'orologio chiede i dati quando si accende lo schermo e poi ogni minuto finché resta acceso.

## I due pulsanti

AAPS non permette ad altre app di aprire direttamente il Calcolatore o i target temporanei, né di
impostarli. Il pulsante quindi apre AAPS sul telefono e una notifica ricorda la voce da toccare; dose e
target si confermano sempre in AAPS. Per aprirlo senza passare dalla notifica, in *Ponte Quadrante* tocca
*Apri AAPS senza notifica*; su Xiaomi/Poco può servire anche il permesso per le finestre in background.

## Se non funziona

- *Nessun telefono associato* o *Telefono non raggiungibile*: controlla che l'orologio sia fra i dispositivi
  Bluetooth associati del telefono e che *Ponte Quadrante* mostri la notifica fissa.
- *AAPS non ha inviato dati*: il collegamento funziona, manca il modulo App companion esterne in AAPS.
- Barre SMB assenti: manca il modulo xDrip+ in AAPS.
