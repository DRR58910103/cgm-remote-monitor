# Ponte Quadrante per Huawei Watch GT 3 Pro

Porta al polso glicemia, freccia, delta, IOB e ultimo SMB come notifiche inoltrate da Huawei Health, e
mostra sul telefono il quadrante completo in cinque stili. Percorso: BYODA, AAPS, Ponte Quadrante, Huawei
Health, orologio. L'app non ha il permesso di rete.

Il Watch GT 3 Pro non esegue app Android e i suoi quadranti accettano solo dati di sistema: per questo i
grafici restano sul telefono.

1. Installa `Ponte-Quadrante.apk`, concedi le notifiche, togli le restrizioni batteria e, su Xiaomi o Poco,
   attiva Avvio automatico.
2. In AAPS 4.x, Configurazione, Sincronizzazione: attiva *App companion esterne* e *xDrip+*; nella scheda
   xDrip+ lancia *Sincronizzazione completa*.
3. In Huawei Health, nelle notifiche del tuo orologio, attiva Ponte Quadrante e usa il pulsante di prova.

Una notifica arrivata al polso non si aggiorna: controlla sempre l'ora della lettura. Non sostituisce gli
allarmi di AAPS e BYODA e non va usata per decidere le dosi.

GitHub compila a ogni caricamento nel ramo `quadrante` e mette l'APK nel ramo `quadrante-apk`.
