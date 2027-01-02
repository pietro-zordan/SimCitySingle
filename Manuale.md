# SimCity Lite — Manuale di gioco

Edizione **Città sul mare**. Il manuale descrive le regole della partita, i costi e gli effetti delle scelte del giocatore.

## 1. Obiettivo e avanzamento della partita

La città parte con **2.500 €**. L'obiettivo è far crescere la popolazione e sviluppare un'economia in grado di sostenere la manutenzione, controllando energia, lavoro, inquinamento, felicità e traffico.

- **Budget**: denaro disponibile per costruzioni, acquisti e altri pagamenti.
- **Economy**: entrate ordinarie della città per turno, prima della manutenzione.
- **Population**: abitanti presenti.
- **Unemployed / vacant jobs**: abitanti senza lavoro e posti di lavoro non coperti.
- **Happiness / Pollution**: felicità e inquinamento complessivi, espressi in punti.
- **Next Tick**: avanza di un turno, aggiornando la simulazione. Tenendo premuto il pulsante si possono avanzare fino a cinque turni consecutivi; la sequenza si interrompe quando un evento o un'altra situazione richiede attenzione.

Il tempo di gioco e i tick non coincidono: alcuni servizi, come le consegne portuali e le partite di calcio, dipendono anche dal tempo che trascorre mentre la partita è aperta.

## 2. Mappa e costruzioni

Gli edifici devono essere costruiti su celle libere accanto a una strada. Il porto deve trovarsi anche sulla costa; lo stadio richiede uno spazio libero di 3 × 3 celle con una strada lungo almeno un lato. Le costruzioni possono richiedere energia disponibile, personale, condizioni ambientali o un determinato tick di sblocco.

È possibile iniziare reti stradali indipendenti in punti differenti della mappa. La griglia supporta dimensioni da 20 × 20 a 40 × 40. Quando l'occupazione raggiunge il 99%, la mappa si espande di dieci celle per dimensione, fino al limite di 40. L'espansione può essere rimandata durante una ricostruzione assicurativa.

### Costi e disponibilità

Prezzi base in euro, prima di eventuali modifiche dovute alla politica cittadina. La manutenzione è addebitata a ogni tick.

| Costruzione | Costo | Manutenzione/tick | Disponibilità |
| --- | ---: | ---: | --- |
| Strada classica | 50 | 2 | Inizio |
| Zona residenziale | 200 | 5 | Inizio |
| Zona commerciale | 300 | 30 | Inizio, 30 disoccupati |
| Zona industriale | 600 | 200 | Inizio, 100 disoccupati e inquinamento < 3.500 |
| Parco | 150 | 10 | Inizio |
| Centrale elettrica | 800 | 40 | Inizio |
| Banca | 800 | 60 | Tick 30 |
| Impresa edile | 1.000 | 40 | Tick 40 |
| Polizia | 1.200 | 120 | Tick 50 |
| Impianto di trattamento rifiuti | 1.700 | 160 | Tick 70 |
| Base militare | 2.250 | 300 | Tick 80 |
| Vigili del fuoco | 1.500 | 150 | Tick 120 |
| Porto | 75.000 | 250 | Tick 400 |
| Stadio | 150.000 | — | Tick 650 |
| Casinò | 250.000 | 500 | Tick 850 |
| Centrale nucleare | 3.000 | 250 | Quando occorre estendere la rete energetica |

Le strade non possono essere demolite; possono essere potenziate se lo spazio e gli innesti lo consentono. Per demolire altri edifici occorre almeno un'impresa edile alimentata. Ogni impresa alimentata mette a disposizione un intervento; ogni intervento utilizzato torna disponibile dopo 10 tick.

## 3. Strade, traffico e congestione

Con la congestione attiva sono disponibili cinque categorie stradali, anche sulle mappe 20 × 20.

| Categoria | Larghezza (celle) | Capacità | Costo per tratto | Manutenzione per tratto/tick |
| --- | ---: | ---: | ---: | ---: |
| Classica | 1 | 100 | 50 € | 2 € |
| 4 corsie | 1 | 250 | 150 € | 4 € |
| 6 corsie | 2 | 450 | 300 € | 7 € |
| Superstrada | 2 | 800 | 600 € | 12 € |
| Autostrada | 3 | 1.500 | 1.000 € | 20 € |

