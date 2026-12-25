import bridge from '../../common/bridge.js';

// Quello che si vede qui arriva sempre dal telefono: l'orologio non calcola e non decide niente.
// Ogni richiesta porta un numero e l'ora; il telefono scarta quelle vecchie o ripetute. La conferma usa il
// gettone che AAPS ha creato per quella sola proposta. L'insulina non si può erogare da qui.
var numero = 0;
var attesa = null;      // numero della richiesta in corso
var gettone = '';
var scade = 0;          // la proposta di AAPS vale fino a quest'ora
var fineLettura = 0;    // oltre quest'ora la glicemia non è più attuale
var timer = null;
var modo = 0;           // 0 target, 1 calcolatore
var uno = 140;
var due = 60;
var mmol = false;

function adesso() {
    return Math.floor(new Date().getTime() / 1000);
}

function glicemia(v) {
    return mmol ? String(Math.round(v / 1.80182) / 10).replace('.', ',') : String(v);
}

export default {
    data: {
        vista: 0,
        lettura: '',
        bg: '--',
        colore: '#FFFFFF',
        sotto: '',
        stato: 'Aspetto il telefono',
        titolo: '',
        testoUno: '',
        testoDue: '',
        conDurata: true,
        azione: '',
        detto: '',
        daConfermare: false,
        chiudi: 'Chiudi'
    },
    onInit() {
        var io = this;
        numero = adesso();
        bridge.listen(function (m) { io.ricevi(m); });
        bridge.start(function (problema) {
            if (problema) {
                io.stato = 'Collegamento: ' + problema;
            } else {
                io.saluta();
            }
        });
        timer = setInterval(function () { io.controlla(); }, 5000);
    },
    onDestroy() {
        clearInterval(timer);
        timer = null;
        bridge.listen(null);
    },
    saluta() {
        var io = this;
        bridge.send({ t: 'ciao', v: 1 }, function (ok) {
            if (!ok) {
                io.stato = 'Telefono non collegato';
            }
        });
    },
    controlla() {
        if (fineLettura > 0 && adesso() > fineLettura) {
            this.colore = '#98989F';
            this.stato = 'Glicemia scaduta: guarda il telefono';
        }
        if (this.vista === 2 && this.daConfermare && adesso() > scade) {
            this.esito('Tempo scaduto', 'La proposta non vale più. Non è stato cambiato niente.');
        }
        // Senza risposta non si sa se la richiesta è arrivata: lo si dice.
        if (attesa && adesso() > attesa.fino) {
            this.esito('Nessuna risposta', attesa.conferma ? 'Non so se AAPS l\'ha applicato: controlla sul telefono.' : 'Il telefono non ha risposto. Non è stato cambiato niente.');
        }
        if (this.vista === 0) {
            this.saluta();
        }
    },
    ricevi(m) {
        if (m.t === 'dati') {
            mmol = !!m.mmol;
            this.bg = m.bg + ' ' + (m.f || '');
            this.colore = m.k || '#FFFFFF';
            this.lettura = m.o || '';
            this.sotto = m.x || '';
            fineLettura = m.s || 0;
            this.stato = m.cmd ? 'Collegato ad AAPS' : 'Solo lettura: AAPS non accetta comandi';
            this.controlla();
        } else if (m.t === 'chiedi' && attesa && m.id === attesa.id) {
            attesa = null;
            gettone = m.k || '';
            scade = adesso() + Math.min(60, m.s || 30);
            this.titolo = m.h || 'Confermi?';
            this.detto = m.x || '';
            this.daConfermare = gettone !== '';
            this.chiudi = gettone !== '' ? 'No' : 'Chiudi';
            this.vista = 2;
        } else if (m.t === 'esito' && attesa && m.id === attesa.id) {
            this.esito(m.ok ? 'Fatto' : 'Non fatto', m.x || '');
        }
    },
    esito(titolo, testo) {
        attesa = null;
        gettone = '';
        this.titolo = titolo;
        this.detto = testo;
        this.daConfermare = false;
        this.chiudi = 'Chiudi';
        this.vista = 2;
    },
    manda(m, conferma) {
        var io = this;
        numero = numero + 1;
        m.id = numero;
        m.q = adesso();
        attesa = { id: numero, fino: adesso() + 20, conferma: conferma };
        this.titolo = 'Aspetta';
        this.detto = conferma ? 'Mando la conferma ad AAPS' : 'Chiedo ad AAPS';
        this.daConfermare = false;
        this.chiudi = 'Chiudi';
        this.vista = 2;
        bridge.send(m, function (ok) {
            if (!ok) {
                io.esito('Telefono non collegato', conferma ? 'Non so se la conferma è arrivata: controlla in AAPS sul telefono.' : 'Riprova quando il telefono è collegato.');
            }
        });
    },
    scrivi() {
        this.testoUno = modo === 0 ? glicemia(uno) : uno + ' g';
        this.testoDue = due + ' min';
    },
    apriTarget() {
        modo = 0;
        uno = 140;
        due = 60;
        this.titolo = 'Target temporaneo';
        this.azione = 'Chiedi ad AAPS';
        this.conDurata = true;
        this.scrivi();
        this.vista = 1;
    },
    apriCalcolo() {
        modo = 1;
        uno = 20;
        this.titolo = 'Carboidrati';
        this.azione = 'Calcola';
        this.conDurata = false;
        this.scrivi();
        this.vista = 1;
    },
    menoUno() {
        uno = Math.max(modo === 0 ? 80 : 5, uno - 5);
        this.scrivi();
    },
    piuUno() {
        uno = Math.min(modo === 0 ? 200 : 150, uno + 5);
        this.scrivi();
    },
    menoDue() {
        due = Math.max(15, due - 15);
        this.scrivi();
    },
    piuDue() {
        due = Math.min(480, due + 15);
        this.scrivi();
    },
    chiedi() {
        if (modo === 0) {
            this.manda({ t: 'target', mg: uno, min: due }, false);
        } else {
            this.manda({ t: 'calcola', g: uno }, false);
        }
    },
    chiediFine() {
        this.manda({ t: 'fine' }, false);
    },
    conferma() {
        var g = gettone;
        gettone = '';
        if (g === '' || adesso() > scade) {
            this.esito('Tempo scaduto', 'Non è stato cambiato niente.');
            return;
        }
        this.manda({ t: 'si', k: g }, true);
    },
    torna() {
        gettone = '';
        // Una conferma già mandata può ancora avere effetto: la risposta si aspetta e si mostra comunque.
        if (!attesa || !attesa.conferma) {
            attesa = null;
        }
        this.vista = 0;
    }
};
