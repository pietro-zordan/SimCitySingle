package model;

import util.PerformanceMonitor;

import Events.*;
import policies.Policy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/* Gestisce lo scorrere dei tick della partita.
   Aggiorna la città e gli eventi e controlla quando è possibile cambiare policy. */
public class Simulation{

    private static final int POLICY_CHANGE_INTERVAL = 12;
    private static final int CC_UNLOCK_TICK = 40;
    private static final int CC_INTERVAL = 10;
    private static final int FREEMASONRY_INVITATION_TICK = 500;
    private static final boolean UFO_ENABLED = false;
    private static final int UFO_QUIET_START_TICK = 508;
    private static final int UFO_QUIET_END_TICK = 512;

    private final Random random = new Random();
    private int currentTick;
    private int lastPolicyChangeTick;
    private FreemasonryChoice freemasonryChoice = FreemasonryChoice.PENDING;
    private boolean masonicLodgePresent;
    private int masonicLodgeRemovedTick = -1;
    private final City city;
    private final Mailbox mailbox = new Mailbox();
    private Event activeEvent;
    private Strike activeStrike;
    private int strikeTicksPassed;
    private boolean raining;
    // private EnemyInvasion.Plan finalAssault;
    // private EnemyInvasion pausedInvasion;
    private int eventTicksPassed;
    private final Grid grid;
    private final Deque<Integer> demolitionTicks = new ArrayDeque<>();
    private final BankruptcyManager bankruptcyManager;
    private final BankManager bankManager;
    private final InsuranceManager insuranceManager;
    private final MissileDefense missileDefense;
    private final TerrorManager terrorManager;
    private boolean terroristicGroupCreated;
    private boolean blackoutOccurredThisTick;
    private boolean seaMonsterThisTick;
    private boolean seaMonsterDisabled;
    private static final int SEA_MONSTER_MIN_TICK = 400;
    private static final int SEA_MONSTER_COOLDOWN = 50;
    private int lastSeaMonsterTick = -1;

    private final CrimeManager crimeManager;
    private final PortTrade trade = new PortTrade();
    private int removedCriminalActivities;
    private int removedTerroristicGroups;

    // Crea una nuova simulazione partendo dal tick zero.
    public Simulation(City city, Grid grid)
    {
        this(city, grid, 0, 0, false);
    }

    // Crea una simulazione usando i tick recuperati da un salvataggio.
    public Simulation(City city, Grid grid, int currentTick, int lastPolicyChangeTick)
    {
        this(city, grid, currentTick, lastPolicyChangeTick, false);
    }

    // Inizializza la simulazione con la città, la griglia, il tick e lo stato assicurativo indicati.
    public Simulation(City city, Grid grid, int currentTick, int lastPolicyChangeTick, boolean tsunamiInsuranceActive)
    {
        if (city == null)
        {
            throw new IllegalArgumentException("The city cannot be null");
        }

        if (grid == null)
        {
            throw new IllegalArgumentException("The grid cannot be null");
        }

        if (currentTick < 0)
        {
            throw new IllegalArgumentException("Current tick cannot be negative");
        }

        if (lastPolicyChangeTick < 0 || lastPolicyChangeTick > currentTick)
        {
            throw new IllegalArgumentException("Invalid last policy change tick");
        }

        this.city = city;
        this.grid = grid;
        this.currentTick = currentTick;
        this.lastPolicyChangeTick = lastPolicyChangeTick;
        this.bankruptcyManager = new BankruptcyManager();
        this.bankManager = new BankManager(city, grid);
        this.insuranceManager = new InsuranceManager(city, grid, tsunamiInsuranceActive);
        this.missileDefense = new MissileDefense();
        this.terrorManager = new TerrorManager(city, grid);
        this.crimeManager = new CrimeManager(city, grid);
    }

    public long stockOf(Product product) { return trade.stockOf(product); }

    private Port availablePort(int row, int column)
    {
        if (isGameOver() || !grid.isInside(row, column) || isCellOnFire(row, column)) return null;
        if (grid.getCell(row, column).getConstruction() instanceof Port port) return port;
        return null;
    }

    public Port.Cargo cargoAt(int row, int column)
    {
        Port port = availablePort(row, column);
        return port == null ? null : port.cargo();
    }

    public PortTrade.Order approachPort(int row, int column)
    {
        Port port = availablePort(row, column);
        return port == null ? null : trade.approach(port, currentTick);
    }

    public Set<Product> freightProducts(int row, int column)
    {
        if (availablePort(row, column) == null) return Set.of();
        return grid.freightProducts(row, column, cell -> isCellOnFire(cell.getRow(), cell.getColumn()));
    }

    // La penalità in tick decorre dalla partenza. Lo scarico può avvenire solo dopo l'arrivo.
    public void startCargoTrip(int row, int column, PortTrade.Order order)
    {
        Port port = availablePort(row, column);
        if (port != null) port.readyForDelivery(order, currentTick, grid.trafficImpact(port).delay());
    }

    public boolean deliverCargo(int row, int column, PortTrade.Order order)
    {
        Port port = availablePort(row, column);
        return port != null && port.readyForDelivery(order, currentTick, grid.trafficImpact(port).delay())
                // Ricontrolla alla vendita: durante l'attesa può essere cambiata la rete.
                && freightProducts(row, column).containsAll(order.items().keySet())
                && trade.deliver(port, order, city);
    }

