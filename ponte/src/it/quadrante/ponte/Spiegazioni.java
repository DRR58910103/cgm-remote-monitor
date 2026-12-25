package it.quadrante.ponte;

/** Che cosa fa ogni funzione e che cosa significa ogni segno del quadrante. Titolo e testo, a coppie; i capitoli non hanno testo. */
final class Spiegazioni {

    private Spiegazioni() { }

    static final String[][] VOCI = {
            {"Le due pagine"},
            {"Colpo d'occhio", "Il numero più grande possibile, con variazione, ora e previsione."},
            {"Grafici", "Un solo grafico alto: glicemia, previsione, target temporaneo, insulina e carboidrati sullo stesso asse del tempo."},
            {"Sempre nello stesso posto", "Ai lati dell'ora l'insulina, a sinistra, e la basale, a destra. Sotto l'ora il target e i passi. È così in tutti gli stili."},

            {"Che cosa c'è sul quadrante"},
            {"Numero e freccia", "L'ultima glicemia che AAPS ha usato e la sua tendenza. Fuori dalle soglie prende il colore della sua fascia, con la parola BASSA sotto la soglia bassa e ALTA sopra quella molto alta. È grigio e barrato se è scaduto."},
            {"+4 e ore 16:12", "La variazione rispetto a 5 minuti prima e l'ora della lettura."},
            {"Vale fino alle", "Undici minuti dopo la lettura. Se l'orologio segna un'ora successiva il numero non è più attuale: guarda AAPS. C'è l'ora ma non il giorno: se il telefono è rimasto spento o lontano a lungo non fidarti del numero finché non si aggiorna."},
            {"Prevista, e i puntini", "La glicemia di 20 minuti dopo secondo il loop di AAPS. Con carboidrati attivi è la curva che li considera, altrimenti quella dei pasti non annunciati, altrimenti quella della sola insulina. È una stima, non una misura."},
            {"Linea della glicemia", "Le ultime ore, con un colore per ogni fascia. Le tre righe pallide, sempre visibili, sono le tue soglie. Se mancano letture per più di 15 minuti la linea si interrompe."},
            {"Linea tratteggiata", "Il target temporaneo, da quando è cominciato."},
            {"IOB", "L'insulina ancora attiva, basale compresa, come la calcola AAPS. L'area è il suo andamento: parte da quando l'app ha cominciato a ricevere dati."},
            {"SMB", "L'ultimo microbolo. Nel grafico le aste sono tutti gli SMB del periodo, alte in proporzione alla dose."},
            {"Rombo e disco", "Il rombo è un bolo dato da te, con le unità: \"4+1,5\" sono due boli vicini. Il disco sono i carboidrati, in grammi."},
            {"Basale", "Con una basale temporanea la percentuale rispetto al profilo e sotto le unità l'ora. Senza, le unità l'ora del profilo."},
            {"Target", "Quello che il loop sta seguendo. Se è temporaneo è evidenziato e dice fino a quando."},
            {"Passi", "Li conta l'orologio; l'app li legge a ogni collegamento e li scrive in grande. Hanno quindi lo stesso ritardo della glicemia."},

            {"Le linee sul bordo"},
            {"Ibrido e Orbita", "Il tempo gira in senso orario, da in basso a sinistra fino a ora, in basso a destra. Fuori la glicemia, dentro l'insulina. I cerchi pallidi sono le soglie."},
            {"Anelli", "Fuori: la parte di letture in ogni fascia, dalla bassa alla molto alta. In mezzo l'IOB, dentro l'ultimo SMB, rispetto ai più grandi del periodo."},
            {"Infografico", "A sinistra la glicemia, a destra la previsione, su una scala da 40 a 300 con un pallino sul valore."},
            {"Strumento", "Scala da 40 a 300: la lancetta bianca è la glicemia, il pallino la previsione."},
            {"Neon", "Il bordo è solo decorazione."},

            {"Quadrante"},
            {"I 15 stili", "Tocca una miniatura: dopo due secondi arriva sull'orologio. Dall'orologio non si cambia niente."},
            {"Passi in grande", "Se li vedi scritti due volte l'orologio non ha accettato di togliere i suoi: spegni questa voce."},
            {"Posizione e aspetto dell'ora", "L'ora la scrive l'orologio, non l'app. I quadranti lasciano libero lo spazio in basso: cambia queste voci solo se l'ora finisce altrove."},
            {"Foto nella Galleria dell'orologio", "L'orologio non sostituisce il quadrante: ne aggiunge uno a ogni invio, fino a 20, e toccandolo mostra quelli vecchi. Con il tuo sì l'app lascia solo quello attuale e rilegge l'elenco per controllare."},
            {"Ore del grafico", "Quanto passato mostrano i grafici: 1, 3 o 6 ore."},
            {"Soglie e colori", "Tre soglie e quattro colori, uno per fascia. Cambiano solo il quadrante e il ritmo degli aggiornamenti: soglie, target e allarmi di AAPS restano come sono."},

            {"Aggiornamenti"},
            {"Aggiorna l'orologio adesso", "Manda subito il quadrante, senza aspettare la prossima lettura."},
            {"Aggiornamento automatico", "Se lo spegni l'app non tocca più l'orologio. Sul quadrante resta l'ultima glicemia, con la sua scadenza. Spegnilo prima di aggiornare il firmware dell'orologio."},
            {"Pausa per allenamento", "Per un'ora toglie la glicemia dal quadrante e non tocca l'orologio, poi riprende da sola."},
            {"Equilibrato", "Aggiorna a ogni lettura se la glicemia si muove, è fuori dalle soglie o sta per uscirne. Se è ferma salta una lettura su due. Dalle 23 alle 7, o con l'orologio sotto il 20%, si comporta come Risparmio."},
            {"Ogni lettura", "Un aggiornamento ogni 5 minuti, sempre: è il più puntuale e quello che consuma di più."},
            {"Risparmio", "Un aggiornamento ogni 10 minuti circa. Torna a ogni lettura vicino alla soglia bassa, se è prevista una discesa sotto, quando attraversi una soglia o cambia il target temporaneo."},
            {"Consumo al giorno", "Misurato, non stimato: l'app legge la batteria dell'orologio a ogni collegamento. Comprende tutto l'uso dell'orologio, non solo il quadrante. Per sapere quanto pesa un ritmo provane due e confronta."},

            {"AAPS"},
            {"Calcolatore e target temporaneo", "Aprono AAPS su questo telefono: scegli e confermi lì. Dall'orologio non si può, perché AAPS non accetta questi comandi da altre app del telefono."},

            {"Huawei Health"},
            {"Convivenza", "A ogni aggiornamento l'app prende l'orologio per pochi secondi, poi Huawei Health si ricollega da sola. Tutte le sue funzioni restano. In quei secondi non arrivano notifiche."},
            {"Se spegni la convivenza", "L'app tiene sempre l'orologio e lo lascia a Huawei Health solo quando la apri. Serve se Health non si ricollega da sola. Finché lo tiene, le notifiche del telefono non arrivano al polso."},
            {"Riconosci quando la apro", "Con questo permesso l'app non interrompe Huawei Health mentre la stai usando."},

            {"Avvisi"},
            {"Avvisi di glicemia", "Una notifica che arriva al polso direttamente dall'app e, se la inoltra, anche da Huawei Health: può quindi arrivare doppia. Parte quando esci dalle soglie impostate in AAPS o ci rientri. Durante la pausa passa solo da Huawei Health. Non sostituisce gli allarmi di AAPS e di BYODA."},
            {"Glicemia nel calendario", "Scrive l'ultima glicemia in un evento del telefono, per le app che portano il calendario sull'orologio. Le app che leggono il calendario la vedranno."},

            {"Registro"},
            {"Codice dell'orologio per Huawei", "Il numero con cui Huawei riconosce il tuo orologio. Serve solo per firmare un'app fatta per lui: lo si incolla nel sito per sviluppatori."},
            {"Copia e invia il registro", "Raccoglie che cosa ha fatto l'app e che cosa ha risposto l'orologio. Non contiene glicemie, dosi, testi delle notifiche, indirizzi o codici."},
    };
}
