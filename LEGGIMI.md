# Aggiunta ad AndroidAPS per Ponte Quadrante

Un servizio che accetta da Ponte Quadrante, sullo stesso telefono, tre sole richieste: target temporaneo, fine del target,
risultato del calcolatore da leggere. Usa il percorso già previsto da AAPS per gli orologi Wear OS: vale l'interruttore
"Controllo da Wear" di AAPS, i limiti e i testi di conferma sono i suoi.

**Non eroga insulina e non registra carboidrati**: il bolo preparato dal calcolatore viene scartato e non si può confermare.

`aggiunta/applica.py` modifica una copia dei sorgenti di AAPS 4.0.1. AAPS va poi compilato da chi lo usa, con la propria chiave.
Mai provata in uso. AndroidAPS e questa aggiunta sono AGPL-3.0.
