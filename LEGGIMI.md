# Ponte Quadrante per Huawei Watch GT 3 Pro

Mostra sul quadrante dell'orologio glicemia, freccia, delta, IOB e SMB con i loro grafici, in cinque stili.
Percorso: BYODA, AAPS, Ponte Quadrante, Bluetooth, orologio. L'app non ha il permesso di rete.

Il GT 3 Pro non esegue app Android e i suoi quadranti leggono solo dati di sistema. L'app disegna quindi il
quadrante sul telefono e, a ogni lettura, sostituisce la foto del quadrante **Galleria**; l'ora la scrive
l'orologio. Il protocollo non è documentato da Huawei e usarlo esclude Huawei Health finché l'app è collegata.

L'immagine non può scadere da sola se il telefono si allontana: riporta sempre l'ora della lettura e
"vale fino alle", da confrontare con l'ora. Non sostituisce gli allarmi di AAPS e BYODA e non va usata per
decidere le dosi.

## Uso

1. Installa `Ponte-Quadrante.apk` e concedi i permessi; su Xiaomi o Poco attiva Avvio automatico.
2. In AAPS 4.x, Configurazione, Sincronizzazione: attiva *App companion esterne* e *xDrip+*; nella scheda
   xDrip+ lancia *Sincronizzazione completa*.
3. Nell'app scegli l'orologio, termina Huawei Health, tocca *Prova il quadrante*. Sull'orologio scegli Galleria.
4. Se la prova è arrivata, *Attiva il quadrante dal vivo*.

## Insieme a Huawei Health

L'orologio parla con un'app alla volta. Ci sono due modi di dividerlo:

- **Turni** (predefinito): *Passa a Huawei Health* toglie la glicemia dal quadrante, libera l'orologio e apre
  Huawei Health. Chiudendola dalle app recenti, il quadrante riparte alla lettura successiva. Nel frattempo gli avvisi
  passano da Huawei Health; quando è l'app a tenere l'orologio, può inoltrare lei le notifiche del telefono.
- **Convivenza** (sperimentale): Huawei Health resta collegata e l'app entra in Bluetooth LE solo per inviare. Si attiva
  se *Prova insieme a Huawei Health* riesce sull'orologio che si ha.

## Prove

GitHub compila a ogni caricamento nel ramo `quadrante`, prova l'app su un emulatore Android 15 contro un
orologio simulato (`prova/strumento`) e mette APK, registri e schermate nel ramo `quadrante-apk`.
L'orologio simulato segue la stessa descrizione del protocollo usata dall'app: non è la prova che un
GT 3 Pro vero si comporti così.

## Licenze

L'app è distribuita con licenza AGPL-3.0 (`LICENZA.txt`).

- Quadrante Galleria: comandi e formato dell'immagine da
  [HuaSideload](https://github.com/burak4arslan/huawei-watch-sideload-ios), AGPL-3.0, provato dall'autore su GT 3 SE.
- `collegamento/`: collegamento Bluetooth da [WristMirror](https://github.com/Escosis/WristMirror),
  Apache-2.0 (`collegamento/LICENZA-WristMirror.txt`), con modifiche segnalate da "Ponte Quadrante" nel codice.
- Caratteri in `comune/assets`: SIL Open Font License.
