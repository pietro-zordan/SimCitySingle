package model;

import java.util.*;

/* Coordina la distribuzione dell'energia della città.
   Gestisce aree servite, collegamenti, scollegamenti e riconnessioni
   senza affidare queste responsabilità alle singole centrali. */
public class EnergyManager {
    private static final int BASE_MAX_ENERGY_SERVED = 10000;
    public record ExpansionRequest(int demand, long futureDemand) { }
    private ExpansionRequest expansionRequest;
    private int maxEnergyServed = BASE_MAX_ENERGY_SERVED;

    private final Grid grid;
    private final Map<PowerPlant, Cell[]> nearbyCells = new HashMap<>();
    private final Map<PowerPlant, Queue<Construction>> servedConstructions = new HashMap<>();
    private final Map<PowerPlant, PriorityQueue<Construction>> candidatesForReconnection = new HashMap<>();

    // Crea il gestore dell'energia associato alla griglia della città.
    public EnergyManager(Grid grid) {
        if (grid == null) {
            throw new IllegalArgumentException("Grid cannot be null");
        }

        this.grid = grid;
    }

    // Se la costruzione appena inserita è una centrale, la registra nel sistema energetico.
    public void registerConstruction(Construction construction, int row, int column) {
        if (construction instanceof PowerPlant) {
            PowerPlant powerPlant = (PowerPlant) construction;
            registerPowerPlant(powerPlant, row, column);
        }
    }

    // Memorizza le 48 celle attorno alla centrale e prepara le sue code di gestione.
    private void registerPowerPlant(PowerPlant powerPlant, int plantRow, int plantColumn) {
        Cell[] cellsInRange = new Cell[48];
        int numberOfNearbyCells = 0;

        for (int row = plantRow - 3; row <= plantRow + 3; row++) {
            for (int column = plantColumn - 3; column <= plantColumn + 3; column++) {
                boolean isPlantCell = row == plantRow && column == plantColumn;
                if (grid.isInside(row, column) && !isPlantCell) {
                    cellsInRange[numberOfNearbyCells] = grid.getCell(row, column);
                    numberOfNearbyCells++;
                }
            }
        }

        nearbyCells.put(powerPlant, cellsInRange);

        if (!servedConstructions.containsKey(powerPlant)) {
            servedConstructions.put(powerPlant, new ArrayDeque<>());
        }

        if (!candidatesForReconnection.containsKey(powerPlant)) {
            candidatesForReconnection.put(powerPlant, new PriorityQueue<>(new PowerComparator()));
        }
    }

    // Aggiorna tutte le centrali attive: prima collega nuovi edifici, poi prova a ricollegare quelli rimasti senza energia.
    public void updatePowerConnections() {
        for (PowerPlant powerPlant : grid.getAllPowerPlants()) {
            if (powerPlant.isActive()) {
                serveConstruction(powerPlant);
                reconnect(powerPlant);
            }
        }
    }

    // Una minaccia può occupare solo una cella servibile senza scollegare altri edifici.
    PowerPlant findAvailablePlant(Cell cell, Construction construction)
    {
        for (PowerPlant plant : grid.getAllPowerPlants())
        {
            if (plant.isActive() && plant.getPowerCapacity() - calculateUsedPower(plant) >= construction.getPowerConsumption())
            {
                Cell[] range = nearbyCells.get(plant);
                if (range != null)
                {
                    for (Cell nearby : range)
                    {
                        if (nearby == cell)
                        {
                            return plant;
                        }
                    }
                }
            }
        }
        return null;
    }

    Set<Cell> getAvailablePoweredCells(Construction construction)
    {
        Set<Cell> result = new HashSet<>();
        for (PowerPlant plant : grid.getAllPowerPlants())
        {
            if (plant.isActive() && plant.getPowerCapacity() - calculateUsedPower(plant) >= construction.getPowerConsumption())
            {
                Cell[] range = nearbyCells.get(plant);
                if (range != null)
                {
                    for (Cell cell : range)
                    {
                        if (cell != null) result.add(cell);
                    }
                }
            }
        }
        return result;
    }

    void connectReservedConstruction(PowerPlant plant, Construction construction)
    {
        construction.connectToPowerPlant(plant);
        servedConstructions.get(plant).offer(construction);
    }