Per realizzare un percorso, selezionare la categoria stradale e trascinare sulla mappa. Si possono costruire rettilinei e percorsi con svolte, purché tutta la fascia sia libera e gli innesti siano compatibili. Le strade larghe non consentono normali incroci laterali attraverso lo spartitraffico; per collegare categorie differenti bisogna rispettare geometria e ordine delle categorie.

### Domanda di traffico

Il carico dipende dagli edifici, dalla popolazione, dall'organico e dagli spostamenti generati dalla città. I principali valori base sono:

| Origine | Domanda base |
| --- | ---: |
| Residenziale | 30 |
| Commerciale | 20 |
| Industriale | 50 |
| Parco | 5 |
| Centrale elettrica / nucleare | 15 / 25 |
| Banca / impresa edile | 15 / 30 |
| Polizia / vigili del fuoco | 15 / 15 |
| Base militare | 25 |
| Impianto rifiuti | 40 |
| Porto | 150 |
| Stadio | 120 (360 durante una partita) |
| Casinò | 60 |

La domanda effettiva non è necessariamente uguale al valore base: per esempio, la domanda delle abitazioni è proporzionale agli abitanti e quella degli edifici economici alimentati all'organico; un negozio in sciopero non genera domanda.

### Effetti della congestione

| Carico rispetto alla capacità | Livello | Perdita economica di riferimento | Velocità relativa | Inquinamento per tratto |
| --- | --- | ---: | ---: | ---: |
| Fino al 60% | Scorrevole | 0% | 100% | 0 |
| Oltre 60%–85% | Moderato | 0% | 88% | 0 |
| Oltre 85%–100% | Intenso | 10% | 70% | 0 |
| Oltre 100%–150% | Congestione | 25% | 48% | +10 |
| Oltre 150% | Blocco | 50% | 30% | +25 |

La perdita effettiva di un edificio dipende dai percorsi utilizzati, non semplicemente dalla strada adiacente. La congestione può ridurre i guadagni di industrie e negozi, peggiorare la felicità delle abitazioni, ritardare le consegne al porto e ostacolare i vigili del fuoco.

### Code e senso di marcia

Chi si avvicina a un tratto trafficato rallenta già prima di raggiungerlo. La coda segue le curve, si attenua con la distanza e perde metà della sua intensità a ogni incrocio. Una strada più capiente può assorbirla. Se più code interessano lo stesso senso di marcia, prevale quella più intensa.

| Carico nel punto critico | Lunghezza massima della coda |
| --- | ---: |
| Fino al 60% | Nessuna |
| Oltre il 60% e fino all'85% | 1 tratto |
| Oltre l'85% e fino al 100% | 2 tratti |
| Oltre il 100% e fino al 150% | 4 tratti |
| Oltre il 150% e fino al 200% | 6 tratti |
| Oltre il 200% | 8 tratti |

Attivando **Traffico**, il colore di ogni tratto indica il senso di marcia più rallentato. Passando il mouse sulla strada si vedono i veicoli per tick e, separatamente, le frecce con il carico equivalente dovuto alle code. Per esempio, con un carico locale del 150% su una strada classica, chi si avvicina da quattro tratti di distanza incontra in ordine il 78%, il 96%, il 114% e il 132%, se la strada rimane libera e senza incroci. Chi si allontana dal punto critico resta libero da quella coda.

Disattivando la congestione nelle impostazioni si eliminano domanda e penalità del traffico, e le strade avanzate vengono convertite in strade classiche senza addebiti o rimborsi. Riattivare l'opzione non ricostruisce automaticamente le categorie precedenti.

### Semafori

Clicca sulla **casella centrale di un incrocio** a T o a quattro vie. Nel pannello scegli il lato da cui arrivano i veicoli. Usa **+** per installare un semaforo e **−** per rimuoverlo. Entrambe le operazioni sono gratuite. Puoi scegliere solo ingressi collegati e mettere un solo semaforo per ingresso.

