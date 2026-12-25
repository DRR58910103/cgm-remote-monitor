# Ponte Quadrante per Huawei Watch GT 3 Pro

Mostra sul quadrante dell'orologio glicemia, IOB, SMB, carboidrati, basale, target, passi e la previsione a 20 minuti di AAPS, in quindici
stili e due pagine. Soglie e colori si scelgono nell'app.
Percorso: BYODA, AAPS, Ponte Quadrante, Bluetooth, orologio. L'app non ha il permesso di rete.

Il GT 3 Pro non esegue app Android e i suoi quadranti leggono solo dati di sistema. L'app disegna quindi il
quadrante sul telefono e, a ogni lettura, manda una foto nuova al quadrante **Galleria**; l'ora la scrive
l'orologio. L'orologio tiene anche le foto precedenti, fino a 20, e le mostra toccandolo: con il consenso di chi la
usa, l'app le toglie dopo ogni invio e rilegge l'elenco per controllare. Il protocollo non è documentato da Huawei e usarlo esclude Huawei Health finché l'app è collegata.

L'immagine non può scadere da sola se il telefono si allontana: riporta sempre l'ora della lettura e
"vale fino alle", da confrontare con l'ora. Non sostituisce gli allarmi di AAPS e BYODA e non va usata per
decidere le dosi.

## Uso

Installa `Ponte-Quadrante.apk` e aprila: guida un passo alla volta e va avanti da sola quando si accorge che è fatto.

## Insieme a Huawei Health

L'orologio accetta un solo collegamento. Ci sono due modi di dividerlo:

- **Convivenza** (predefinita): a ogni lettura l'app prende l'orologio per pochi secondi, cambia il quadrante e lo lascia;
  Huawei Health si ricollega da sola. Ognuna delle due rinnova l'abbinamento quando tocca a lei.
- **Turni**: l'app tiene l'orologio e lo cede quando si apre Huawei Health.

*Pausa per allenamento* ferma gli aggiornamenti per un'ora. Prima di aggiornare il firmware dell'orologio va spento
*Aggiornamento automatico*.

## Se qualcosa non va

*Copia il registro* o *Invia il registro*: riporta stato del telefono, azioni dell'app e risposte dell'orologio, senza
glicemie, dosi, testi delle notifiche, indirizzi o chiavi.

## Prove

GitHub compila a ogni caricamento nel ramo `quadrante`, prova l'app su un emulatore Android 15 contro un
orologio simulato (`prova/strumento`) e mette APK, registri e schermate nel ramo `quadrante-apk`.
L'orologio simulato segue la stessa descrizione del protocollo usata dall'app: non è la prova che un
GT 3 Pro vero si comporti così.

## Licenze

L'app è distribuita con licenza AGPL-3.0 (`LICENZA.txt`).

- Quadrante Galleria: comandi e formato dell'immagine da
  [HuaSideload](https://github.com/burak4arslan/huawei-watch-sideload-ios), AGPL-3.0, provato dall'autore su GT 3 SE.
- Elenco e cancellazione delle foto: descrizione del protocollo in [joyofit](https://github.com/dzulfikar08/joyofit),
  AGPL-3.0, provata dal suo autore su un Watch Fit 4 Pro.
- `collegamento/`: collegamento Bluetooth da [WristMirror](https://github.com/Escosis/WristMirror),
  Apache-2.0 (`collegamento/LICENZA-WristMirror.txt`), con modifiche segnalate da "Ponte Quadrante" nel codice.
- Caratteri in `comune/assets`: SIL Open Font License.
