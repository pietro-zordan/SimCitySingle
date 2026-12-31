package progress;

import controller.Controller;
import model.AchievementManager;
import model.City;
import model.Construction;
import model.ConstructionType;
import model.Grid;
import model.FreemasonryChoice;
import model.MailMessage;
import model.ReconstructionEntry;
import model.Simulation;
import policies.Policy;
import policies.PolicyFactory;
import policies.PolicyType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* Rappresenta lo stato complessivo di una partita salvata,
comprendendo tick, budget, policy e costruzioni. */
public class Progress
{
    private int currentTick;
    private double gameSeconds;
    private double firstKickoff;
    private double friendlyStart;
    private int friendlies;
    private int skippedRound;
    private int refundedRound;
    private int paidMatchRound;
    private int stadiumGeneration;
    private Long season;
    private model.FootballBet ticket;
    private int lastPolicyChangeTick;
    private PolicyType policyType;
    private int budget;
    // Dimensioni della griglia salvata. Nei vecchi salvataggi Gson usa zero.
    private int gridRows;
    private int gridColumns;
    // I vecchi salvataggi senza questo campo mantengono le strade avanzate.
    private boolean congestionDisabled;
    // Nei vecchi salvataggi il campo manca e Gson usa zero.
    private int criticalTicks;
    private Events.EventState eventState;
    private Events.EventState concurrentStrikeState;
    private City.HappinessState happinessState;
    private model.TerrorManager.State terrorState;
    private model.PortTrade.State trade;
    // Se il campo manca nei vecchi salvataggi, il mostro resta attivo.
    private boolean seaMonsterDisabled;
    private Integer lastSeaMonsterTick;
    private List<model.EnergyManager.PlantState> energyState;
    private model.EnergyManager.ExpansionRequest expansionRequest;
    // Le vecchie partite prive del campo restano in attesa della scelta.
    private FreemasonryChoice freemasonryChoice;
    // Nei vecchi salvataggi il valore predefinito 0 non blocca i tick successivi.
    private int masonicLodgeRemovedTick;
    // Nei vecchi salvataggi il campo manca: la casella sarà vuota.
    private List<MailMessage> mailboxMessages;
    // Campi dei salvataggi precedenti, che conservavano solo il totale usato.
    private boolean demolitionStatePresent;
    private int usedRemovals;
    private List<Integer> demolitionTicks;
    private boolean tsunamiInsuranceActive;

    // Stato dei prestiti. bankStatePresent mantiene compatibili i vecchi salvataggi.
    private boolean bankStatePresent;
    private int lastLoanTick;
    private boolean loanActive;
    private int loanAmount;
    private int loanStartTick;
    private int remainingDebt;

    // Stato della difesa missilistica. Il flag mantiene compatibili i vecchi salvataggi.
    private boolean missileDefenseStatePresent;
    private boolean missileDefensePurchased;
    private int missileDefenseHitsRemaining;

    private List<ConstructionProgress> constructions;
    private List<ConstructionProgress>
            pendingTsunamiReconstructions;
    private String tsunamiReconstructionDirection;

    // Crea i dati di salvataggio con l'assicurazione inizialmente disattivata.
    public Progress(int currentTick, int lastPolicyChangeTick,
            int budget, PolicyType policyType, List<ConstructionProgress> constructions)
    {
        this(currentTick, lastPolicyChangeTick, budget, policyType, constructions, false);
    }

    // Crea i dati di salvataggio includendo lo stato dell'assicurazione.
    public Progress(int currentTick, int lastPolicyChangeTick,
            int budget, PolicyType policyType, List<ConstructionProgress> constructions, boolean tsunamiInsuranceActive)
    {
        this(currentTick, lastPolicyChangeTick, budget, policyType, constructions, tsunamiInsuranceActive, null, null);
    }

    // Memorizza lo stato della partita, delle costruzioni e della ricostruzione assicurativa.
    public Progress(int currentTick, int lastPolicyChangeTick,
            int budget, PolicyType policyType, List<ConstructionProgress> constructions, boolean tsunamiInsuranceActive,
            List<ConstructionProgress> pendingTsunamiReconstructions, String tsunamiReconstructionDirection)
    {
        this.currentTick = currentTick;
        this.lastPolicyChangeTick = lastPolicyChangeTick;
        this.budget = budget;
        this.policyType = policyType;
        this.constructions = constructions;
        // I Progress creati manualmente mantengono il formato storico 20x20.
        this.gridRows = 20;
        this.gridColumns = 20;
        this.tsunamiInsuranceActive = tsunamiInsuranceActive;
        this.pendingTsunamiReconstructions = pendingTsunamiReconstructions;
        this.tsunamiReconstructionDirection = tsunamiReconstructionDirection;
    }