| Installati | Funzionamento |
| ---: | --- |
| 1 | Rimane spento. |
| 2 | Si attiva la prima coppia. |
| 3 | I primi due restano attivi. Il terzo rimane spento. |
| 4 | Sono attivi tutti e quattro. |

Il gioco salva l'ordine di installazione. Se rimuovi un semaforo, ricompone le coppie nell'ordine dei semafori rimasti. Agli ingressi senza un semaforo attivo valgono le normali precedenze.

Gli ingressi opposti condividono il colore. Ogni asse ha 6 secondi di verde e 1,5 secondi di giallo. Segue 1 secondo di rosso per tutti i semafori attivi prima del verde sull'altro asse. Il ciclo continua anche senza avanzare i tick. Al giallo chi è troppo vicino per frenare completa il passaggio. Anche col verde, le auto lasciano spazio a chi sta già attraversando.

## 4. Popolazione, occupazione ed economia

Una zona residenziale può ospitare fino a **50 abitanti**. Se alimentata, la popolazione cresce; senza corrente diminuisce e l'edificio può infine scomparire.

I posti di lavoro degli edifici alimentati vengono coperti in funzione della popolazione disponibile. In caso di carenza di abitanti, i lavoratori sono ripartiti proporzionalmente fra i posti disponibili. Un blackout libera i posti dell'edificio; lo sciopero, invece, mantiene i lavoratori assegnati.

| Parametro | Zona commerciale | Zona industriale |
| --- | ---: | ---: |
| Posti di lavoro | 30 | 100 |
| Consumo elettrico | 200 | 1.000 |
| Produzione iniziale/tick | 50 € | 170 € |
| Produzione ordinaria a piena maturità/tick | 150 € | 595 € |
| Inquinamento a piena attività | +150 | +600 |
| Felicità a piena attività | +150 | −200 |

La crescita economica naturale aumenta di 0,03 per tick di attività fino al moltiplicatore 3 per i negozi e 3,5 per le industrie. I ricavi effettivi dipendono anche dal personale, dalla politica cittadina, dagli eventi e dal traffico. Un edificio economico senza energia o senza lavoratori non produce; un negozio in sciopero sospende l'attività.

### Bilancio e fallimento

In condizioni ordinarie:

**Variazione del budget = Economy − manutenzione complessiva**

Si aggiungono poi entrate straordinarie, acquisti, eventi, rimborsi e altri costi. Anche l'amministrazione genera costi progressivi per popolazione:

| Fascia di abitanti | Costo per abitante nella fascia/tick |
| --- | ---: |
| Primi 500 | 0 € |
| Da 501 a 1.500 | 0,25 € |
| Da 1.501 a 3.000 | 0,50 € |
| Oltre 3.000 | 0,80 € |

Il costo totale viene arrotondato in euro. La manutenzione è dovuta anche quando un edificio non genera reddito. Il fallimento avviene dopo **15 tick consecutivi** con budget negativo ed economia inferiore alla manutenzione; se una delle due condizioni cessa, il contatore si azzera.

## 5. Energia

Una centrale elettrica ordinaria genera fino a **6.000 unità** e serve le celle entro tre caselle nelle due direzioni (area 7 × 7, esclusa la centrale stessa). Quando la capacità locale non basta, gli edifici possono perdere alimentazione e vengono ricollegati quando torna disponibile energia sufficiente.

La capacità complessiva iniziale della rete è di **10.000 unità**. Non si può aggiungere una costruzione che superi la capacità della rete senza prima estenderla.

La centrale nucleare costa 3.000 € e aumenta la capacità complessiva di 10.000 unità. Non sostituisce le centrali elettriche locali. Produce +300 di inquinamento e −800 di felicità, oltre a 250 € di manutenzione per tick. La rimozione o distruzione può provocare un'esplosione con raggio di quattro celle e reazioni a catena.

## 6. Felicità, inquinamento e politiche

