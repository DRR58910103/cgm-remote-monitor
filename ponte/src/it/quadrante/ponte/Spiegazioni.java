package it.quadrante.ponte;

/** Che cosa fa ogni funzione e che cosa significa ogni segno del quadrante. Titolo e testo, a coppie; i capitoli non hanno testo. */
final class Spiegazioni {

    private Spiegazioni() { }

    static final String[][] VOCI = {
            {"Che cosa c'è sul quadrante"},
            {"Numero e freccia", "L'ultima glicemia che AAPS ha usato e la sua tendenza. Il numero è giallo sopra 140, rosso sopra 180 (con la parola ALTA) e sotto 70 (con la parola BASSA), grigio e barrato se è scaduto."},
            {"+4 e ore 16:12", "La variazione rispetto a 5 minuti prima e l'ora della lettura."},
            {"Vale fino alle", "Undici minuti dopo la lettura. Se l'orologio segna un'ora successiva il numero non è più attuale: guarda AAPS."},
            {"Linea della glicemia", "Le ultime ore. È verde fra 70 e 140, gialla fra 140 e 180, rossa sotto 70 e sopra 180. Le tre righe pallide, sempre visibili, sono 70 e 180 (rosse) e 140 (gialla). Se mancano letture per più di 15 minuti la linea si interrompe."},
            {"Puntini e \"prev.\"", "I 20 minuti successivi secondo il loop di AAPS. Con carboidrati attivi è la curva che li considera, altrimenti quella dei pasti non annunciati, altrimenti quella della sola insulina. È una stima, non una misura."},
            {"IOB", "L'insulina ancora attiva, basale compresa, come la calcola AAPS. L'area blu è il suo andamento: parte da quando l'app ha cominciato a ricevere dati."},
            {"SMB", "L'ultimo microbolo e la sua ora. Le aste arancioni sono tutti gli SMB del periodo, alte in proporzione alla dose."},
            {"Rombo bianco", "Un bolo dato da te, con le unità accanto. \"4+1,5\" sono due boli vicini."},

            {"Le linee sul bordo"},
            {"Ibrido", "Il tempo gira in senso orario, da in basso a sinistra fino a ora, in basso a destra. Fuori la glicemia, con i puntini della previsione; i cerchi pallidi sono 70, 140 e 180. Dentro la fascia blu dell'IOB con le tacche arancioni degli SMB."},
            {"Orbita", "Stesso verso. Un raggio per lettura, più lungo se la glicemia è più alta. I puntini interni sono gli SMB."},
            {"Anelli", "Fuori, dall'alto in senso orario: verde la parte di letture fra 70 e 140, rossa quella sotto 70, gialla fra 140 e 180, di nuovo rossa sopra 180; la percentuale in basso è la parte verde. In mezzo: IOB rispetto al fondo scala del grafico. Dentro: l'ultimo SMB rispetto al più grande."},
            {"Infografico", "In alto a sinistra la glicemia e in alto a destra la previsione, su una scala da 40 a 300 con un pallino sul valore. In basso a sinistra l'IOB, in basso a destra l'ultimo SMB."},
            {"Strumento", "Scala da 40 a 300: la lancetta bianca è la glicemia, il pallino la previsione."},
            {"Neon", "Il bordo è solo decorazione."},

            {"Quadrante"},
            {"I 15 stili", "Tocca una miniatura: dopo due secondi arriva sull'orologio. L'anteprima mostra data, ora e passi dove li scrive l'orologio."},
            {"Foto nella Galleria dell'orologio", "L'orologio non sostituisce il quadrante: ne aggiunge uno a ogni invio, fino a 20, e toccandolo mostra quelli vecchi. Con il tuo sì l'app lascia solo quello attuale e rilegge l'elenco per controllare."},
            {"Ore del grafico", "Quanto passato mostrano i grafici: 1, 3 o 6 ore."},

            {"Aggiornamenti"},
            {"Aggiorna l'orologio adesso", "Manda subito il quadrante, senza aspettare la prossima lettura."},
            {"Aggiornamento automatico", "Se lo spegni l'app non tocca più l'orologio. Sul quadrante resta l'ultima glicemia, con la sua scadenza. Spegnilo prima di aggiornare il firmware dell'orologio."},
            {"Pausa per allenamento", "Per un'ora toglie la glicemia dal quadrante e non tocca l'orologio, poi riprende da sola."},
            {"Equilibrato", "Aggiorna a ogni lettura se la glicemia si muove, è fuori da 70–140 o sta per uscirne. Se è ferma salta una lettura su due. Dalle 23 alle 7, o con l'orologio sotto il 20%, si comporta come Risparmio."},
            {"Ogni lettura", "Un aggiornamento ogni 5 minuti, sempre: è il più puntuale e quello che consuma di più."},
            {"Risparmio", "Un aggiornamento ogni 10 minuti circa. Torna a ogni lettura sotto 80, se è prevista una discesa sotto 70 o quando attraversi una soglia."},
            {"Consumo al giorno", "Misurato, non stimato: l'app legge la batteria dell'orologio a ogni collegamento. Comprende tutto l'uso dell'orologio, non solo il quadrante. Per sapere quanto pesa un ritmo provane due e confronta."},

            {"AAPS"},
            {"Calcolatore e target temporaneo", "Aprono AAPS su questo telefono: scegli e confermi lì. Dall'orologio non si può, perché AAPS non accetta questi comandi da altre app del telefono."},

            {"Huawei Health"},
            {"Convivenza", "A ogni aggiornamento l'app prende l'orologio per pochi secondi, poi Huawei Health si ricollega da sola. Tutte le sue funzioni restano. In quei secondi non arrivano notifiche."},
            {"Se spegni la convivenza", "L'app tiene sempre l'orologio e lo lascia a Huawei Health solo quando la apri. Serve se Health non si ricollega da sola. Finché lo tiene, le notifiche del telefono non arrivano al polso."},
            {"Riconosci quando la apro", "Con questo permesso l'app non interrompe Huawei Health mentre la stai usando."},

            {"Avvisi"},
            {"Avvisi di glicemia", "Una notifica silenziosa che Huawei Health porta al polso quando esci dalle soglie impostate in AAPS o ci rientri. Non sostituisce gli allarmi di AAPS e di BYODA."},
            {"Glicemia nel calendario", "Scrive l'ultima glicemia in un evento del telefono, per le app che portano il calendario sull'orologio. Le app che leggono il calendario la vedranno."},

            {"Registro"},
            {"Copia e invia il registro", "Raccoglie che cosa ha fatto l'app e che cosa ha risposto l'orologio. Non contiene glicemie, dosi, testi delle notifiche, indirizzi o codici."},
    };
}