    // Posizioni e ordine delle code, non riferimenti agli oggetti Java.
    public record Position(int row, int column) { }
    public record PlantState(Position plant, boolean active, List<Position> served, List<Position> candidates) { }

    public List<PlantState> saveState()
    {
        Map<Construction, Position> positions = new IdentityHashMap<>();
        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                Construction construction = grid.getCell(row, column).getConstruction();
                if (construction != null)
                {
                    positions.put(construction, new Position(row, column));
                }
            }
        }
        List<PlantState> state = new ArrayList<>();
        for (PowerPlant plant : grid.getAllPowerPlants())
        {
            List<Position> served = new ArrayList<>();
            Queue<Construction> servedQueue = servedConstructions.get(plant);
            if (servedQueue != null)
            {
                for (Construction construction : servedQueue)
                {
                    if (positions.containsKey(construction)) served.add(positions.get(construction));
                }
            }
            List<Position> candidates = new ArrayList<>();
            // Conserva l'ordine interno dello heap anche per consumi uguali.
            PriorityQueue<Construction> queue = candidatesForReconnection.get(plant);
            if (queue != null)
            {
                for (Construction construction : queue)
                {
                    Position position = positions.get(construction);
                    if (position != null) candidates.add(position);
                }
            }
            state.add(new PlantState(positions.get(plant), plant.isActive(), served, candidates));
        }
        return state;
    }

    private Construction at(Position position)
    {
        if (position == null || !grid.isInside(position.row(), position.column())) return null;
        return grid.getCell(position.row(), position.column()).getConstruction();
    }

    public void restoreState(List<PlantState> state)
    {
        for (PowerPlant plant : grid.getAllPowerPlants()) disconnectAll(plant);
        for (PlantState saved : state)
        {
            if (!(at(saved.plant()) instanceof PowerPlant plant)) continue;
            if (saved.active()) plant.resume();
            else plant.suspend();

            for (Position position : saved.served())
            {
                Construction construction = at(position);
                if (construction != null && construction.requiresPower()
                        && !construction.isPowerPlantConnected() && isStillNearby(plant, construction))
                {
                    connectReservedConstruction(plant, construction);
                }
            }
            for (Position position : saved.candidates())
            {
                Construction construction = at(position);
                if (construction != null && construction.requiresPower() && isStillNearby(plant, construction))
                {
                    candidatesForReconnection.get(plant).offer(construction);
                }
            }
        }
    }

    // Collega alla centrale le costruzioni nella sua area finché la capacità massima non viene superata.
    public void serveConstruction(PowerPlant powerPlant) {
        Cell[] cellsInRange = nearbyCells.get(powerPlant);

        if (cellsInRange == null) {
            return;
        }

        Queue<Construction> served = servedConstructions.get(powerPlant);
        PriorityQueue<Construction> candidates = candidatesForReconnection.get(powerPlant);

        for (int i = 0; i < cellsInRange.length; i++) {
            Cell cell = cellsInRange[i];

            if (cell != null && !cell.isEmpty()) {
                Construction construction = cell.getConstruction();

                if (construction.requiresPower() && !construction.isPowerPlantConnected()
                        && !served.contains(construction) && !candidates.contains(construction)) {
                    construction.connectToPowerPlant(powerPlant);
                    served.offer(construction);
                }
            }
        }

        // Il consumo è costante per ciascun edificio: non serve risommare tutta la coda a ogni rimozione.
        int usedPower = calculateUsedPower(powerPlant);
        while (usedPower > powerPlant.getPowerCapacity() && !served.isEmpty()) {
            usedPower -= unplug(powerPlant);
        }
    }

    // Quando una centrale è sovraccarica, scollega la costruzione servita da più tempo e la mette tra i candidati al riaggancio.
    private int unplug(PowerPlant powerPlant) {
        Queue<Construction> served = servedConstructions.get(powerPlant);
        PriorityQueue<Construction> candidates = candidatesForReconnection.get(powerPlant);
        Construction unpluggedConstruction = served.poll();

        if (unpluggedConstruction != null) {
            if (unpluggedConstruction.getConnectedPowerPlant() == powerPlant) {
                unpluggedConstruction.disconnectFromPowerPlant();
            }

            candidates.add(unpluggedConstruction);
            return unpluggedConstruction.getPowerConsumption();
        }

        return 0;
    }

    // Usa l'energia rimasta per ricollegare gli edifici, dando priorità a quelli che consumano meno.
    public void reconnect(PowerPlant powerPlant) {
        PriorityQueue<Construction> candidates = candidatesForReconnection.get(powerPlant);
        Queue<Construction> served = servedConstructions.get(powerPlant);

        if (candidates == null || served == null) {
            return;
        }

        int availablePower = powerPlant.getPowerCapacity() - calculateUsedPower(powerPlant);

        while (!candidates.isEmpty()) {
            Construction candidate = candidates.peek();

            if (!isStillNearby(powerPlant, candidate) || candidate.isPowerPlantConnected()) {
                candidates.remove();
            }

            else if (candidate.getPowerConsumption() <= availablePower) {
                candidates.remove();
                candidate.connectToPowerPlant(powerPlant);
                served.add(candidate);
                availablePower = availablePower - candidate.getPowerConsumption();
            }

            else {
                return;
            }
        }
    }

    // Controlla che una costruzione candidata al riaggancio sia ancora presente nell'area della stessa centrale.
    private boolean isStillNearby(PowerPlant powerPlant, Construction construction) {
        Cell[] cellsInRange = nearbyCells.get(powerPlant);

        if (cellsInRange == null) {
            return false;
        }

        for (int i = 0; i < cellsInRange.length; i++) {
            Cell cell = cellsInRange[i];

            if (cell != null && !cell.isEmpty() && cell.getConstruction() == construction) {
                return true;
            }
        }

        return false;
    }

    // Somma il consumo delle costruzioni attualmente collegate alla centrale indicata.
    private int calculateUsedPower(PowerPlant powerPlant) {
        Queue<Construction> served = servedConstructions.get(powerPlant);

        if (served == null) {
            return 0;
        }

        int usedPower = 0;

        for (Construction construction : served) {
            usedPower = usedPower + construction.getPowerConsumption();
        }

        return usedPower;
    }

    // Restituisce quanta energia sta realmente usando una centrale attiva.
    public int getUsedPower(PowerPlant powerPlant) {
        if (powerPlant == null || !powerPlant.isActive()) {
            return 0;
        }

        return calculateUsedPower(powerPlant);
    }

    // Elimina una costruzione dalle code energetiche e la scollega dalla centrale a cui apparteneva.
    public void removeConstruction(Construction construction) {
        if (construction == null) {
            return;
        }

        if (construction instanceof PowerPlant) {

            PowerPlant powerPlant = (PowerPlant) construction;
            disconnectAll(powerPlant);
            nearbyCells.remove(powerPlant);
            servedConstructions.remove(powerPlant);
            candidatesForReconnection.remove(powerPlant);
            return;

        }

        for (Queue<Construction> served : servedConstructions.values()) {
            served.remove(construction);
        }

        for (PriorityQueue<Construction> candidates : candidatesForReconnection.values()) {
            candidates.remove(construction);
        }

        if (construction.isPowerPlantConnected()) {
            construction.disconnectFromPowerPlant();
        }
    }

    // Scollega tutte le costruzioni servite dalla centrale e svuota le sue code.
    public void disconnectAll(PowerPlant powerPlant) {
        Queue<Construction> served = servedConstructions.get(powerPlant);

        if (served != null) {
            for (Construction construction : served) {
                if (construction.getConnectedPowerPlant() == powerPlant) {
                    construction.disconnectFromPowerPlant();
                }
            }

            served.clear();
        }

        PriorityQueue<Construction> candidates = candidatesForReconnection.get(powerPlant);

        if (candidates != null) {
            candidates.clear();
        }
    }

    // Dopo un caricamento ricrea le aree delle centrali e ricostruisce tutti i collegamenti energetici.
    public void rebuildConnections() {
        for (Construction construction : grid.getConstructions()) {
            if (construction.isPowerPlantConnected()) {
                construction.disconnectFromPowerPlant();
            }
        }

        nearbyCells.clear();
        servedConstructions.clear();
        candidatesForReconnection.clear();

        for (int row = 0; row < grid.getNumberOfRows(); row++) {
            for (int column = 0; column < grid.getNumberOfColumns(); column++) {
                Cell cell = grid.getCell(row, column);

                if (!cell.isEmpty() && cell.getConstruction() instanceof PowerPlant) {
                    PowerPlant powerPlant = (PowerPlant) cell.getConstruction();
                    registerPowerPlant(powerPlant, row, column);
                }
            }
        }

        for (PowerPlant powerPlant : grid.getAllPowerPlants()) {
            if (powerPlant.isActive()) {
                serveConstruction(powerPlant);
            }
        }
    }

    // Restituisce il consumo delle sole costruzioni che in questo momento stanno ricevendo energia.
    public int getEnergyConsumed() {
        int energyConsumed = 0;

        for (Construction construction : grid.getConstructions()) {
            if (construction.requiresPower() && construction.isPowered()) {
                energyConsumed = energyConsumed + construction.getPowerConsumption();
            }
        }

        return energyConsumed;
    }

    // Restituisce il consumo richiesto da tutte le costruzioni, comprese quelle attualmente senza energia.
    public int getTotalEnergyDemand() {
        int totalEnergyDemand = 0;

        for (Construction construction : grid.getConstructions()) {
            if (construction.requiresPower()) {
                totalEnergyDemand = totalEnergyDemand + construction.getPowerConsumption();
            }
        }

        return totalEnergyDemand;
    }

    // Restituisce la somma dell'energia prodotta in questo momento da tutte le centrali attive.
    public int getEnergyAvailable() {
        int energyAvailable = 0;

        for (PowerPlant powerPlant : grid.getAllPowerPlants()) {
            energyAvailable = energyAvailable + powerPlant.getPowerGenerated();
        }

        return energyAvailable;
    }

    // Ricalcola la capacità massima della rete: 10000 di base più 10000 per ogni centrale nucleare presente.
    public void setMaxEnergyServed() {
        int numOfNuclearPlants = grid.getNumOfNuclearPlants();
        maxEnergyServed = BASE_MAX_ENERGY_SERVED + numOfNuclearPlants * NuclearPlant.getNetworkCapacityIncrease();
    }

    // Controlla se la rete può sostenere anche il consumo della nuova costruzione.
    // Una centrale nucleare è ammessa solo quando serve davvero ad ampliare la rete.
    public boolean canSupportConstruction(Construction construction) {
        if (construction == null) {
            return false;
        }

        if (construction instanceof NuclearPlant) {
            return shouldShowNuclearPlant();
        }
        if (!construction.requiresPower()) {
            return true;
        }

        int futureEnergyDemand = getTotalEnergyDemand() + construction.getPowerConsumption();
        return futureEnergyDemand <= getMaxEnergyServed();
    }

    // Registra la domanda aggiuntiva solo dopo un tentativo di costruzione bloccato.
    public void requestExpansionFor(Construction construction) {
        if (construction instanceof NuclearPlant || !construction.requiresPower()) return;

        int demand = getTotalEnergyDemand();
        int capacity = getMaxEnergyServed();
        // Se la rete è già in deficit, prima si ripristina la capacità necessaria agli edifici esistenti.
        if (demand > capacity) return;
        long futureDemand = (long) demand + construction.getPowerConsumption();
        if (futureDemand > capacity) {
            expansionRequest = new ExpansionRequest(demand, futureDemand);
        }
    }

    // Mostra e autorizza la centrale soltanto finché manca capacità per la domanda effettiva o richiesta.
    public boolean shouldShowNuclearPlant() {
        int demand = getTotalEnergyDemand();
        int capacity = getMaxEnergyServed();
        return pendingExpansion(demand, capacity) != null || demand > capacity;
    }

    // Una richiesta scade se cambia la domanda o se la rete è già sufficiente.
    private ExpansionRequest pendingExpansion(int demand, int capacity) {
        if (expansionRequest != null && (expansionRequest.demand() != demand
                || expansionRequest.futureDemand() <= capacity)) {
            expansionRequest = null;
        }
        return expansionRequest;
    }

    ExpansionRequest saveExpansionRequest() {
        if (expansionRequest == null) return null;
        return pendingExpansion(getTotalEnergyDemand(), getMaxEnergyServed());
    }

    void restoreExpansionRequest(ExpansionRequest request) {
        expansionRequest = request;
        if (request != null) pendingExpansion(getTotalEnergyDemand(), getMaxEnergyServed());
    }

    // Restituisce il limite massimo attuale della rete, aggiornandolo in base alle centrali nucleari presenti.
    public int getMaxEnergyServed() {
        setMaxEnergyServed();
        return maxEnergyServed;
    }


}