    // L'arrivo resta nella quota dei dodici tick. Una nave perduta non viene sostituita gratis.
    public boolean cancelCargo(int row, int column, PortTrade.Order order)
    {
        Port port = availablePort(row, column);
        return port != null && port.cancelUnpaid(order);
    }

    public void leavePort(int row, int column, PortTrade.Order order)
    {
        Port port = availablePort(row, column);
        if (port != null) port.depart(order);
    }

    public PortTrade.State saveTrade() { return trade.save(); }
    public void restoreTrade(PortTrade.State state)
    {
        trade.restore(state);
        // I vecchi salvataggi non distinguevano i porti: conserva la quota pregressa
        // su ciascun porto, solo finché non scadono gli arrivi della vecchia finestra.
        if (state != null && state.arrivals() != null && !state.arrivals().isEmpty())
            for (Construction construction : grid.getConstructions())
                if (construction instanceof Port port && port.saveArrivalTicks().isEmpty())
                    port.restoreArrivalTicks(state.arrivals());
    }

    public int strikeTicksRemaining()
    {
        // -1 indica uno sciopero attivo senza una scadenza fissa.
        if (activeStrike != null) return -1;
        return 0;
    }

    public boolean isStrikeActive()
    {
        return activeStrike != null;
    }

    public EventState saveEventState()
    {
        // Mantiene compatibili i salvataggi con un solo evento, incluso lo sciopero.
        if (activeEvent == null) return EventState.capture(activeStrike, strikeTicksPassed, grid);
        return EventState.capture(activeEvent, eventTicksPassed, grid);
    }

    public EventState saveConcurrentStrikeState()
    {
        return activeEvent == null ? null : EventState.capture(activeStrike, strikeTicksPassed, grid);
    }

    public void restoreEventState(EventState state)
    {
        if (state == null) return;
        if (state.type() == EventType.STRIKE)
        {
            if (activeStrike != null) activeStrike.end();
            activeStrike = (Strike) state.restore(city, grid, missileDefense);
            strikeTicksPassed = Math.max(0, state.elapsed());
            finishStrikeIfEmpty();
        }
        else
        {
            activeEvent = state.restore(city, grid, missileDefense);
            eventTicksPassed = Math.max(0, state.elapsed());
        }
        city.refreshStatistics();
    }

    public TerrorManager.State saveTerrorState()
    {
        return terrorManager.saveState();
    }

    public void restoreTerrorState(TerrorManager.State state)
    {
        terrorManager.restoreState(state);
    }

    // Controlla se sono trascorsi almeno dodici tick dall'ultimo cambio di policy.
    public boolean canChangePolicy()
    {
        int passedTicks = currentTick - lastPolicyChangeTick;

        return passedTicks >= POLICY_CHANGE_INTERVAL;
    }

    // Restituisce la scelta del giocatore relativa alla loggia.
    public FreemasonryChoice getFreemasonryChoice()
    {
        return freemasonryChoice;
    }

    /** Restituisce la casella di posta associata alla simulazione. */
    public Mailbox getMailbox()
    {
        return mailbox;
    }

    // Restituisce il tick in cui è stata rimossa la loggia.
    public int getMasonicLodgeRemovedTick()
    {
        return masonicLodgeRemovedTick;
    }

    // Ripristina il tick di rimozione della loggia se compatibile con il tick corrente.
    public void restoreMasonicLodgeRemovedTick(int removedTick)
    {
        if (removedTick >= 0 && removedTick <= currentTick)
        {
            masonicLodgeRemovedTick = removedTick;
        }
    }

    // Verifica se l'invito alla loggia è disponibile e non ha ancora ricevuto risposta.
    public boolean isFreemasonryInvitationPending()
    {
        return currentTick >= FREEMASONRY_INVITATION_TICK && freemasonryChoice == FreemasonryChoice.PENDING;
    }

    // Registra una scelta valida relativa all'invito alla loggia.
    public boolean chooseFreemasonry(FreemasonryChoice choice)
    {
        if (!isFreemasonryInvitationPending() || choice == null || choice == FreemasonryChoice.PENDING)
        {
            return false;
        }

        freemasonryChoice = choice;
        tryToPlaceMasonicLodge();
        return true;
    }

    // Ripristina la scelta relativa alla loggia e ne verifica il piazzamento.
    public void restoreFreemasonryChoice(FreemasonryChoice choice)
    {
        freemasonryChoice = choice == null ? FreemasonryChoice.PENDING : choice;
        tryToPlaceMasonicLodge();
    }

