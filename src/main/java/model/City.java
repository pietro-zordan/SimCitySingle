package model;

import policies.Policy;

/* Gestisce le statistiche, il budget e la policy della città.
   Calcola i valori globali usando le costruzioni presenti nella griglia. */
public class City
{
    private static final int INITIAL_BUDGET = 2500;
    private static final int HAPPINESS_RECOVERY_PER_TICK = 100;
    private Policy currentPolicy;

    private int population;
    private int pollution;
    private int economy;
    private int budget;
    private long baseHappiness;
    private int unemployed;
    private int vacantJobs;
    private int maintenance;
    private int temporaryHappinessPenalty;
    private boolean happinessPenaltyAppliedSinceLastTick;

    private final Grid grid;

    // Crea una nuova città con il budget iniziale prestabilito.
    public City(Grid grid, Policy initialPolicy)
    {
        this(grid, initialPolicy, INITIAL_BUDGET);
    }

    // Crea una città usando il budget recuperato da un salvataggio.
    public City(Grid grid, Policy initialPolicy, int initialBudget)
    {
        if (grid == null)
        {
            throw new IllegalArgumentException("The grid cannot be null");
        }

        if (initialPolicy == null)
        {
            throw new IllegalArgumentException("The initial policy cannot be null");
        }

        this.grid = grid;
        this.currentPolicy = initialPolicy;
        this.budget = initialBudget;

        recalculateStatistics();
    }

    /* Aggiorna le costruzioni, ricalcola le statistiche
       e aggiunge al budget la produzione economica del tick. */
    public void updateOfOneTick()
    {
        Grid.Workforce workforce = grid.updateAndAssignWorkforce();
        recoverTemporaryHappiness();
        recalculateStatistics(workforce);
        adjustBudget((long) economy - maintenance);
    }

    /* Ricalcola le statistiche usando tutte le costruzioni presenti.
       Applica poi gli effetti della policy e calcola i disoccupati. */
    private void recalculateStatistics()
    {
        recalculateStatistics(grid.assignWorkforce());
    }

    private void recalculateStatistics(Grid.Workforce workforce)
    {
        population = workforce.population();
        unemployed = workforce.unemployed();
        vacantJobs = workforce.vacantJobs();
        Traffic traffic = grid.trafficForStatistics();
        pollution = traffic.pollution();
        economy = 0;
        baseHappiness = 0;
        maintenance = 0;

        for (Construction construction : workforce.buildings())
        {
            pollution += construction.getPollutionImpact();
            // Una centrale sospesa non deve lasciare entrate commerciali fantasma.
            if (!(construction instanceof EconomicBuilding) || construction.isPowered())
            {
                int income = construction.getMoneyProduction();
                if (construction instanceof EconomicBuilding)
                    income = Math.round(income * (100 - traffic.impact(construction).loss()) / 100f);
                economy += income;
            }
            baseHappiness += construction.getHappinessImpact();
            if (construction instanceof Residential home)
                baseHappiness -= traffic.impact(home).unhappiness();
            maintenance += construction.getMaintenanceCost();
        }

        maintenance += administrativeCost(population);
        pollution = currentPolicy.modifyPollution(pollution);
        economy = currentPolicy.modifyEconomy(economy);
    }

    // Restituisce il numero di cittadini senza un posto di lavoro.
    public int getGlobalUnemployed()
    {
        return unemployed;
    }

    // Posti ancora liberi negli edifici economici alimentati.
    public int getGlobalVacantJobs()
    {
        return vacantJobs;
    }

    // Calcola il costo di una costruzione usando la policy attiva.
    public int calculatePlacementCost(Construction construction)
    {
        return currentPolicy.calculatePlacementCost(construction);
    }

    // Sostituisce la policy attiva se quella ricevuta non è null.
    public void setPolicy(Policy newPolicy)
    {
        if (newPolicy != null )
        {
            currentPolicy = newPolicy;
        }
    }

