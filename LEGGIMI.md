# Ponte AAPS, app per HUAWEI WATCH GT 3 Pro

App "lite wearable" (HarmonyOS, JavaScript) che parla con Ponte Quadrante sul telefono: mostra la glicemia, chiede ad AAPS
un target temporaneo e il risultato del calcolatore. L'orologio non calcola e non decide: AAPS propone, l'utente conferma,
il gettone di conferma vale una volta sola e per meno di un minuto. **Non eroga insulina.**

Stato: compila senza firma. Non è mai stata provata su un orologio vero. Per installarla servono un certificato e un
profilo di prova Huawei legati a quell'orologio.

`common/bridge.js`, `strumenti/build-watch-app.sh`, `check-watch-bin.py` e `make-app-icon.py` vengono da
[HuaSideload](https://github.com/burak4arslan/huawei-watch-sideload-ios), AGPL-3.0. Tutto il resto ha la stessa licenza.