    // Occupa la prima casella costruibile quando il giocatore ha accettato.
    // La loggia non usa budget e non può consumare l'ultima casella destinata alle strade.
    public void tryToPlaceMasonicLodge()
    {
        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof MasonicLodge)
            {
                masonicLodgePresent = true;
                return;
            }
        }

        if (masonicLodgePresent)
        {
            // A removed lodge returns on a later tick, even if its cell is free.
            masonicLodgePresent = false;
            masonicLodgeRemovedTick = currentTick;
            return;
        }

        if (freemasonryChoice != FreemasonryChoice.ACCEPTED
                || currentTick <= masonicLodgeRemovedTick || grid.countBuildableCells() <= 1)
        {
            return;
        }

        MasonicLodge lodge = new MasonicLodge();
        if (!grid.canSupportConstruction(lodge))
        {
            return;
        }

        List<Cell> available = grid.getBuildableCells();
        available.sort(Comparator.comparingInt(Cell::getRow).thenComparingInt(Cell::getColumn));

        if (!available.isEmpty())
        {
            Cell cell = available.get(0);
            grid.placeConstruction(lodge, cell.getRow(), cell.getColumn());
            masonicLodgePresent = true;
            city.refreshStatistics();
        }
    }

    // Cambia la policy se è valida e sono trascorsi abbastanza tick.
    public boolean changePolicy(Policy newPolicy)
    {
        if (newPolicy == null)
        {
            return false;
        }

        if (!canChangePolicy())
        {
            return false;
        }

        city.setPolicy(newPolicy);
        city.refreshStatistics();
        lastPolicyChangeTick = currentTick;

        return true;
    }

    // Restituisce quanti tick mancano prima di poter cambiare nuovamente policy.
    public int getTicksToPolicyChange() {
        int passedTicks = currentTick - lastPolicyChangeTick;
        int remaining = POLICY_CHANGE_INTERVAL - passedTicks;
        return Math.max(0, remaining);
    }

    // Verifica se la banca è disponibile al tick corrente.
    public boolean canPlaceBank()
    {
        return bankManager.canPlaceBank(currentTick);
    }

    // Verifica se l'impresa di costruzione è stata sbloccata.
    public boolean canPlaceConstructionCompany()
    {
        return currentTick >= CC_UNLOCK_TICK;
    }

    // Verifica che il tick di sblocco sia raggiunto e che esista una base militare.
    public boolean isMissileDefenseAvailable()
    {
        return currentTick >= MissileDefense.UNLOCK_TICK && grid.hasMilitaryBase();
    }

    // Verifica se la difesa antimissile è disponibile e non ancora acquistata.
    public boolean canBuyMissileDefense()
    {
        return isMissileDefenseAvailable() && !missileDefense.isPurchased();
    }

    // Tenta l'acquisto della difesa antimissile verificando disponibilità e bilancio.
    public boolean buyMissileDefense()
    {
        int cost = getMissileDefensePurchaseCost();

        if (!canBuyMissileDefense() || city.getBudget() < cost)
        {
            return false;
        }

        city.updateBudget(-cost);

        return missileDefense.purchase();
    }

    // Verifica se la difesa è stata acquistata e necessita di riparazione.
    public boolean canRepairMissileDefense()
    {
        return missileDefense.isPurchased() && missileDefense.getHitsRemaining() < MissileDefense.MAX_HITS;
    }

    // Tenta una riparazione singola della difesa verificando il bilancio.
    public boolean repairMissileDefense()
    {
        if (!canRepairMissileDefense() || city.getBudget() < MissileDefense.REPAIR_COST)
        {
            return false;
        }

        city.updateBudget(-MissileDefense.REPAIR_COST);

        return missileDefense.repairOneHit();
    }

    // Tenta il ripristino completo della difesa antimissile.
    public boolean repairMissileDefenseFully()
    {
        int cost = getMissileDefenseFullRepairCost();

        if (!canRepairMissileDefense() || city.getBudget() < cost)
        {
            return false;
        }

        city.updateBudget(-cost);

        return missileDefense.repairAllHits();
    }

    // Indica se la difesa antimissile è stata acquistata.
    public boolean isMissileDefensePurchased()
    {
        return missileDefense.isPurchased();
    }

    // Indica se la difesa antimissile è operativa.
    public boolean isMissileDefenseActive()
    {
        return missileDefense.isActive();
    }

    // Restituisce i punti di resistenza residui della difesa.
    public int getMissileDefenseHitsRemaining()
    {
        return missileDefense.getHitsRemaining();
    }

    // Calcola il prezzo della difesa dopo aver applicato lo sconto delle basi militari.
    public int getMissileDefensePurchaseCost()
    {
        int payablePercentage = 100 - getMissileDefensePurchaseDiscountPercentage();
        return MissileDefense.PURCHASE_COST * payablePercentage / 100;
    }

    // Somma 5 punti percentuali di sconto per base militare, fino a sei basi.
    public int getMissileDefensePurchaseDiscountPercentage()
    {
        return Math.min(grid.getNumberOfMilitaryBases(), 6) * 5;
    }

    // Restituisce il costo di una riparazione singola della difesa.
    public int getMissileDefenseRepairCost()
    {
        return MissileDefense.REPAIR_COST;
    }

    // Moltiplica i punti di resistenza mancanti per il costo di una riparazione singola.
    public int getMissileDefenseFullRepairCost()
    {
        int missingHits = MissileDefense.MAX_HITS - missileDefense.getHitsRemaining();
        return missingHits * MissileDefense.REPAIR_COST;
    }

    // Ripristina lo stato di acquisto e resistenza della difesa antimissile.
    public void restoreMissileDefenseState(boolean purchased, int hitsRemaining)
    {
        missileDefense.restoreState(purchased, hitsRemaining);
    }

    // Crea casualmente uno degli eventi disponibili.
    Event createRandomEvent()
    {
        // Estrae prima il tipo, poi crea soltanto l'evento selezionato.
        // L'ordine e la probabilità di scelta rimangono quelli dell'array originale.
        int selectedEvent = random.nextInt(7);

        return switch (selectedEvent)
        {
            case 0 -> new HackerAttack(city, grid);
            case 1 -> new EnergyCrisis(city, grid);
            case 2 -> new Fire(city, grid);
            case 3 -> new Tsunami(city, grid);
            case 4 -> new EconomicBoom(city, grid);
            case 5 -> new Earthquake(city, grid);
            default -> new MissileAttack(city, grid, missileDefense);
        };
    }

    // Sorteggio separato: lo sciopero può iniziare anche con un evento ordinario attivo.
    Strike createStrike()
    {
        return new Strike(city, grid);
    }

    /* Aggiorna la città e l'evento attivo.
       Se non ci sono eventi, prova ad avviarne uno casuale e infine incrementa il tick. */
    public boolean updateOfOneTick()
    {
        if (isGameOver())
        {
            throw new IllegalStateException("The game is over");
        }

        if (isFreemasonryInvitationPending())
        {
            throw new IllegalStateException("Choose an answer to the invitation before continuing");
        }

        long phaseStarted = PerformanceMonitor.start();
        List<Construction> poweredBeforeTick = getPoweredConstructions();

        blackoutOccurredThisTick = false;
        // finalAssault = null;
        // La prima ricostruzione avviene nel turno successivo all'onda, anche senza animazione.
        if (activeEvent instanceof Tsunami && eventTicksPassed == 0)
        {
            insuranceManager.startTsunamiReconstruction();
        }

        boolean fireAtStart = activeEvent instanceof Fire;
        boolean quietPeriod = isUfoQuietPeriod(currentTick + 1);

        if (quietPeriod && activeEvent != null)
        {
            /* Invasione nemica temporaneamente disattivata.
            // Durante la pausa UFO i superstiti non attaccano e non vengono rimpiazzati.
            if (activeEvent instanceof EnemyInvasion invasion)
            {
                pausedInvasion = invasion;
            }
            else
            {
                activeEvent.end();
            }
            */
            // Gli eventi già in corso terminano prima dei due turni di
            // preparazione; non partono nuovi eventi fino al 512.
            // Uno sciopero già attivo, invece, dipende ancora dalla felicità.
            activeEvent.end();
            activeEvent = null;
            eventTicksPassed = 0;
        }

        PerformanceMonitor.end("Tick: preparazione", phaseStarted);
        phaseStarted = PerformanceMonitor.start();
        city.updateOfOneTick();
        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof Commercial shop) trade.produce(shop);
        }
        PerformanceMonitor.end("Tick: citta", phaseStarted);
        phaseStarted = PerformanceMonitor.start();

        /* Invasione nemica temporaneamente disattivata.
        if (!quietPeriod && pausedInvasion != null)
        {
            activeEvent = pausedInvasion;
            pausedInvasion = null;
        }
        */

        boolean ordinaryEventAtStart = activeEvent != null;
        if (!quietPeriod && ordinaryEventAtStart)
        {
            activeEvent.updateOfOneTick();
            eventTicksPassed++;

            if (activeEvent.isFinished(eventTicksPassed))
            {
                // finishEvent();
                activeEvent.end();
                activeEvent = null;
                eventTicksPassed = 0;
            }
        }
        else if (!quietPeriod)
        {
            /* Invasione nemica temporaneamente disattivata.
            // L'invasione ha un tiro proprio, così con probabilità 1 è subito verificabile al tick 100.
            if (currentTick + 1 >= EnemyInvasion.UNLOCK_TICK)
            {
                startEventForTick(new EnemyInvasion(city, grid), currentTick + 1);
            }
            if (!isEventActive() && finalAssault == null)
            {
                startEventForTick(createRandomEvent(), currentTick + 1);
            }
            */
        }

        if (!quietPeriod)
        {
            // Il rischio di sciopero dipende direttamente dalla felicità, anche durante altri eventi.
            if (activeStrike == null && city.getGlobalHappiness() < 0)
                startEventForTick(createStrike(), currentTick + 1);
            // Come prima, non estrarre un secondo evento ordinario nel turno in cui termina il primo.
            if (!ordinaryEventAtStart && activeEvent == null)
                startEventForTick(createRandomEvent(), currentTick + 1);
        }

        PerformanceMonitor.end("Tick: eventi", phaseStarted);
        phaseStarted = PerformanceMonitor.start();
        insuranceManager.updateReconstruction();
        PerformanceMonitor.end("Tick: ricostruzione", phaseStarted);
        phaseStarted = PerformanceMonitor.start();

        // Creazione e rimozione usano il tick che il giocatore vedrà a fine turno.
        currentTick++;

        // Prima agiscono le stazioni di polizia.
        int removedThreats = crimeManager.tryToDestroyCriminalActivities(currentTick);

        removedCriminalActivities = crimeManager.getRemovedCriminalActivities();

        removedTerroristicGroups = crimeManager.getRemovedTerroristicGroups();

        if (removedThreats > 0)
        {
            city.refreshStatistics();
        }

        // Solo dopo può comparire una nuova attività criminale
        boolean criminalActivityCreated = crimeManager.tryToCreateCriminalActivity(currentTick);
        PerformanceMonitor.end("Tick: criminalita", phaseStarted);
        phaseStarted = PerformanceMonitor.start();

        expireDemolitions();

        bankManager.update(currentTick);

        bankruptcyManager.update(city.getBudget(), city.getGlobalEconomy(), city.getMaintenance());

        terroristicGroupCreated = terrorManager.updateOfOneTick();

        tryToPlaceMasonicLodge();

        // Lo sciopero si aggiorna anche durante un evento ordinario o la pausa UFO.
        if (activeStrike != null)
        {
            city.refreshStatistics();
            activeStrike.updateOfOneTick();
            strikeTicksPassed++;
            finishStrikeIfEmpty();
        }

        blackoutOccurredThisTick = hasNewBlackout(poweredBeforeTick);
        // L'ultimo turno dell'incendio può chiudere l'evento mentre i pompieri sono ancora fuori.
        seaMonsterThisTick = !quietPeriod && !fireAtStart && rollSeaMonster(random);
        PerformanceMonitor.end("Tick: altri sistemi", phaseStarted);

        // Il valore restituito attiva l'avviso nella GUI. Il riciclaggio compare in silenzio.
        return criminalActivityCreated && !crimeManager.wasLastActivityDisguised();
    }

    // Raccoglie gli edifici che richiedono energia e che risultano alimentati prima del tick.
    private List<Construction> getPoweredConstructions()
    {
        List<Construction> poweredConstructions = new ArrayList<>();

        for (Construction construction : grid.getConstructions())
        {
            if (construction.requiresPower() && construction.isPowered())
            {
                poweredConstructions.add(construction);
            }
        }

        return poweredConstructions;
    }

    // Verifica se un edificio ancora presente ha perso l'alimentazione durante il tick.
    private boolean hasNewBlackout(List<Construction> poweredBeforeTick)
    {
        Set<Construction> currentConstructions = new HashSet<>(grid.getConstructions());

        for (Construction construction : poweredBeforeTick)
        {
            if (currentConstructions.contains(construction)
                    && construction.requiresPower() && !construction.isPowered())
            {
                return true;
            }
        }

        return false;
    }

    // Indica se è stato rilevato un nuovo blackout durante il tick.
    public boolean didBlackoutOccurThisTick()
    {
        return blackoutOccurredThisTick;
    }

    boolean rollSeaMonster(Random random)
    {
        return !seaMonsterDisabled && currentTick >= SEA_MONSTER_MIN_TICK
                && (lastSeaMonsterTick < 0 || currentTick - lastSeaMonsterTick >= SEA_MONSTER_COOLDOWN)
                && !(activeEvent instanceof Fire) && random.nextInt(100) == 0;
    }

    // Il cooldown parte solo quando l'incontro automatico viene effettivamente mostrato.
    public void registerSeaMonsterEncounter()
    {
        lastSeaMonsterTick = currentTick;
        seaMonsterThisTick = false;
    }

    public int getLastSeaMonsterTick() { return lastSeaMonsterTick; }

    public void restoreLastSeaMonsterTick(Integer tick)
    {
        lastSeaMonsterTick = tick != null && tick >= SEA_MONSTER_MIN_TICK && tick <= currentTick ? tick : -1;
    }

    public boolean seaMonsterThisTick() { return seaMonsterThisTick; }

    public boolean isSeaMonsterDisabled() { return seaMonsterDisabled; }

    // Riattivare il mostro consente nuovi sorteggi solo dal tick successivo.
    public void setSeaMonsterDisabled(boolean disabled)
    {
        seaMonsterDisabled = disabled;
        if (disabled) seaMonsterThisTick = false;
    }

    // Registra una demolizione al tick corrente, occupando uno dei posti disponibili.
    public void registerRemoval()
    {
        expireDemolitions();
        demolitionTicks.addLast(currentTick);
    }

    // Restituisce una copia dei tick delle demolizioni che occupano ancora un posto.
    public List<Integer> getDemolitionTicks()
    {
        expireDemolitions();
        return new ArrayList<>(demolitionTicks);
    }

    // Ripristina i tick di demolizione in ordine cronologico e scarta quelli ormai scaduti.
    public void restoreRemovalState(List<Integer> savedTicks)
    {
        if (savedTicks == null)
        {
            throw new IllegalArgumentException("Demolition ticks cannot be null");
        }

        demolitionTicks.clear();
        int previousTick = -1;
        for (Integer tick : savedTicks)
        {
            if (tick == null || tick < 0 || tick < previousTick || tick > currentTick)
            {
                throw new IllegalArgumentException("Invalid construction company demolition countdown");
            }

            demolitionTicks.addLast(tick);
            previousTick = tick;
        }
        expireDemolitions();
    }

    // Libera un posto per ogni demolizione il cui periodo di attesa è terminato.
    private void expireDemolitions()
    {
        while (!demolitionTicks.isEmpty() && currentTick - demolitionTicks.peekFirst() >= CC_INTERVAL)
        {
            demolitionTicks.removeFirst();
        }
    }

    // Restituisce l'importo massimo del prestito disponibile.
    public int getMaxLoanAmount()
    {
        return bankManager.getMaxLoanAmount();
    }

    // Restituisce il tick dell'ultima richiesta di prestito.
    public int getLastLoanTick()
    {
        return bankManager.getLastLoanTick();
    }

    // Indica se è attivo un prestito.
    public boolean isLoanActive()
    {
        return bankManager.isLoanActive();
    }

    // Restituisce l'importo del prestito registrato.
    public int getLoanAmount()
    {
        return bankManager.getLoanAmount();
    }

    // Restituisce il tick di inizio del prestito.
    public int getLoanStartTick()
    {
        return bankManager.getLoanStartTick();
    }

    // Restituisce il debito residuo da rimborsare.
    public int getRemainingDebt()
    {
        return bankManager.getRemainingDebt();
    }

    // Ripristina i dati del prestito e del debito da un salvataggio.
    public void restoreBankState(int lastLoanTick, boolean loanActive,
            int loanAmount, int loanStartTick, int remainingDebt)
    {
        bankManager.restoreState(lastLoanTick, loanActive, loanAmount, loanStartTick, remainingDebt);
    }

    // Restituisce il limite massimo di energia servibile dalla rete.
    public int getMaxEnergyServed()
    {
        return grid.getMaxEnergyServed();
    }

    // Indica se è attivo almeno un evento, incluso lo sciopero.
    public boolean isEventActive()
    {
        return activeEvent != null || activeStrike != null;
    }

    // Solo gli eventi ordinari impediscono l'avvio di un altro evento.
    public boolean hasOrdinaryEvent()
    {
        return activeEvent != null;
    }

    // Avvia l'evento ricevuto se non ci sono altri eventi attivi e l'estrazione ha successo.
    public void startEvent(Event event)
    {
        startEventForTick(event, currentTick);
    }

    /** Avvia un evento solo se il turno in cui agirebbe non è riservato. */
    private void startEventForTick(Event event, int eventTick)
    {
        if (event == null || (event instanceof Strike ? activeStrike != null : activeEvent != null)
                || isUfoQuietPeriod(eventTick) || (raining && event instanceof Fire))
            return;

        /* Invasione nemica temporaneamente disattivata.
        int unlockTick = currentTick;
        if (event instanceof EnemyInvasion)
        {
            unlockTick = eventTick;
        }
        if (!event.canBeChosen(unlockTick))
        */
        if (!event.canBeChosen(eventTick))
            return;

        event.randomProbability();

        if (event.canStart()) beginEvent(event);
    }

    // Il comando salta il sorteggio, senza consumare un tick o sovrascrivere un evento in corso.
    public boolean triggerPortTsunami(int row, int column)
    {
        if (isGameOver() || hasOrdinaryEvent() || isUfoQuietPeriod(currentTick)) return false;
        Tsunami wave = Tsunami.fromPort(city, grid, row, column);
        if (wave == null) return false;
        beginEvent(wave);
        return true;
    }

    public boolean triggerStadiumMissile()
    {
        if (isGameOver() || hasOrdinaryEvent() || isUfoQuietPeriod(currentTick)) return false;
        MissileAttack missile = MissileAttack.atStadium(city, grid);
        if (missile == null) return false;
        beginEvent(missile);
        return true;
    }

    private void beginEvent(Event event)
    {
        if (event instanceof Strike strike)
        {
            activeStrike = strike;
            strikeTicksPassed = 0;
            strike.start();
            return;
        }
        activeEvent = event;
        eventTicksPassed = 0;
        activeEvent.start();

        /* Invasione nemica temporaneamente disattivata.
        // Quattro basi possono respingere l'intera invasione già al primo turno.
        if (activeEvent instanceof EnemyInvasion invasion && invasion.isFinished(0))
        {
            finishEvent();
        }
        */
        if (activeEvent instanceof Tsunami)
        {
            Tsunami tsunami = (Tsunami) activeEvent;

            insuranceManager.registerTsunamiDamage(tsunami.getDestroyedBuildings(), tsunami.getDirection());
        }
    }

    /* Invasione nemica temporaneamente disattivata.
    // La GUI deve poter mostrare anche il turno in cui cade l'ultimo invasore.
    private void finishEvent()
    {
        if (activeEvent instanceof EnemyInvasion invasion)
        {
            finalAssault = invasion.getPlan();
        }
        activeEvent.end();
        activeEvent = null;
        eventTicksPassed = 0;
    }

    public EnemyInvasion.Plan getInvasionTurn()
    {
        if (finalAssault != null)
        {
            return finalAssault;
        }
        return getActiveInvasion();
    }
    */

    // Un solo interruttore per la lettera, la pausa degli eventi e il sorvolo.
    public boolean isUfoScheduled()
    {
        return UFO_ENABLED && freemasonryChoice == FreemasonryChoice.ACCEPTED;
    }

    /** Riserva i due turni prima e dopo l'avvistamento al sindaco massone. */
    private boolean isUfoQuietPeriod(int tick)
    {
        return isUfoScheduled() && tick >= UFO_QUIET_START_TICK && tick <= UFO_QUIET_END_TICK;
    }

    // La pioggia esclude solo il sorteggio degli incendi spontanei. Non spegne le fiamme né blocca i fulmini.
    public void setRaining(boolean raining)
    {
        this.raining = raining;
    }

    // Il fulmine non consuma un turno e non sostituisce un altro evento.
    public boolean igniteFromLightning(int row, int column)
    {
        if (isGameOver() || hasOrdinaryEvent() || isUfoQuietPeriod(currentTick)
                || !grid.isInside(row, column)) return false;
        Fire fire = new Fire(city, grid);
        if (!fire.igniteBuilding(grid.getCell(row, column))) return false;
        activeEvent = fire;
        eventTicksPassed = 0;
        return true;
    }

    public List<List<EnergyManager.Position>> fireRoutes()
    {
        if (activeEvent instanceof Fire fire) return fire.routes();
        return List.of();
    }

    public boolean hasFlames()
    {
        return activeEvent instanceof Fire fire && !fire.getPendingCells().isEmpty();
    }

    public boolean extinguish(int row, int column)
    {
        return extinguish(row, column, null);
    }

    public boolean extinguish(int row, int column, EnergyManager.Position station)
    {
        if (!(activeEvent instanceof Fire fire) || !grid.isInside(row, column)
                || !fire.extinguish(grid.getCell(row, column), station)) return false;
        finishFireIfContained(fire);
        return true;
    }

    private void finishStrikeIfEmpty()
    {
        if (activeStrike == null) return;
        if (!activeStrike.isFinished(strikeTicksPassed))
            for (Construction building : grid.getConstructions())
                if (building instanceof Commercial shop && shop.isOnStrike()) return;
        activeStrike.end();
        activeStrike = null;
        strikeTicksPassed = 0;
    }

    // Una perdita di abitanti può lasciare i negozi senza scioperanti tra due tick.
    public void refreshAfterPopulationChange()
    {
        city.refreshStatistics();
        if (activeStrike != null)
        {
            activeStrike.updateOfOneTick();
            finishStrikeIfEmpty();
        }
    }

    public void onConstructionRemoved(int row, int column)
    {
        if (activeStrike != null) refreshAfterPopulationChange();
        if (activeEvent instanceof Fire fire)
        {
            fire.forget(grid.getCell(row, column));
            finishFireIfContained(fire);
        }
    }

    private void finishFireIfContained(Fire fire)
    {
        if (fire.isFinished(eventTicksPassed)) endFire();
    }

    private void endFire()
    {
        activeEvent.end();
        activeEvent = null;
        eventTicksPassed = 0;
    }

    // Controlla se una cella è coinvolta nell'incendio attivo.
    public boolean isCellOnFire(int row, int column)
    {
        if (activeEvent instanceof Fire)
        {
            return ((Fire) activeEvent).isCellOnFire(row, column);
        }

        return false;
    }

    // Delega la richiesta del prestito al gestore bancario usando il tick corrente.
    public boolean requestLoan(int amount)
    {
        return bankManager.requestLoan(amount, currentTick);
    }

    // Verifica se è possibile richiedere un prestito al tick corrente.
    public boolean canRequestLoan()
    {
        return bankManager.canRequestLoan(currentTick);
    }



    // Verifica la presenza di almeno una banca alimentata nella città.
    public boolean hasBanks()
    {
        return insuranceManager.hasBanks();
    }

    // Verifica se è possibile acquistare o estendere la copertura contro lo tsunami.
    public boolean canBuyTsunamiInsurance()
    {
        return insuranceManager.canBuyTsunamiInsurance();
    }

    // Delega al gestore assicurativo l'acquisto o l'estensione della copertura.
    public boolean buyTsunamiInsurance()
    {
        return insuranceManager.buyTsunamiInsurance();
    }

    // Restituisce il costo attuale dell'assicurazione contro lo tsunami.
    public int getTsunamiInsuranceCost()
    {
        return insuranceManager.getTsunamiInsuranceCost();
    }

    // Restituisce il numero di edifici ancora da assicurare contro lo tsunami.
    public int getTsunamiInsuranceBuildingCount()
    {
        return insuranceManager.getTsunamiInsuranceBuildingCount();
    }

    // Restituisce la percentuale di sconto sull'assicurazione contro lo tsunami.
    public int getTsunamiInsuranceDiscountPercentage()
    {
        return insuranceManager.getBankDiscountPercentage();
    }

    // Indica se l'assicurazione contro lo tsunami è stata attivata.
    public boolean isTsunamiInsuranceActive()
    {
        return insuranceManager.isTsunamiInsuranceActive();
    }

    // Verifica se è possibile acquistare la protezione antincendio nucleare.
    public boolean canBuyNuclearFireProtection()
    {
        return insuranceManager.canBuyNuclearFireProtection();
    }

    // Restituisce il costo attuale della protezione antincendio nucleare.
    public int getNuclearFireProtectionCost()
    {
        return insuranceManager.getNuclearFireProtectionCost();
    }

    // Restituisce il numero di centrali nucleari ancora prive di protezione.
    public int getNuclearPlantsNeedingFireProtectionCount()
    {
        return insuranceManager.getNuclearPlantsNeedingFireProtectionCount();
    }

    // Restituisce la percentuale di sconto sulla protezione antincendio nucleare.
    public int getNuclearFireProtectionDiscountPercentage()
    {
        return insuranceManager.getBankDiscountPercentage();
    }

    // Delega l'acquisto della protezione nucleare al gestore assicurativo.
    public boolean buyNuclearFireProtection()
    {
        return insuranceManager.buyNuclearFireProtection();
    }

    // Avvia la ricostruzione degli edifici assicurati contro lo tsunami.
    public void startTsunamiReconstruction()
    {
        insuranceManager.startTsunamiReconstruction();
    }

    // Indica se un edificio assicurato è stato ricostruito durante il tick.
    public boolean wasTsunamiReconstructionRestoredThisTick()
    {
        return insuranceManager.wasReconstructionRestoredThisTick();
    }

    // Indica se la ricostruzione assicurativa è terminata durante il tick.
    public boolean wasTsunamiReconstructionCompletedThisTick()
    {
        return insuranceManager.wasReconstructionCompletedThisTick();
    }

    public List<ReconstructionEntry>
    getPendingTsunamiReconstructions()
    {
        return insuranceManager.getPendingReconstructions();
    }

    // Restituisce la direzione dello tsunami associato alla ricostruzione.
    public String getTsunamiReconstructionDirection()
    {
        return insuranceManager.getReconstructionDirection();
    }

    // Ripristina lo stato della ricostruzione assicurativa salvata.
    public void restoreTsunamiReconstruction(List<ReconstructionEntry> entries, String direction)
    {
        insuranceManager.restorePendingReconstruction(entries, direction);
    }

    // Controlla se una costruzione ha ricevuto il bonus del boom economico attivo.
    public boolean isConstructionBoosted(Construction construction) {
        if (activeEvent == null || construction == null) {
            return false;
        }

        if (activeEvent instanceof EconomicBoom)
        {
            return ((EconomicBoom)activeEvent).isBoosted(construction);
        }

        return false;
    }

    // Calcola quante demolizioni si possono ancora fare con le imprese edili alimentate.
    public int getAvailableRemovals()
    {
        expireDemolitions();
        int freeSlots = grid.getNumberOfPoweredCC() - demolitionTicks.size();
        return Math.max(0, freeSlots);
    }

    // Verifica se il giocatore dispone ancora di almeno una demolizione.
    public boolean canRemoveConstruction()
    {
        return getAvailableRemovals() > 0;
    }


    // Restituisce il tick attuale della simulazione.
    public int getCurrentTick()
    {
        return currentTick;
    }

    /* Invasione nemica temporaneamente disattivata.
    // Restituisce alla GUI solo l'ingresso e le coordinate degli edifici realmente colpiti.
    public EnemyInvasion.Plan getActiveInvasion()
    {
        if (activeEvent instanceof EnemyInvasion invasion)
        {
            return invasion.getPlan();
        }
        return null;
    }
    */

    // Espone la linea del terremoto alla GUI senza farle accedere alle celle del modello.
    public String getActiveEarthquakeDirection()
    {
        if (activeEvent instanceof Earthquake)
        {
            Earthquake earthquake = (Earthquake) activeEvent;
            return earthquake.getDirection();
        }
        return null;
    }

    // Restituisce l'indice della linea colpita dal terremoto attivo, oppure -1.
    public int getActiveEarthquakeLineIndex()
    {
        if (activeEvent instanceof Earthquake)
        {
            Earthquake earthquake = (Earthquake) activeEvent;
            return earthquake.getAffectedLineIndex();
        }
        return -1;
    }

    // Restituisce il lato da cui arriva lo tsunami attivo.
    public String getActiveTsunamiDirection()
    {
        if (activeEvent instanceof Tsunami)
        {
            Tsunami tsunami = (Tsunami) activeEvent;
            return tsunami.getDirection();
        }

        return null;
    }

    // Restituisce il numero di righe o colonne colpite dallo tsunami attivo.
    public int getActiveTsunamiAdvancementLength()
    {
        if (activeEvent instanceof Tsunami)
        {
            Tsunami tsunami = (Tsunami) activeEvent;
            return tsunami.getAdvancementLength();
        }

        return 0;
    }

    // Restituisce la riga del bersaglio del missile attivo, oppure -1.
    public int getActiveMissileTargetRow()
    {
        if (activeEvent instanceof MissileAttack)
        {
            MissileAttack missileAttack = (MissileAttack) activeEvent;

            return missileAttack.getTargetRow();
        }

        return -1;
    }

    // Restituisce la colonna del bersaglio del missile attivo, oppure -1.
    public int getActiveMissileTargetColumn()
    {
        if (activeEvent instanceof MissileAttack)
        {
            MissileAttack missileAttack = (MissileAttack) activeEvent;

            return missileAttack.getTargetColumn();
        }

        return -1;
    }

    // Indica se il missile dell'evento attivo è stato intercettato.
    public boolean isActiveMissileIntercepted()
    {
        if (activeEvent instanceof MissileAttack)
        {
            MissileAttack missileAttack = (MissileAttack) activeEvent;

            return missileAttack.isIntercepted();
        }

        return false;
    }

    // Restituisce il tick in cui è stata cambiata l'ultima policy.
    public int getLastPolicyChangeTick()
    {
        return lastPolicyChangeTick;
    }

    // L'evento ordinario ha la precedenza per le animazioni; lo sciopero resta consultabile a parte.
    public EventType getActiveEventType()
    {
        if (activeEvent != null) return activeEvent.getType();
        return activeStrike != null ? EventType.STRIKE : null;
    }

    // Indica se il gestore della bancarotta ha decretato la fine della partita.
    public boolean isGameOver()
    {
        return bankruptcyManager.isBankrupt();
    }

    // Restituisce il numero di tick trascorsi in condizioni economiche critiche.
    public int getCriticalTicks()
    {
        return bankruptcyManager.getCriticalTicks();
    }

    // Ripristina il conteggio dei tick in condizioni economiche critiche.
    public void restoreBankruptcyState(int criticalTicks)
    {
        bankruptcyManager.restoreCriticalTicks(criticalTicks);
    }

    // Restituisce il numero di attività criminali rimosse durante il tick.
    public int getRemovedCriminalActivities()
    {
        return removedCriminalActivities;
    }

    // Restituisce il numero di gruppi terroristici rimossi durante il tick.
    public int getRemovedTerroristicGroups()
    {
        return removedTerroristicGroups;
    }

    // Restituisce il numero di gruppi terroristici rimossi dalle basi militari durante il tick.
    public int getRemovedTerroristicGroupsByMilitary()
    {
        return crimeManager.getRemovedTerroristicGroupsByMilitary();
    }

    // Indica se è comparso un nuovo gruppo terroristico durante il tick.
    public boolean wasTerroristicGroupCreated()
    {
        return terroristicGroupCreated;
    }

}
