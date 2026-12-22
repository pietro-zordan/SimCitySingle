# SimCity ottimizzato

Questo ramo sperimentale mantiene JavaFX, il modello e il formato dei salvataggi.
Non modifica le probabilità degli eventi o le regole del gameplay.

## Prestazioni

- Due Canvas sostituiscono i nodi grafici per cella: uno per gli edifici, uno per gli effetti.
- Le celle cambiate vengono ridisegnate individualmente; gli effetti attraversano soltanto le posizioni interessate.
- Una singola fotografia della griglia conserva i colori per la dissolvenza del terremoto.
- Il tooltip condiviso evita di aggiornare tutte le centrali quando il puntatore non è sopra di esse.
- Gli indici delle celle occupate e delle centrali sono ordinati per coordinate e aggiornati dalla Cell.
- Lo scollegamento per sovraccarico sottrae il consumo rimosso dalla somma corrente.
- Il terremoto aggiorna i collegamenti stradali una sola volta. Le riconnessioni elettriche restano sequenziali per conservare le priorità della versione originale.
- Viene creato soltanto l'evento casuale selezionato, mantenendo le probabilità.

## Profiler opzionale

Per attivarlo, aggiungere alle VM options della configurazione Java/IntelliJ:

```
-Dsimcity.perf=true
```

Durante la partita, ogni cinque secondi la console mostra impulsi JavaFX al secondo, memoria heap JVM e tempi medi/massimi delle fasi del tick, del refresh della GUI e del rendering degli effetti.

Gli impulsi JavaFX non sono una misura dei fotogrammi effettivamente presentati dalla GPU. L'heap JVM non comprende la memoria nativa della grafica e dell'audio. Il profiler stesso ha un piccolo costo: lasciarlo disattivato durante l'uso normale.

## Controlli di regressione

```bash
mvn -Dtest=GridOptimizationTest,EarthquakeTest,GridTest test
```

Per confrontare i rami, usare lo stesso JDK, lo stesso salvataggio, lo stesso hardware e impostazioni grafiche. Provare anche zoom, trascinamento stradale, terremoto, tsunami, esplosioni, blackout, loggia e UFO. Per confronti di memoria e CPU dell'intero processo usare gli stessi strumenti esterni su entrambi i rami.