- **Parco**: +400 felicità, −250 inquinamento.
- **Impianto rifiuti**: −1.500 inquinamento quando alimentato, consumo di 400 unità di energia.
- **Industrie**: non possono essere costruite con inquinamento pari o superiore a 3.500.
- **Eventi negativi**: possono applicare penalità temporanee alla felicità, che vengono recuperate gradualmente (100 punti per tick quando non si applicano nuove penalità).
- **Congestione**: può aggiungere inquinamento e ridurre la felicità.
- La generazione automatica dell'erba è disabilitata.

### Politiche cittadine

| Politica | Economia | Inquinamento | Prezzo industria | Prezzo parco |
| --- | ---: | --- | ---: | ---: |
| Standard | Invariata | Invariato | 600 € | 150 € |
| Ambientale | −25% | −25% se positivo, più favorevole se negativo | 700 € | 100 € |
| Industriale | +25% | +25% se positivo, meno favorevole se negativo | 500 € | 200 € |

Dopo un cambio di politica occorre attendere **12 tick** prima di cambiarla di nuovo.

## 7. Banche e assicurazioni

### Prestiti

Dal tick 30 si possono costruire banche. È necessaria almeno una banca alimentata per richiedere un prestito.

- Importo massimo: 1.000 € per banca alimentata.
- Scadenza: dopo 3 tick.
- Rimborso: 150% della somma ricevuta.
- Intervallo minimo fra prestiti: 15 tick.

Il rimborso viene addebitato anche se porta il budget sotto zero.

### Sconti bancari

Ogni banca **alimentata** concede il 5% di sconto sulle assicurazioni e sulla protezione nucleare. Il tetto è del **50%**, raggiunto con 10 banche alimentate. Banche ulteriori aumentano la capacità di prestito, non lo sconto. Senza banche alimentate non è possibile acquistare o estendere le coperture.

### Protezione antincendio nucleare

Costa 2.000 € per centrale non ancora protetta, prima dello sconto bancario (1.000 € con lo sconto massimo). La protezione viene applicata alle centrali nucleari presenti che ne sono prive. Impedisce la distruzione dovuta a incendi, non a ogni altra causa.

### Assicurazione tsunami

Copre gli edifici assicurabili nella fascia di quattro celle da ciascun bordo. Il costo è la somma delle costruzioni ancora da assicurare, meno lo sconto bancario.

| Costruzione | Premio base |
| --- | ---: |
| Parco | 60 € |
| Residenziale | 80 € |
| Commerciale | 120 € |
| Industriale / impresa edile | 200 € |
| Centrale elettrica | 240 € |
| Banca | 160 € |
| Polizia / vigili del fuoco | 200 € |
| Impianto rifiuti | 250 € |
| Base militare | 300 € |
| Porto | 1.750 € |
| Stadio | 4.500 € |
| Casinò | 7.500 € |

Le nuove costruzioni non sono assicurate automaticamente: occorre acquistare un'estensione. Le coperture già acquistate restano valide anche durante un blackout o se non vi sono più banche alimentate.

Dopo uno tsunami vengono ricostruiti fino a cinque edifici assicurati per tick; durante la ricostruzione i lotti sono riservati. Gli edifici ripristinano il loro stato precedente, ma le navi e gli ordini perduti di un porto distrutto non vengono ricreati. La centrale nucleare ha una protezione antincendio separata e non rientra nell'assicurazione tsunami.

## 8. Merci, magazzino e porto

I negozi possono specializzarsi in **abbigliamento, alimentari o arredamento**. A organico completo un negozio produce una unità della propria merce ogni due tick. Con organico ridotto la produzione è più lenta; blackout e scioperi la sospendono senza perdere il lavoro parziale.

Il magazzino è comune a tutta la città e ha una capacità di **150 unità per categoria di prodotto**.

### Commercio marittimo

Il porto è disponibile dal tick 400, costa 75.000 €, richiede una posizione sulla costa accanto a una strada e ha una manutenzione di 250 € per tick. Non genera una rendita fissa: incassa dalle consegne alle portacontainer.

Ogni porto può ricevere al massimo tre navi in una finestra mobile di dodici tick. Il limite è indipendente per ciascun porto e comprende anche le navi in attesa, partite o perdute. Il molo ospita al massimo una nave in servizio e una in attesa.

