package controller;

// import Events.EnemyInvasion;
import Events.EventType;
import Events.Fire;
import Events.MissileAttack;
import model.*;
import policies.Policy;
import policies.PolicyFactory;
import policies.PolicyType;
import policies.StandardPolicy;
import progress.Progress;

import java.util.Objects;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;


/* Collega la GUI al modello e coordina città, griglia e simulazione.
   Notifica inoltre gli osservatori quando lo stato del gioco cambia. */
public final class Controller
{
    private final Grid grid;
    private final City city;
    private final Simulation simulation;
    private final MatchCalendar calendar = new MatchCalendar();

    private final AchievementManager achievementManager;
    private final AchievementChecker achievementChecker;
    private final CopyOnWriteArrayList<GameObserver> observers = new CopyOnWriteArrayList<>();

    /*
     * Informazioni sufficienti alla GUI per disegnare una cella,
     * senza permetterle di modificare direttamente model.Cell o model.Grid.
     */
    private static final CellState EMPTY_CELL_STATE = new CellState(true, null, false, false, false, null, null);

    public record CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                            boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium,
                            Road.Kind roadKind, int traffic, Road.Section roadSection, int strikeTicks,
                            int workers, int jobs, int residents, RoadQueues queues, TrafficLights lights)
    {
        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium,
                         Road.Kind roadKind, int traffic, Road.Section roadSection, int strikeTicks, int workers, int jobs, int residents)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, stadium, roadKind, traffic,
                    roadSection, strikeTicks, workers, jobs, residents, RoadQueues.NONE, TrafficLights.NONE);
        }

        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium,
                         Road.Kind roadKind, int traffic, Road.Section roadSection, int strikeTicks, int workers, int jobs,
                         int residents, RoadQueues queues)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, stadium, roadKind, traffic,
                    roadSection, strikeTicks, workers, jobs, residents, queues, TrafficLights.NONE);
        }

        public int trafficToward(int dr, int dc)
        {
            return Math.max(traffic, queues.toward(dr, dc, roadSection));
        }

        public int peakTraffic() { return Math.max(traffic, queues.peak()); }

        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium,
                         Road.Kind roadKind, int traffic, Road.Section roadSection, int strikeTicks, int workers, int jobs)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, stadium, roadKind, traffic,
                    roadSection, strikeTicks, workers, jobs, type == ConstructionType.RESIDENTIAL ? model.Residential.MAX_POPULATION : 0);
        }

        public double activity()
        {
            if (!powered || onFire || strikeTicks != 0) return 0;
            if (type == ConstructionType.RESIDENTIAL) return (double) residents / model.Residential.MAX_POPULATION;
            return jobs == 0 ? 1 : (double) workers / jobs;
        }

        public boolean unstaffed() { return jobs > 0 && workers == 0; }

        public int staffingPercent()
        {
            return jobs == 0 ? 0 : Math.round(100f * workers / jobs);
        }

        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium,
                         Road.Kind roadKind, int traffic)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, stadium, roadKind, traffic, null, 0, 0, 0);
        }

        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product, Stadium.Section stadium)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, stadium, null, 0);
        }

        public CellState(boolean empty, ConstructionType type, boolean onFire, boolean powered,
                         boolean boosted, ConstructionType displayType, Product product)
        {
            this(empty, type, onFire, powered, boosted, displayType, product, null);
        }
    }

    // Crea un controller con una nuova griglia e la policy standard.
    public Controller()
    {
        this(new Grid(), new StandardPolicy());
    }

    /*
     * Questo costruttore è utile anche nei test:
     * puoi passare una griglia o una policy differente.
     */
    public Controller(Grid grid, Policy initialPolicy)
    {
        this(grid, initialPolicy, new AchievementManager());
    }

    // Crea un controller ripristinando i dati di una partita salvata.
    public Controller(Grid grid, Policy initialPolicy, int budget, int currentTick, int lastPolicyChangeTick)
    {
        this(grid, initialPolicy, budget, currentTick, lastPolicyChangeTick, false);
    }

    // Crea il controller di una partita salvata includendo lo stato dell'assicurazione.
    public Controller(Grid grid, Policy initialPolicy, int budget,
            int currentTick, int lastPolicyChangeTick, boolean tsunamiInsuranceActive)
    {
        this(grid, initialPolicy, budget, currentTick, lastPolicyChangeTick,
                tsunamiInsuranceActive, new AchievementManager());
    }

    // Inizializza una nuova partita con griglia, politica e gestore degli obiettivi indicati.
    public Controller(Grid grid, Policy initialPolicy, AchievementManager achievementManager)
    {
        this.grid = Objects.requireNonNull(grid, "model.Grid cannot be null");

        Objects.requireNonNull(initialPolicy, "Initial policy cannot be null");

        this.achievementManager = Objects.requireNonNull(achievementManager, "Achievement manager cannot be null");
        this.achievementChecker = new AchievementChecker(this.achievementManager);

        this.city = new City(grid, initialPolicy);
        this.simulation = new Simulation(city, grid);
    }

    // L'avviso precede lo sblocco dei missili, indipendentemente dal primo lancio casuale.
    private void deliverMissileWarning()
    {
        simulation.getMailbox().addMessage(new MailMessage(
                "missile_tensions_warning",
                "Ministry of Foreign Affairs",
                "Rising tensions",
                "Dear Mayor,\n\nTensions are rising with neighboring states. "
                        + "We recommend reviewing the city's emergency plans and missile defenses.",
                simulation.getCurrentTick()
        ));
    }

    /** Avvisa il sindaco massone due tick prima del passaggio dell'UFO. */
    private void deliverLodgeWarning()
    {
        simulation.getMailbox().addMessage(new MailMessage(
                "lodge_ufo_warning",
                "The Lodge",
                "A precaution for the next three nights",
                "Dear Mayor, tonight and for the next two nights, "
                        + "keep all electrical appliances unplugged. "
                        + "We will be in touch.",
                508
        ));
    }

    // Ricostruisce il controller da una partita salvata e dal gestore degli obiettivi.
    public Controller(Grid grid, Policy initialPolicy, int budget, int currentTick,
            int lastPolicyChangeTick, boolean tsunamiInsuranceActive, AchievementManager achievementManager)
    {
        this.grid = Objects.requireNonNull(grid, "model.Grid cannot be null");

        Objects.requireNonNull(initialPolicy, "Initial policy cannot be null");

        this.achievementManager = Objects.requireNonNull(achievementManager, "Achievement manager cannot be null");
        this.achievementChecker = new AchievementChecker(this.achievementManager);

        this.city = new City(grid, initialPolicy, budget);

        this.simulation = new Simulation(city, grid, currentTick, lastPolicyChangeTick, tsunamiInsuranceActive);
    }

    // Crea una nuova partita con il gestore degli obiettivi esistente.
    public Controller(AchievementManager achievementManager)
    {
        this(new Grid(), new StandardPolicy(), achievementManager);
    }

    // Registra un osservatore che verrà aggiornato quando cambia il gioco.
    public void addObserver(GameObserver observer)
    {
        if (observer == null)
        {
            throw new NullPointerException("Game observer cannot be null");
        }

        observers.addIfAbsent(observer);
    }

    // Rimuove un osservatore dall'elenco degli osservatori registrati.
    public void removeObserver(GameObserver gameObserver) {
        observers.remove(gameObserver);
    }

    // Richiede a tutti gli osservatori di aggiornare la schermata di gioco.
    private void notifyObservers() {
        for (GameObserver gameObserver : observers) {
            gameObserver.refreshGameView();
        }
    }

    /*
     * Unico metodo che la GUI deve usare per costruire.
     * La GUI non deve più chiamare model.Cell.placeConstruction().
     */
    public CellState placeConstruction(ConstructionType type, int row, int column)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Construction type cannot be null");
        }

        if (type == ConstructionType.MASONIC_LODGE)
        {
            throw new IllegalStateException("The Masonic Lodge appears automatically");
        }

        return place(ConstructionFactory.create(type), row, column);
    }

    public Traffic.Impact trafficImpact(int row, int column)
    {
        return grid.trafficImpact(grid.getCell(row, column).getConstruction());
    }

    public Traffic.Level routeTraffic(List<EnergyManager.Position> route)
    {
        return grid.routeTraffic(route);
    }

    // Sincronizza solo l'inizio e la fine della partita, mai il bilancio a ogni fotogramma.
    public void syncMatchTraffic()
    {
        if (grid.setMatchTraffic(calendar.matchTime() >= 0 && hasOpenStadium()))
        {
            city.refreshStatistics();
            notifyObservers();
        }
    }

    public boolean trafficEnabled() { return grid.trafficEnabled(); }

    // Chiamato dal menu prima di aprire la vista della partita.
    public void setTrafficEnabled(boolean enabled)
    {
        if (!grid.setTrafficEnabled(enabled)) return;
        grid.setMatchTraffic(calendar.matchTime() >= 0 && hasOpenStadium());
        city.refreshStatistics();
        notifyObservers();
    }

    public record RoadPlacement(int row, int column, Road.Axis axis) { }

    // Un clic davanti alla testata prolunga la carreggiata da qualunque corsia.
    // Il trascinamento esplicito mantiene la direzione indicata dal giocatore.
    public RoadPlacement roadPlacement(Road.Kind kind, int row, int column)
    {
        var fallback = new RoadPlacement(row, column, Road.Axis.HORIZONTAL);
        if (kind.width() == 1 || !grid.isInside(row, column) || !grid.getCell(row, column).isEmpty()) return fallback;
        for (Road.Axis axis : Road.Axis.values())
        {
            boolean horizontal = axis == Road.Axis.HORIZONTAL;
            for (int step : new int[]{-1, 1})
            {
                int r = row + (horizontal ? 0 : step);
                int c = column + (horizontal ? step : 0);
                if (!grid.isInside(r, c) || !(grid.getCell(r, c).getConstruction() instanceof Road road)
                        || road.axis() != axis || Math.abs(road.kind().ordinal() - kind.ordinal()) > 1) continue;
                Road.Section section = road.section(r, c);
                if (section.bend() != null || section.index() >= kind.width()) continue;
                var placement = new RoadPlacement(horizontal ? section.row() : row,
                        horizontal ? column : section.column(), axis);
                if (kind == road.kind()) return placement;
                fallback = placement;
            }
        }
        return fallback;
    }

    public CellState placeRoad(Road.Kind kind, int row, int column)
    {
        var placement = roadPlacement(kind, row, column);
        return placeRoad(kind, placement.row(), placement.column(), placement.axis());
    }

    public CellState placeRoad(Road.Kind kind, int row, int column, Road.Axis axis)
    {
        return place(new Road(kind, axis), row, column);
    }

    private CellState place(Construction construction, int row, int column)
    {
        ConstructionType type = construction.getType();
        if (simulation.getCurrentTick() < construction.getUnlockTick())
        {
            throw new IllegalStateException("This construction is available from tick " + construction.getUnlockTick());
        }

        int lastRow = grid.getNumberOfRows() - 1;
        int lastColumn = grid.getNumberOfColumns() - 1;
        if (type == ConstructionType.STADIUM) resetLostStadium();
        boolean upgrade = construction instanceof Road && grid.isInside(row, column)
                && grid.getCell(row, column).getConstruction() instanceof Road;
        try
        {
            city.placeConstruction(construction, row, column);
        }
        catch (IllegalStateException exception)
        {
            // Una richiesta di espansione può rendere disponibile la centrale anche dopo un acquisto fallito.
            notifyObservers();
            throw exception;
        }
        if (upgrade)
        {
            notifyObservers();
            return getCellState(row, column);
        }

        simulation.tryToPlaceMasonicLodge();
        achievementChecker.onConstructionPlaced(type);
        achievementChecker.checkMetropolis(grid);
        notifyObservers();

        // Se è proprio il porto a far scattare la crescita, restituisci il molo spostato.
        if (type == ConstructionType.PORT)
        {
            if (row == lastRow) row = grid.getNumberOfRows() - 1;
            if (column == lastColumn) column = grid.getNumberOfColumns() - 1;
        }
        return getCellState(row, column);
    }

    /*
     * Unico metodo che la GUI e gli eventi devono usare
     * per rimuovere una costruzione.
     */
    public void removeConstruction(int row, int column)
    {
        grid.removeConstruction(row, column);
        simulation.onConstructionRemoved(row, column);
        city.refreshStatistics();
        simulation.tryToPlaceMasonicLodge();
        notifyObservers();
    }

    // Comando di sviluppo. Non usa le demolizioni delle imprese né modifica il budget.
    public boolean destroyRoad(int row, int column)
    {
        if (!grid.destroyRoad(row, column)) return false;
        city.refreshStatistics();
        notifyObservers();
        return true;
    }

    // Verifica e registra una demolizione del giocatore, aggiornando statistiche e osservatori.
    public void removeConstructionByPlayer(int row, int column)
    {
        requireValidPosition(row, column);
        CellState state = getCellState(row, column);

        if (state.empty())
        {
            throw new IllegalStateException("There is no construction to remove");
        }

        if (!simulation.canRemoveConstruction())
        {
            throw new IllegalStateException("No demolitions available");
        }

        grid.removeConstruction(row, column);
        simulation.onConstructionRemoved(row, column);

        achievementChecker.onConstructionRemovedByPlayer(state.type());

        simulation.registerRemoval();

        city.refreshStatistics();
        simulation.tryToPlaceMasonicLodge();
        notifyObservers();
    }

    // Ripristina lo storico delle demolizioni salvato.
    public void restoreRemovalState(List<Integer> demolitionTicks)
    {
        simulation.restoreRemovalState(demolitionTicks);
    }

    // Avanza di un tick e indica se la GUI deve segnalare una nuova attività criminale.
    public boolean updateOfOneTick()
    {
        // Prima di un'eventuale ricostruzione assicurativa chiude la stagione del vecchio stadio.
        resetLostStadium();
        grid.setMatchTraffic(calendar.matchTime() >= 0 && hasOpenStadium());
        boolean showCrimeWarning = simulation.updateOfOneTick();

        if (simulation.getCurrentTick() == MissileAttack.UNLOCK_TICK - 20)
        {
            deliverMissileWarning();
        }

        if (simulation.getCurrentTick() == 508 && isUfoScheduled())
        {
            deliverLodgeWarning();
        }

        achievementChecker.checkState(city, grid, simulation);

        notifyObservers();

        return showCrimeWarning;
    }

    public boolean isUfoScheduled() { return simulation.isUfoScheduled(); }

    // Indica se il giocatore deve ancora rispondere all'invito alla loggia.
    public boolean isFreemasonryInvitationPending()
    {
        return simulation.isFreemasonryInvitationPending();
    }

    // Restituisce la scelta del giocatore relativa alla loggia.
    public FreemasonryChoice getFreemasonryChoice()
    {
        return simulation.getFreemasonryChoice();
    }

    // Registra la scelta relativa alla loggia e aggiorna obiettivi e osservatori.
    public boolean chooseFreemasonry(FreemasonryChoice choice)
    {
        boolean chosen = simulation.chooseFreemasonry(choice);

        if (chosen)
        {
            achievementChecker.onFreemasonryChoice(choice);
            notifyObservers();
        }

        return chosen;
    }

    // Ripristina la scelta relativa alla loggia da un salvataggio.
    public void restoreFreemasonryChoice(FreemasonryChoice choice)
    {
        simulation.restoreFreemasonryChoice(choice);
    }

    // Ripristina il tick dell'ultima rimozione della loggia.
    public void restoreMasonicLodgeRemovedTick(int removedTick)
    {
        simulation.restoreMasonicLodgeRemovedTick(removedTick);
    }

    // Verifica se è possibile cambiare la policy attiva.
    public boolean canChangePolicy()
    {
        return simulation.canChangePolicy();
    }

    // Crea la policy richiesta e prova ad applicarla alla simulazione.
    public boolean changePolicy(PolicyType policyType)
    {
        Policy newPolicy = PolicyFactory.create(policyType);

        return changePolicy(newPolicy);
    }

    // Applica la nuova policy e aggiorna gli osservatori se il cambio riesce.
    private boolean changePolicy(Policy newPolicy)
    {
        boolean changed = simulation.changePolicy(newPolicy);
        if (changed) {
            notifyObservers();
        }
        return changed;
    }

    // Restituisce quanti tick mancano prima di poter cambiare la policy.
    public int getTicksToPolicyChange(){
        return simulation.getTicksToPolicyChange();
    }

    /*
     * Restituisce una fotografia della cella.
     * Non restituisce direttamente model.Cell, impedendo alla GUI
     * di bypassare le regole del dominio.
     */
    public CellState getCellState(int row, int column)
    {
        requireValidPosition(row, column);

        boolean onFire = simulation.isCellOnFire(row, column);

        Construction construction = grid.getCell(row, column).getConstruction();

        if (construction == null)
        {
            return EMPTY_CELL_STATE;
        }

        boolean powered = construction.isPowered();
        boolean boosted = simulation.isConstructionBoosted(construction);
        ConstructionType displayType = construction.getType();

        if (construction instanceof CriminalActivity activity && activity.isDisguised())
        {
            displayType = activity.getDisguise();
            // Imita anche la freccia del boom, senza applicare alcun bonus alla produzione.
            boosted = simulation.getActiveEventType() == EventType.ECONOMIC_BOOM;
        }

        Product product = construction instanceof Commercial shop ? shop.getProduct() : null;
        Stadium.Section section = construction instanceof Stadium stadium ? stadium.section(row, column) : null;
        Road.Kind roadKind = construction instanceof Road road ? road.kind() : null;
        int traffic = roadKind == null ? 0 : grid.trafficAt(row, column);
        return new CellState(false, construction.getType(), onFire, powered, boosted, displayType, product, section,
                roadKind, traffic, construction instanceof Road road ? road.section(row, column) : null,
                construction instanceof Commercial shop && shop.isOnStrike() ? simulation.strikeTicksRemaining() : 0,
                construction instanceof EconomicBuilding business ? business.getWorkers() : 0,
                construction.getNumberOfEmployee(), construction.getPopulation(),
                roadKind == null ? RoadQueues.NONE : grid.queuesAt(row, column),
                roadKind == null ? TrafficLights.NONE : grid.lightsAt(row, column));
    }

    public List<TrafficLights.Side> junctionSides(int row, int column)
    {
        return grid.junctionSides(row, column);
    }

    public TrafficLights toggleLight(int row, int column, TrafficLights.Side side)
    {
        TrafficLights lights = grid.toggleLight(row, column, side);
        notifyObservers();
        return lights;
    }

    public boolean hasStadiumSite() { return grid.stadiumCenter() != null || grid.isStadiumReservedForReconstruction(); }

    public boolean canPlaceStadium(int row, int column)
    {
        return !hasStadiumSite() && Stadium.free(grid, row, column) && Stadium.hasRoad(grid, row, column);
    }

    // Verifica se la costruzione presente nella cella richiede energia.
    public boolean cellConsumesPower(int row, int column)
    {
        requireValidPosition(row, column);
        Construction construction = grid.getCell(row, column).getConstruction();
        return construction != null && construction.getPowerConsumption() > 0;
    }

    // Verifica se è consentito piazzare un'impresa di costruzione.
    public boolean canPlaceConstructionCompany()
    {
        return simulation.canPlaceConstructionCompany();
    }

    // Verifica se è consentito piazzare una banca.
    public boolean canPlaceBank()
    {
        return simulation.canPlaceBank();
    }

    // Verifica se il giocatore può richiedere un prestito.
    public boolean canRequestLoan()
    {
        return simulation.canRequestLoan();
    }

    // Richiede il prestito e notifica gli osservatori se viene concesso.
    public boolean requestLoan(int amount)
    {
        boolean requested = simulation.requestLoan(amount);

        if (requested)
        {
            notifyObservers();
        }

        return requested;
    }

    // Restituisce l'importo massimo del prestito disponibile.
    public int getMaxLoanAmount()
    {
        return simulation.getMaxLoanAmount();
    }

    // Ripristina lo stato del prestito da una partita salvata.
    public void restoreBankState(int lastLoanTick, boolean loanActive,
            int loanAmount, int loanStartTick, int remainingDebt)
    {
        simulation.restoreBankState(lastLoanTick, loanActive, loanAmount, loanStartTick, remainingDebt);
    }

    // Indica se sono presenti banche alimentate nella città.
    public boolean hasBanks()
    {
        return simulation.hasBanks();
    }

    // Verifica se è possibile acquistare o estendere l'assicurazione contro lo tsunami.
    public boolean canBuyTsunamiInsurance()
    {
        return simulation.canBuyTsunamiInsurance();
    }

    // Acquista o estende l'assicurazione e notifica gli osservatori in caso di successo.
    public boolean buyTsunamiInsurance()
    {
        boolean bought = simulation.buyTsunamiInsurance();

        if (bought)
        {
            notifyObservers();
        }

        return bought;
    }

    // Restituisce il costo attuale dell'assicurazione contro lo tsunami.
    public int getTsunamiInsuranceCost()
    {
        return simulation.getTsunamiInsuranceCost();
    }

    // Restituisce il numero di edifici ancora da assicurare contro lo tsunami.
    public int getTsunamiInsuranceBuildingCount()
    {
        return simulation.getTsunamiInsuranceBuildingCount();
    }

    // Restituisce la percentuale di sconto sull'assicurazione contro lo tsunami.
    public int getTsunamiInsuranceDiscountPercentage()
    {
        return simulation.getTsunamiInsuranceDiscountPercentage();
    }

    // Indica se l'assicurazione contro lo tsunami è stata attivata.
    public boolean isTsunamiInsuranceActive()
    {
        return simulation.isTsunamiInsuranceActive();
    }

    // Verifica se è possibile acquistare la protezione antincendio nucleare.
    public boolean canBuyNuclearFireProtection()
    {
        return simulation.canBuyNuclearFireProtection();
    }

    // Restituisce il costo attuale della protezione antincendio nucleare.
    public int getNuclearFireProtectionCost()
    {
        return simulation.getNuclearFireProtectionCost();
    }

    // Restituisce il numero di centrali nucleari ancora prive di protezione.
    public int getNuclearPlantsNeedingFireProtectionCount()
    {
        return simulation.getNuclearPlantsNeedingFireProtectionCount();
    }

    // Restituisce la percentuale di sconto sulla protezione antincendio nucleare.
    public int getNuclearFireProtectionDiscountPercentage()
    {
        return simulation.getNuclearFireProtectionDiscountPercentage();
    }

    // Acquista la protezione nucleare e notifica gli osservatori in caso di successo.
    public boolean buyNuclearFireProtection()
    {
        boolean bought = simulation.buyNuclearFireProtection();

        if (bought)
        {
            notifyObservers();
        }

        return bought;
    }

    // Avvia la ricostruzione degli edifici assicurati contro lo tsunami.
    public void startTsunamiReconstruction()
    {
        simulation.startTsunamiReconstruction();
    }

    // La vista conosce solo le coordinate dei lotti, nello stesso ordine della coda assicurativa.
    public List<EnergyManager.Position> reconstructionLots()
    {
        return simulation.getPendingTsunamiReconstructions().stream()
                .map(entry -> new EnergyManager.Position(entry.row(), entry.column())).toList();
    }

    public boolean isReconstructionArea(int row, int column)
    {
        return grid.isCellReservedForReconstruction(row, column);
    }

    // Indica se un edificio assicurato è stato ricostruito durante il tick.
    public boolean wasTsunamiReconstructionRestoredThisTick()
    {
        return simulation.wasTsunamiReconstructionRestoredThisTick();
    }

    // Indica se la ricostruzione assicurativa è terminata durante il tick.
    public boolean wasTsunamiReconstructionCompletedThisTick()
    {
        return simulation.wasTsunamiReconstructionCompletedThisTick();
    }

    public boolean seaMonsterThisTick() { return simulation.seaMonsterThisTick(); }

    public void registerSeaMonsterEncounter() { simulation.registerSeaMonsterEncounter(); }

    public void restoreLastSeaMonsterTick(Integer tick) { simulation.restoreLastSeaMonsterTick(tick); }

    public boolean isSeaMonsterDisabled() { return simulation.isSeaMonsterDisabled(); }

    public void setSeaMonsterDisabled(boolean disabled)
    {
        simulation.setSeaMonsterDisabled(disabled);
    }

    // Indica se si è verificato un nuovo blackout durante il tick.
    public boolean didBlackoutOccurThisTick()
    {
        return simulation.didBlackoutOccurThisTick();
    }

    public void restoreEventState(Events.EventState state)
    {
        simulation.restoreEventState(state);
    }

    public void restoreHappinessAndTerrorState(City.HappinessState happiness, TerrorManager.State terror)
    {
        city.restoreHappinessState(happiness);
        simulation.restoreTerrorState(terror);
    }

    public boolean hasPendingExplosions()
    {
        return !grid.getExplosions().isEmpty();
    }

    // Ripristina gli edifici in attesa di ricostruzione e la direzione dello tsunami.
    public void restoreTsunamiReconstruction(List<ReconstructionEntry> entries, String direction)
    {
        simulation.restoreTsunamiReconstruction(entries, direction);
    }

    // Restituisce alla GUI le esplosioni non ancora mostrate e le rimuove dalla coda della griglia.
    public List<ExplosionInfo> consumeExplosions()
    {
        return grid.consumeExplosions();
    }

    // Preleva il prossimo obiettivo appena sbloccato da mostrare al giocatore.
    public Achievement consumeNewlyUnlockedAchievement()
    {
        return achievementManager.consumeNewlyUnlockedAchievement();
    }

    // Restituisce il numero di righe della griglia.
    public int getNumberOfRows()
    {
        return grid.getNumberOfRows();
    }

    // Restituisce il numero di colonne della griglia.
    public int getNumberOfColumns()
    {
        return grid.getNumberOfColumns();
    }

    // Restituisce il budget disponibile.
    public int getBudget()
    {
        return city.getBudget();
    }

    // Restituisce la popolazione totale della città.
    public int getPopulation()
    {
        return city.getGlobalPopulation();
    }

    // Restituisce l'inquinamento totale della città.
    public int getPollution()
    {
        return city.getGlobalPollution();
    }

    // Restituisce l'economia totale della città.
    public int getEconomy()
    {
        return city.getGlobalEconomy();
    }

    public int getAdministrativeCost() { return city.getAdministrativeCost(); }
    public int getMaintenance() { return city.getMaintenance(); }

    // Stima il saldo ordinario dopo l'aggiunta di un impianto di smaltimento.
    public long getProjectedWasteTreatmentBalance()
    {
        return (long) getEconomy() - getMaintenance() - new WasteTreatmentPlant().getMaintenanceCost();
    }

    // Conta i negozi attualmente chiusi per sciopero.
    public int getStrikingShopCount()
    {
        int count = 0;
        for (Construction building : grid.getConstructions())
            if (building instanceof Commercial shop && shop.isOnStrike()) count++;
        return count;
    }

    // Restituisce la felicità totale della città.
    public int getHappiness()
    {
        return city.getGlobalHappiness();
    }

    // Comando di sviluppo: applica il normale malus temporaneo, senza avanzare il turno.
    public void decreaseHappinessForTesting()
    {
        city.decreaseGlobalHappiness(10000);
        notifyObservers();
    }

    // Comando di sviluppo: accredita il budget senza avanzare il turno.
    public int increaseBudgetForTesting()
    {
        int amount = (int) Math.min(10000L, Integer.MAX_VALUE - (long) city.getBudget());
        city.updateBudget(amount);
        notifyObservers();
        return amount;
    }

    // Restituisce il numero di cittadini disoccupati.
    public int getUnemployed(){return city.getGlobalUnemployed(); }

    public int getVacantJobs() { return city.getGlobalVacantJobs(); }

    // Restituisce l'energia elettrica realmente consumata dalla città.
    public int getEnergyConsumed()
    {
        return city.getEnergyConsumed();
    }

    // Restituisce la potenza totale disponibile dalle centrali attive.
    public int getEnergyAvailable()
    {
        return city.getEnergyAvailable();
    }

    // Restituisce il consumo energetico totale richiesto da tutte le costruzioni.
    public int getTotalEnergyDemand()
    {
        return city.getTotalEnergyDemand();
    }

    // Restituisce il limite massimo di energia servibile dalla simulazione.
    public int getMaxEnergyServed()
    {
        return simulation.getMaxEnergyServed();
    }

    // Indica alla GUI quando deve comparire il pulsante della centrale nucleare.
    public boolean shouldShowNuclearPlant()
    {
        return grid.shouldShowNuclearPlant();
    }

    // Restituisce l'energia utilizzata dalla centrale presente nella cella indicata.
    public int getPowerPlantEnergyConsumed(int row, int column)
    {
        requireValidPosition(row, column);

        Construction construction = grid.getCell(row, column).getConstruction();

        if (construction instanceof PowerPlant powerPlant)
        {
            return grid.getPowerPlantUsedPower(powerPlant);
        }

        return 0;
    }

    // Restituisce la capacità massima della centrale presente nella cella indicata.
    public int getPowerPlantEnergyCapacity(int row, int column)
    {
        requireValidPosition(row, column);

        Construction construction = grid.getCell(row, column).getConstruction();

        if (construction instanceof PowerPlant powerPlant)
        {
            return powerPlant.getPowerCapacity();
        }

        return 0;
    }

    // Restituisce il nome della policy attualmente attiva.
    public String getCurrentPolicyName()
    {
        return city.getCurrentPolicy().getName();
    }

    public boolean isLightningTarget(int row, int column)
    {
        if (!grid.isInside(row, column)) return false;
        var cell = grid.getCell(row, column);
        if (!Fire.isLightningTarget(cell)) return false;
        // I simboli delle minacce non sono edifici selezionabili dalla scorciatoia.
        return switch (cell.getConstruction().getType())
        {
            case CRIMINAL_ACTIVITY, TERRORISTIC_GROUP -> false;
            default -> true;
        };
    }

    public long stockOf(Product product) { return simulation.stockOf(product); }

    public PortTrade.Order approachPort(int row, int column)
    {
        return simulation.approachPort(row, column);
    }

    public java.util.Set<Product> freightProducts(int row, int column)
    {
        return simulation.freightProducts(row, column);
    }

    public void startCargoTrip(int row, int column, PortTrade.Order order)
    {
        simulation.startCargoTrip(row, column, order);
    }

    public boolean deliverCargo(int row, int column, PortTrade.Order order)
    {
        if (!simulation.deliverCargo(row, column, order)) return false;
        notifyObservers();
        return true;
    }

    public Port.Cargo cargoAt(int row, int column) { return simulation.cargoAt(row, column); }

    public boolean cancelCargo(int row, int column, PortTrade.Order order)
    {
        return simulation.cancelCargo(row, column, order);
    }

    public void leavePort(int row, int column, PortTrade.Order order)
    {
        simulation.leavePort(row, column, order);
    }

    public void restoreTrade(PortTrade.State state) { simulation.restoreTrade(state); }

    public void setRaining(boolean raining)
    {
        simulation.setRaining(raining);
    }

    public boolean hasOpenStadium() { return grid.hasStadium(simulation::isCellOnFire); }

    // Per vedere la scena anche fra due giornate di campionato, usa un'amichevole.
    public boolean triggerStadiumMissile()
    {
        if (!simulation.triggerStadiumMissile()) return false;
        if (calendar.matchTime() < 0) calendar.startFriendly(true);
        notifyObservers();
        return true;
    }

    public boolean triggerPortTsunami(int row, int column)
    {
        if (!simulation.triggerPortTsunami(row, column)) return false;
        notifyObservers();
        return true;
    }

    public boolean igniteFromLightning(int row, int column)
    {
        if (!simulation.igniteFromLightning(row, column)) return false;
        notifyObservers();
        return true;
    }

    public List<EnergyManager.Position> fireEnginePath(EnergyManager.Position from, EnergyManager.Position to)
    {
        return FireStation.drive(grid, from, to);
    }

    public List<List<EnergyManager.Position>> fireRoutes() { return simulation.fireRoutes(); }

    public boolean hasFlames() { return simulation.hasFlames(); }

    public boolean extinguish(int row, int column)
    {
        return extinguish(row, column, null);
    }

    public boolean extinguish(int row, int column, EnergyManager.Position station)
    {
        if (!simulation.extinguish(row, column, station)) return false;
        notifyObservers();
        return true;
    }

    // Restituisce il numero del tick corrente.
    public int getCurrentTick() {return simulation.getCurrentTick();}

    /* Calcola il costo di una costruzione usando la policy attiva,
       senza piazzarla realmente nella griglia. */
    public int getPlacementCost(ConstructionType type)
    {
        // Crea una costruzione temporanea usata soltanto per calcolare il costo.
        Construction construction = ConstructionFactory.create(type);
        return city.calculatePlacementCost(construction);
    }

    // Verifica che la posizione indicata si trovi all'interno della griglia.
    private void requireValidPosition(int row, int column)
    {
        if (!grid.isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid: row=" + row + ", column=" + column);
        }
    }

    /* Invasione nemica temporaneamente disattivata.
    // Include anche l'assalto appena respinto dalle difese.
    public EnemyInvasion.Plan getInvasionTurn()
    {
        return simulation.getInvasionTurn();
    }

    // Restituisce i dati necessari per animare l'invasione in corso.
    public EnemyInvasion.Plan getActiveInvasion()
    {
        return simulation.getActiveInvasion();
    }
    */

    // Restituisce i dati della linea colpita dal terremoto attivo.
    public String getActiveEarthquakeDirection()
    {
        return simulation.getActiveEarthquakeDirection();
    }

    // Restituisce l'indice della riga o colonna colpita dal terremoto attivo.
    public int getActiveEarthquakeLineIndex()
    {
        return simulation.getActiveEarthquakeLineIndex();
    }

    // Restituisce la direzione dello tsunami attivo.
    public String getActiveTsunamiDirection()
    {
        return simulation.getActiveTsunamiDirection();
    }

    // Restituisce l'avanzamento dello tsunami attivo.
    public int getActiveTsunamiAdvancementLength()
    {
        return simulation.getActiveTsunamiAdvancementLength();
    }

    public boolean hasActiveCasino() { return grid.activeCasinos() > 0; }

    // Il naufragio modifica le residenze anche se il sindaco non avanza di turno.
    public int registerCruiseWreck()
    {
        int lost = grid.removeResidents(57);
        if (lost > 0)
        {
            simulation.refreshAfterPopulationChange();
            notifyObservers();
        }
        return lost;
    }

    public int rewardVipNight()
    {
        if (!hasActiveCasino()) return 0;
        int reward = (int) Math.min(Casino.VIP_REVENUE, Integer.MAX_VALUE - (long) city.getBudget());
        city.updateBudget(reward);
        return reward;
    }

    public int claimMatchRevenue()
    {
        return hasOpenStadium() ? calendar.claimMatchRevenue(city, true) : 0;
    }

    private int offeredRound = -1;

    // Una stagione appartiene allo stadio distrutto, non al prossimo impianto.
    // Prima di azzerare il calendario conserva il risultato o rimborsa la puntata pendente.
    private boolean resetLostStadium()
    {
        if (hasOpenStadium() || !calendar.hasStadiumHistory()) return false;
        MailMessage result = calendar.settle(city, false, getCurrentTick());
        if (result != null) getMailbox().addMessage(result);
        calendar.resetStadium();
        offeredRound = -1;
        return true;
    }

    // Il calendario scorre fra i tick. La GUI chiama questo metodo solo a simulazione libera.
    public boolean updateFootball()
    {
        if (resetLostStadium()) return true;
        if (calendar.ticket() != null)
        {
            MailMessage result = calendar.settle(city, hasOpenStadium(), getCurrentTick());
            if (result != null)
            {
                getMailbox().addMessage(result);
                return true;
            }
        }
        int round = calendar.openRound();
        if (round < 0 || offeredRound == round || grid.activeCasinos() == 0 || !hasOpenStadium()) return false;
        offeredRound = round;
        return getMailbox().addMessage(new MailMessage(calendar.invitation(round), "Casinò Venezia",
                "È possibile scommettere sulla partita di stasera!",
                "SimCity   –   " + FootballMatch.opponent(round), getCurrentTick()));
    }

    public void placeBet(int round, FootballMatch.Market market, int pick, int stake)
    {
        if (grid.activeCasinos() == 0 || !hasOpenStadium())
            throw new IllegalStateException("Servono un casinò alimentato e uno stadio completato");
        calendar.bet(city, round, market, pick, stake);
        notifyObservers();
    }

    public MatchCalendar matchCalendar() { return calendar; }

    // Stato precedente a Next Tick, mantenuto in memoria senza toccare il salvataggio su disco.
    public record TickCheckpoint(Progress progress, AchievementManager.State achievements,
                                 AchievementChecker.State checker, int offeredRound) { }

    public TickCheckpoint createTickCheckpoint()
    {
        return new TickCheckpoint(createProgress(), achievementManager.saveState(),
                achievementChecker.saveState(grid), offeredRound);
    }

    public Controller restoreTickCheckpoint(TickCheckpoint checkpoint)
    {
        Controller restored = checkpoint.progress().restoreController(achievementManager);
        restored.achievementChecker.restoreState(checkpoint.checker(), restored.grid);
        restored.offeredRound = checkpoint.offeredRound();
        achievementManager.restoreState(checkpoint.achievements());
        return restored;
    }

    // Crea i dati necessari per salvare lo stato attuale della partita.
    public Progress createProgress()
    {
        resetLostStadium();
        Progress progress = Progress.fromGame(grid, city, simulation);
        progress.saveCalendar(calendar);
        return progress;
    }

    /** Fornisce alla vista la casella di posta della partita corrente. */
    public Mailbox getMailbox()
    {
        return simulation.getMailbox();
    }

    /** Ripristina le lettere salvate; i vecchi salvataggi lasciano la posta vuota. */
    public void restoreMailbox(List<MailMessage> messages)
    {
        if (messages == null)
        {
            return;
        }

        for (MailMessage message : messages)
        {
            // I vecchi salvataggi possono contenere le quattro lettere dimostrative.
            if (message.getId().matches("test_message_[1-4]")) continue;
            simulation.getMailbox().addMessage(message);
        }
    }

    // Restituisce la riga del bersaglio dell'attacco missilistico.
    public int getActiveMissileTargetRow()
    {
        return simulation.getActiveMissileTargetRow();
    }

    // Restituisce la colonna del bersaglio dell'attacco missilistico.
    public int getActiveMissileTargetColumn()
    {
        return simulation.getActiveMissileTargetColumn();
    }

    // Indica se il missile dell'evento attivo è stato intercettato.
    public boolean isActiveMissileIntercepted()
    {
        return simulation.isActiveMissileIntercepted();
    }

    // Indica se la difesa antimissile è stata resa disponibile.
    public boolean isMissileDefenseAvailable()
    {
        return simulation.isMissileDefenseAvailable();
    }

    // Verifica se è possibile acquistare la difesa antimissile.
    public boolean canBuyMissileDefense()
    {
        return simulation.canBuyMissileDefense();
    }

    // Acquista la difesa antimissile e notifica gli osservatori in caso di successo.
    public boolean buyMissileDefense()
    {
        boolean bought = simulation.buyMissileDefense();

        if (bought)
        {
            notifyObservers();
        }

        return bought;
    }

    // Verifica se è possibile riparare la difesa antimissile.
    public boolean canRepairMissileDefense()
    {
        return simulation.canRepairMissileDefense();
    }

    // Ripara la difesa antimissile e notifica gli osservatori in caso di successo.
    public boolean repairMissileDefense()
    {
        boolean repaired = simulation.repairMissileDefense();

        if (repaired)
        {
            notifyObservers();
        }

        return repaired;
    }

    // Ripara completamente la difesa e notifica gli osservatori in caso di successo.
    public boolean repairMissileDefenseFully()
    {
        boolean repaired = simulation.repairMissileDefenseFully();

        if (repaired)
        {
            notifyObservers();
        }

        return repaired;
    }

    // Indica se la difesa antimissile è stata acquistata.
    public boolean isMissileDefensePurchased()
    {
        return simulation.isMissileDefensePurchased();
    }

    // Indica se la difesa antimissile è attualmente operativa.
    public boolean isMissileDefenseActive()
    {
        return simulation.isMissileDefenseActive();
    }

    // Restituisce il numero di colpi che la difesa può ancora assorbire.
    public int getMissileDefenseHitsRemaining()
    {
        return simulation.getMissileDefenseHitsRemaining();
    }

    // Restituisce il costo di acquisto della difesa antimissile.
    public int getMissileDefensePurchaseCost()
    {
        return simulation.getMissileDefensePurchaseCost();
    }

    // Restituisce la percentuale di sconto sull'acquisto della difesa.
    public int getMissileDefensePurchaseDiscountPercentage()
    {
        return simulation.getMissileDefensePurchaseDiscountPercentage();
    }

    // Restituisce il costo di una riparazione della difesa.
    public int getMissileDefenseRepairCost()
    {
        return simulation.getMissileDefenseRepairCost();
    }

    // Restituisce il costo del ripristino completo della difesa.
    public int getMissileDefenseFullRepairCost()
    {
        return simulation.getMissileDefenseFullRepairCost();
    }

    // Ripristina lo stato della difesa antimissile da un salvataggio.
    public void restoreMissileDefenseState(boolean purchased, int hitsRemaining)
    {
        simulation.restoreMissileDefenseState(purchased, hitsRemaining);
    }

    // Verifica se l'obiettivo indicato è stato sbloccato.
    public boolean isAchievementUnlocked(Achievement achievement)
    {
        return achievementManager.isUnlocked(achievement);
    }

    public boolean isStrikeActive()
    {
        return simulation.isStrikeActive();
    }

    public boolean hasOrdinaryEvent()
    {
        return simulation.hasOrdinaryEvent();
    }

    // Restituisce il tipo dell'evento attualmente attivo.
    public EventType getActiveEventType()
    {
        return simulation.getActiveEventType();
    }

    // Indica se la partita è terminata.
    public boolean isGameOver()
    {
        return simulation.isGameOver();
    }

    // Ripristina il numero di tick trascorsi in condizioni economiche critiche.
    public void restoreBankruptcyState(int criticalTicks)
    {
        simulation.restoreBankruptcyState(criticalTicks);
    }

    // Verifica se il tipo di costruzione è stato sbloccato al tick corrente.
    public boolean isConstructionUnlocked(ConstructionType type)
    {
        Construction construction = ConstructionFactory.create(type);

        return simulation.getCurrentTick() >= construction.getUnlockTick();
    }

    // Restituisce il numero di attività criminali eliminate nel tick.
    public int getRemovedCriminalActivities()
    {
        return simulation.getRemovedCriminalActivities();
    }

    // Restituisce il numero di gruppi terroristici eliminati nel tick.
    public int getRemovedTerroristicGroups()
    {
        return simulation.getRemovedTerroristicGroups();
    }

    // Restituisce il numero di gruppi terroristici eliminati dalle basi militari nel tick.
    public int getRemovedTerroristicGroupsByMilitary()
    {
        return simulation.getRemovedTerroristicGroupsByMilitary();
    }

    // Indica se è comparso un nuovo gruppo terroristico durante il tick.
    public boolean wasTerroristicGroupCreated()
    {
        return simulation.wasTerroristicGroupCreated();
    }

}