    // Gli importi delle vincite possono superare un int. Il saldo deve restare salvabile.
    private void adjustBudget(long amount)
    {
        budget = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, budget + amount));
    }

    void credit(long amount)
    {
        if (amount < 0) throw new IllegalArgumentException("Invalid credit");
        adjustBudget(amount);
    }

    // Modifica il budget impedendo che diventi negativo.
    public void updateBudget(int amount)
    {
        if (amount < 0 && (long) budget + amount < 0)
        {
            throw new IllegalArgumentException("Budget is insufficient");
        }

        adjustBudget(amount);
    }

    // Applica variazioni di budget che possono portare il saldo sotto zero.
    // Usato dagli effetti di gioco che devono poter generare debito.
    public void updateBudgetAllowNegative(int amount)
    {
        adjustBudget(amount);
    }

    // Restituisce la policy attualmente applicata alla città.
    public Policy getCurrentPolicy()
    {
        return currentPolicy;
    }

    // Restituisce la popolazione totale.
    public int getGlobalPopulation()
    {
        return population;
    }

    // Restituisce l'inquinamento totale dopo l'applicazione della policy.
    public int getGlobalPollution()
    {
        return pollution;
    }

    // Restituisce l'economia totale dopo l'applicazione della policy.
    public int getGlobalEconomy()
    {
        return economy;
    }

    // Restituisce la felicità totale della città.
    public int getGlobalHappiness()
    {
        long total = baseHappiness - temporaryHappinessPenalty;
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, total));
    }

    // Applica una penalità temporanea alla felicità che sopravvive ai ricalcoli delle statistiche.
    public void decreaseGlobalHappiness(int amount)
    {
        if (amount <= 0)
        {
            return;
        }

        temporaryHappinessPenalty = (int) Math.min(Integer.MAX_VALUE, (long) temporaryHappinessPenalty + amount);
        happinessPenaltyAppliedSinceLastTick = true;
    }

    public record HappinessState(int penalty, boolean appliedSinceLastTick) { }

    public HappinessState saveHappinessState()
    {
        return new HappinessState(temporaryHappinessPenalty, happinessPenaltyAppliedSinceLastTick);
    }

    public void restoreHappinessState(HappinessState state)
    {
        if (state == null) return;
        temporaryHappinessPenalty = Math.max(0, state.penalty());
        happinessPenaltyAppliedSinceLastTick = state.appliedSinceLastTick();
        refreshStatistics();
    }

    // Recupera gradualmente la felicità quando nell'ultimo tick non è stata applicata una nuova penalità.
    private void recoverTemporaryHappiness()
    {
        if (happinessPenaltyAppliedSinceLastTick)
        {
            happinessPenaltyAppliedSinceLastTick = false;
            return;
        }

        temporaryHappinessPenalty = Math.max(0, temporaryHappinessPenalty - HAPPINESS_RECOVERY_PER_TICK);
    }

    // Restituisce il budget disponibile.
    public int getBudget()
    {
        return budget;
    }

    /* Controlla popolazione e budget, crea la costruzione richiesta
       e delega alla griglia la verifica della posizione. */
    public void placeConstruction(Construction construction, int row, int column)
    {
        if (construction == null)
        {
            throw new IllegalArgumentException("Construction cannot be null");
        }

        int cost = calculatePlacementCost(construction);

        // Una strada più grande riutilizza il tracciato e il valore del tratto esistente.
        if (construction instanceof Road target && grid.isInside(row, column)
                && grid.getCell(row, column).getConstruction() instanceof Road existing)
        {
            cost -= calculatePlacementCost(existing);
            if ((long) budget + cost < 0)
                throw new IllegalStateException("Budget insufficiente per ampliare la strada.");
            grid.upgradeRoad(existing, target, row, column);
            updateBudget(cost);
            recalculateStatistics();
            return;
        }

        if (!grid.canSupportConstruction(construction))
        {
            if (construction instanceof NuclearPlant)
            {
                throw new IllegalStateException("La capacità della rete è già sufficiente: non serve un'altra centrale nucleare.");
            }
            grid.requestEnergyExpansion(construction);
            throw new IllegalStateException("You need to expand the grid capacity before placing more constructions");
        }

        if (!construction.isPlacementAllowed(pollution, unemployed))
        {
            throw new IllegalStateException(construction.getPlacementErrorMessage(pollution, unemployed));
        }

        if (budget + cost < 0)
        {
            throw new IllegalStateException(
                    "Insufficient budget: this construction costs "
                            + (-cost)
                            + " but only "
                            + budget
                            + " is available"
            );
        }

        grid.placeConstruction(construction, row, column);

        updateBudget(cost);
        recalculateStatistics();
    }


    // Forza il ricalcolo delle statistiche dopo una modifica esterna alla griglia.
    public void refreshStatistics()
    {
        recalculateStatistics();
    }

    // Somma in centesimi i soli abitanti di ogni scaglione e arrotonda una volta, in euro.
    static int administrativeCost(int population)
    {
        int first = Math.min(1000, Math.max(0, population - 500));
        int second = Math.min(1500, Math.max(0, population - 1500));
        int last = Math.max(0, population - 3000);
        return (int) ((25L * first + 50L * second + 80L * last + 50) / 100);
    }

    public int getAdministrativeCost() { return administrativeCost(population); }

    // Costi ordinari complessivi, inclusi quelli amministrativi.
    public int getMaintenance()
    {
        return maintenance;
    }

    // Restituisce l'energia elettrica realmente consumata dalle costruzioni alimentate.
    public int getEnergyConsumed()
    {
        return grid.getEnergyConsumed();
    }

    // Restituisce il consumo energetico totale richiesto da tutte le costruzioni,
    // comprese quelle attualmente non alimentate.
    public int getTotalEnergyDemand()
    {
        return grid.getTotalEnergyDemand();
    }

    // Restituisce la potenza totale attualmente disponibile dalle centrali attive.
    public int getEnergyAvailable()
    {
        return grid.getEnergyAvailable();
    }


}