    /* Crea lo stato di salvataggio della partita
   raccogliendo i dati della simulazione e della griglia. */
    public static Progress fromGame(Grid grid, City city, Simulation simulation)
    {
        List<ConstructionProgress> savedConstructions = new ArrayList<>();

        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                Construction construction = grid.getCell(row, column).getConstruction();

                if (construction instanceof model.Stadium stadium && !stadium.isCenter(row, column)) continue;
                if (construction instanceof model.Road road && !road.isAnchor(row, column)) continue;
                if (construction != null && construction.getType() != ConstructionType.GRASS)
                {
                    ConstructionProgress constructionProgress = ConstructionProgress.fromConstruction(construction,
                            row, column);

                    savedConstructions.add(constructionProgress);
                }
            }
        }

        List<ConstructionProgress>
                savedPendingReconstructions = new ArrayList<>();

        List<ReconstructionEntry>
                pendingReconstructions = simulation.getPendingTsunamiReconstructions();

        if (pendingReconstructions != null)
        {
            for (ReconstructionEntry entry : pendingReconstructions)
            {
                savedPendingReconstructions.add(ConstructionProgress.fromConstruction(entry.construction(),
                        entry.row(), entry.column()));
            }
        }

        Progress progress = new Progress(simulation.getCurrentTick(),
                simulation.getLastPolicyChangeTick(), city.getBudget(),
                city.getCurrentPolicy().getType(), savedConstructions, simulation.isTsunamiInsuranceActive(),
                savedPendingReconstructions, simulation.getTsunamiReconstructionDirection());

        progress.gridRows = grid.getNumberOfRows();
        progress.gridColumns = grid.getNumberOfColumns();
        progress.congestionDisabled = !grid.trafficEnabled();

        progress.bankStatePresent = true;
        progress.lastLoanTick = simulation.getLastLoanTick();
        progress.loanActive = simulation.isLoanActive();
        progress.loanAmount = simulation.getLoanAmount();
        progress.loanStartTick = simulation.getLoanStartTick();
        progress.remainingDebt = simulation.getRemainingDebt();

        progress.missileDefenseStatePresent = true;
        progress.missileDefensePurchased = simulation.isMissileDefensePurchased();
        progress.missileDefenseHitsRemaining = simulation.getMissileDefenseHitsRemaining();

        progress.freemasonryChoice = simulation.getFreemasonryChoice();
        progress.masonicLodgeRemovedTick = simulation.getMasonicLodgeRemovedTick();

        // Salva anche l'indicazione delle lettere già aperte.
        progress.mailboxMessages = simulation.getMailbox().getMessages();

        progress.demolitionTicks = simulation.getDemolitionTicks();

        progress.criticalTicks = simulation.getCriticalTicks();
        progress.eventState = simulation.saveEventState();
        progress.concurrentStrikeState = simulation.saveConcurrentStrikeState();
        progress.happinessState = city.saveHappinessState();
        progress.terrorState = simulation.saveTerrorState();
        progress.trade = simulation.saveTrade();
        progress.seaMonsterDisabled = simulation.isSeaMonsterDisabled();
        progress.lastSeaMonsterTick = simulation.getLastSeaMonsterTick();
        progress.energyState = grid.saveEnergyState();
        progress.expansionRequest = grid.saveExpansionRequest();

        return progress;
    }

    public void saveCalendar(model.MatchCalendar calendar)
    {
        gameSeconds = calendar.seconds();
        season = calendar.season();
        ticket = calendar.ticket();
        firstKickoff = calendar.firstKickoff();
        friendlyStart = calendar.friendlyStart();
        friendlies = calendar.friendlies();
        skippedRound = calendar.skippedRound();
        refundedRound = calendar.refundedRound();
        paidMatchRound = calendar.paidMatchRound();
        stadiumGeneration = calendar.stadiumGeneration();
    }

    // Restituisce il tick della partita salvata.
    public int getCurrentTick()
    {
        return currentTick;
    }

    // Restituisce il tick dell'ultimo cambio di politica.
    public int getLastPolicyChangeTick()
    {
        return lastPolicyChangeTick;
    }

    // Restituisce il bilancio salvato.
    public int getBudget()
    {
        return budget;
    }

    // Restituisce il numero di tick trascorsi in condizioni economiche critiche.
    public int getCriticalTicks()
    {
        return criticalTicks;
    }

    // Restituisce la scelta relativa alla loggia, usando PENDING se assente nel salvataggio.
    public FreemasonryChoice getFreemasonryChoice()
    {
        return freemasonryChoice == null ? FreemasonryChoice.PENDING : freemasonryChoice;
    }

    // Restituisce il tipo di politica attiva nel salvataggio.
    public PolicyType getPolicyType()
    {
        return policyType;
    }

    // Restituisce i dati delle costruzioni salvate.
    public List<ConstructionProgress> getConstructions()
    {
        return constructions;
    }

    // Indica se l'assicurazione contro lo tsunami era attiva.
    public boolean isTsunamiInsuranceActive()
    {
        return tsunamiInsuranceActive;
    }

    public List<ConstructionProgress>
    getPendingTsunamiReconstructions()
    {
        return pendingTsunamiReconstructions;
    }

    // Restituisce la direzione dello tsunami associato alla ricostruzione salvata.
    public String getTsunamiReconstructionDirection()
    {
        return tsunamiReconstructionDirection;
    }

    /* Ricostruisce la griglia utilizzando le costruzioni salvate
   e ripristina le connessioni stradali ed elettriche. */
    public Grid restoreGrid()
    {
        if (constructions == null)
        {
            throw new IllegalStateException("The saved construction list cannot be null");
        }

        Grid restoredGrid;

        // Compatibilità con i vecchi salvataggi, che non contenevano
        // ancora le dimensioni della griglia.
        if (gridRows == 0 && gridColumns == 0)
        {
            restoredGrid = new Grid();
        }
        else
        {
            if (gridRows == 0 || gridColumns == 0)
            {
                throw new IllegalStateException("Invalid saved grid size");
            }

            restoredGrid = new Grid(gridRows, gridColumns);
        }

        for (ConstructionProgress constructionProgress : constructions)
        {
            // I vecchi salvataggi possono ancora contenere erba: viene ignorata perché la generazione è disattivata.
            if (constructionProgress.getType() == ConstructionType.GRASS)
            {
                continue;
            }

            Construction construction = constructionProgress.toConstruction();

            restoredGrid.restoreConstruction(construction,
                    constructionProgress.getRow(), constructionProgress.getColumn());
        }

        // Anche una città riempita mentre la crescita era sospesa deve poter ripartire.
        if (pendingTsunamiReconstructions == null || pendingTsunamiReconstructions.isEmpty())
            restoredGrid.expandIfNeeded();
        restoredGrid.rebuildConnectionsAfterLoad();
        restoredGrid.restoreEnergyState(energyState);
        restoredGrid.restoreExpansionRequest(expansionRequest);
        if (congestionDisabled) restoredGrid.setTrafficEnabled(false);

        return restoredGrid;
    }

    // Ricrea la policy che era attiva al momento del salvataggio.
    public Policy restorePolicy()
    {
        return PolicyFactory.create(policyType);
    }

    /* Ricostruisce il controller completo collegando la griglia,
   la policy, il budget e i tick precedentemente salvati. */
    public Controller restoreController()
    {
        return restoreController(new AchievementManager());
    }

    /* Variante usata dall'applicazione per mantenere gli stessi
       achievement anche quando viene caricata un'altra partita. */
    public Controller restoreController(AchievementManager achievementManager)
    {
        Grid restoredGrid = restoreGrid();
        Policy restoredPolicy = restorePolicy();

        Controller controller = new Controller(restoredGrid,
                restoredPolicy, budget, currentTick, lastPolicyChangeTick, tsunamiInsuranceActive, achievementManager);

        controller.matchCalendar().restore(gameSeconds, firstKickoff, friendlyStart, friendlies, skippedRound);
        controller.matchCalendar().restoreSeason(season, ticket, refundedRound);
        controller.matchCalendar().restorePaidMatchRound(paidMatchRound);
        controller.matchCalendar().restoreStadiumGeneration(stadiumGeneration);
        controller.restoreBankruptcyState(criticalTicks);
        controller.restoreTrade(trade);
        controller.setSeaMonsterDisabled(seaMonsterDisabled);
        controller.restoreLastSeaMonsterTick(lastSeaMonsterTick);
        controller.restoreHappinessAndTerrorState(happinessState, terrorState);

        if (demolitionTicks != null)
        {
            controller.restoreRemovalState(demolitionTicks);
        }
        else if (demolitionStatePresent && usedRemovals > 0)
        {
            // Il vecchio formato non conosce il tick di ciascuna demolizione.
            // Conserva la quota usata facendo ripartire i 10 tick dal caricamento.
            controller.restoreRemovalState(Collections.nCopies(Math.min(usedRemovals,
                    restoredGrid.getNumberOfPoweredCC()), currentTick));
        }

        if (bankStatePresent)
        {
            controller.restoreBankState(lastLoanTick, loanActive, loanAmount, loanStartTick, remainingDebt);
        }

        if (missileDefenseStatePresent)
        {
            controller.restoreMissileDefenseState(missileDefensePurchased, missileDefenseHitsRemaining);
        }

        if (pendingTsunamiReconstructions != null && !pendingTsunamiReconstructions.isEmpty())
        {
            List<ReconstructionEntry> entries = new ArrayList<>();

            for (ConstructionProgress savedEntry : pendingTsunamiReconstructions)
            {
                entries.add(new ReconstructionEntry(savedEntry.toConstruction(),
                        savedEntry.getRow(), savedEntry.getColumn()));
            }

            controller.restoreTsunamiReconstruction(entries, tsunamiReconstructionDirection);
        }

        controller.restoreEventState(eventState);
        controller.restoreEventState(concurrentStrikeState);

        controller.restoreMasonicLodgeRemovedTick(masonicLodgeRemovedTick);
        controller.restoreFreemasonryChoice(getFreemasonryChoice());

        // Un elenco nullo mantiene compatibili le partite precedenti.
        controller.restoreMailbox(mailboxMessages);

        controller.syncMatchTraffic();
        return controller;
    }

}