Gli ordini contengono lotti da dieci unità, distribuiti fra una o più categorie di prodotto.

| Quantità totale richiesta | Ricavo alla consegna |
| ---: | ---: |
| 30 unità | 2.500 € |
| 50 unità | 4.000 € |
| 100 unità | 7.500 € |

Il pagamento avviene una sola volta e soltanto quando sono disponibili tutte le quantità richieste e ogni categoria è raggiungibile attraverso una rete stradale percorribile da almeno un negozio operativo. Il completamento dipende anche dal trasporto dei camion in tempo reale; la congestione può aggiungere ritardi espressi in tick. La sola presenza delle merci in magazzino non garantisce quindi l'incasso.

## 9. Sicurezza e criminalità

Le attività criminali possono comparire dal tick 50, con probabilità crescente in base all'economia cittadina, fino al 25% per il tentativo di comparsa. Riducono economia e felicità.

I gruppi terroristici possono comparire quando la felicità rimane sotto −50 per otto tick o diminuisce bruscamente (almeno 1.200 punti rispetto a uno dei tre tick precedenti). Possono essere presenti fino a tre gruppi; fra nuove comparse intercorrono almeno dieci tick. Ogni gruppo attivo può causare la perdita di 15 abitanti per tick, nei limiti della popolazione presente.

### Polizia e basi militari

| Servizio | Sblocco | Intervento | Attesa dopo intervento |
| --- | ---: | --- | ---: |
| Polizia alimentata | 50 | Attività criminali attive da almeno 3 tick o gruppi terroristici da almeno 5 | 15 tick |
| Base militare alimentata | 80 | Gruppi terroristici attivi da almeno 2 tick | 12 tick |

### Difesa missilistica

Il sistema richiede almeno una base militare e ha un costo base di 20.000 €. Lo sconto è del 5% per base militare presente, fino al 30%; è distinto dagli sconti bancari.

Può intercettare fino a tre missili. Ripristinare un utilizzo costa 300 € senza sconti; **Restore to 3** ripristina tutti gli utilizzi mancanti se il budget è sufficiente.

## 10. Incendi e vigili del fuoco

Gli incendi possono propagarsi fra costruzioni adiacenti. Le strade non bruciano. Senza caserme, i parchi sono particolarmente vulnerabili.

Le caserme dei vigili del fuoco si sbloccano al tick 120. Ciascuna costa 1.500 €, ha 150 € di manutenzione per tick e non richiede energia. Le caserme riducono la probabilità di propagazione: la base ordinaria è 50%, ridotta di dieci punti percentuali per generazione di propagazione e per caserma, fino a zero. La congestione può aumentare il rischio.

I mezzi utilizzano percorsi stradali praticabili e vengono assegnati ai focolai in funzione delle distanze e della disponibilità delle caserme.

| Lunghezza del percorso stradale | Probabilità di salvataggio |
| --- | ---: |
| Fino a 5 celle | 100% |
| 6–10 | 90% |
| 11–15 | 75% |
| 16–20 | 60% |
| 21–30 | 40% |
| Oltre 30 | 20% |

La protezione antincendio delle centrali nucleari è indipendente dagli interventi dei camion.

## 11. Eventi casuali e scioperi

Può essere attivo un solo evento ordinario alla volta. Lo sciopero è un'eccezione: può iniziare durante un altro evento e altri eventi possono iniziare mentre è in corso.

Le soglie di sblocco sono riferite al tick raggiunto: un evento disponibile dal tick 500 può iniziare già in quel turno.

| Evento | Sblocco | Durata | Effetto principale |
| --- | ---: | --- | --- |
| Attacco hacker | Inizio | 5 tick | Sospende una centrale elettrica |
| Crisi energetica | Inizio | 5 tick | +35 € di costo per tick per ogni edificio alimentato che consuma energia |
| Boom economico | Inizio | 5 tick | Bonus temporaneo del 30–80% alla produzione economica di negozi e industrie, anche maturi |
| Incendio | Inizio | Variabile | Propagazione e possibile distruzione di edifici |
| Tsunami | Inizio | 3 tick | Colpisce le quattro file di celle lungo un bordo; penalità alla felicità |
| Attacco missilistico | Tick 350 | 1 tick | Danni a edifici e felicità, salvo intercettazione |
| Terremoto | Tick 500 | 3 tick | Colpisce una riga o colonna, −700 felicità per tick |

Il boom non modifica il limite della crescita naturale: al termine i ricavi ritornano al livello ordinario. La crisi energetica può portare il budget sotto zero. Lo tsunami distrugge anche i parchi, ma risparmia strade ed erba. L'invasione nemica e l'evento UFO sono attualmente disabilitati.

### Sciopero

Con felicità negativa cresce il rischio di sciopero. Sono coinvolgibili i negozi alimentati che hanno lavoratori.

| Felicità | Probabilità per tick | Quota di negozi operativi coinvolgibili |
| ---: | ---: | ---: |
| −1.000 | 1% | 5% |
| −5.000 | 5% | 25% |
| −10.000 | 10% | 50% |
| −16.000 | 16% | 80% |
| −25.000 o inferiore | 25% | 80% |

Il numero di negozi è arrotondato per eccesso. I negozi chiusi sospendono reddito, produzione di merci e relativi impatti di felicità e inquinamento, ma mantengono personale ed alimentazione. Non esiste una durata fissa: al migliorare della felicità i negozi riaprono gradualmente; se la situazione peggiora ne possono chiudere altri. Lo sciopero termina quando la felicità torna non negativa o non rimangono negozi coinvolti.

### Mostro marino e condizioni meteorologiche

Dal tick 400 il mostro marino può comparire con probabilità dell'1% per tentativo valido, con un intervallo minimo di 50 tick fra incontri e senza sovrapposizione con un incendio. Può attaccare le navi, facendo perdere una consegna non ancora pagata. Durante l'emergenza l'avanzamento può essere bloccato.

La pioggia impedisce l'avvio casuale degli incendi; i temporali possono causare incendi tramite fulmini. Il congelamento del mare può provocare il naufragio di una nave da crociera in corso, con perdita di popolazione.

## 12. Stadio, calcio e casinò

Lo stadio si sblocca al tick 650. Costa 150.000 €, occupa nove celle e richiede cinque tick per completare la costruzione. È possibile avere un solo stadio, anche durante una ricostruzione.

Una volta aperto, fornisce +3.000 felicità, +2.400 inquinamento e 150 € per tick. Le partite ufficiali seguono un calendario di sette giorni di gioco e danno un ricavo di 4.500 € per partita, indipendentemente dal risultato. Le amichevoli non generano il ricavo dei biglietti.

Il casinò è disponibile dal tick 850, costa 250.000 €, consuma 300 unità di energia e ha una manutenzione di 500 € per tick. Quando alimentato produce un ricavo casuale fra 500 e 2.000 € per tick.

Le partite ufficiali possono offrire scommesse attraverso il casinò. La puntata è sottratta dal budget, viene liquidata in base all'esito e alle quote, e può essere rimborsata se lo stadio diventa indisponibile prima della conclusione prevista. Le serate VIP effettive possono generare ulteriori 2.000 €. Le crociere richiedono un porto e un casinò alimentato.

## 13. Altre scelte e salvataggio

Al tick 500 viene presentata una scelta relativa alla loggia massonica. Occorre rispondere per proseguire e la scelta non può essere modificata. Accettando, la loggia può comparire automaticamente quando esistono spazio e condizioni di costruzione adeguati.

Con **Save Game** si possono conservare costruzioni, budget, tick, politiche, prestiti, eventi attivi, assicurazioni, scorte di merci e ordini portuali, calendario calcistico e altre informazioni della simulazione. Riaprendo un salvataggio, i singoli movimenti dei veicoli e delle navi possono ripartire da una posizione ricostruita, anziché riprendere esattamente lo stesso fotogramma.

## 14. Avvio del gioco

Sono necessari JDK 17 e Apache Maven.

Dalla cartella del file `pom.xml`:

```bash
mvn clean javafx:run
```

Per eseguire i test:

```bash
mvn test
```
