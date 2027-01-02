package model;

public abstract class EconomicBuilding extends Construction
                                        implements EconomyBoostable
{
    private static final double INITIAL_ECONOMY_GROWTH_RATE = 1.0;
    private static final double ECONOMY_GROWTH_INCREMENT = 0.03;

    private double economyGrowthRate;
    private double economicBoost;
    private final int jobs;
    private int workers;

    /* Inizializza l'edificio con il tasso di crescita economica di base
       e senza alcun bonus economico temporaneo. */

    protected EconomicBuilding(int powerConsumption, int placementPrice, int jobs)
    {
        super(0, powerConsumption, placementPrice);
        if (jobs <= 0) throw new IllegalArgumentException("Jobs must be positive");
        this.jobs = jobs;
        workers = jobs; // Il piazzamento richiede organico pieno. La città lo ridistribuisce a ogni variazione.

        economyGrowthRate = INITIAL_ECONOMY_GROWTH_RATE;
        economicBoost=0;
    }

    @Override public int getNumberOfEmployee() { return jobs; }
    public int getWorkers() { return workers; }

    void assignWorkers(int count)
    {
        if (count < 0 || count > jobs) throw new IllegalArgumentException("Invalid worker count");
        if (workers == count) return;
        boolean reopening = workers == 0;
        workers = count;
        if (reopening || workers == 0) refreshProduction();
        invalidateTraffic();
    }

    protected boolean canProduce()
    {
        return workers > 0 && isPowered();
    }

    int withStaff(int amount)
    {
        return Math.round(amount * workers / (float) jobs);
    }

    // Il valore di base resta intatto anche dopo più ricalcoli o salvataggi nello stesso tick.
    public int getFullStaffIncome() { return moneyProduction; }

    @Override public int getMoneyProduction() { return withStaff(moneyProduction); }

    // Restituisce il tasso attuale di crescita economica.
    @Override
    public double getEconomyGrowthRate()
    {
        return economyGrowthRate;
    }



    /* Aggiorna la produzione di denaro in base all'alimentazione
   e aumenta gradualmente il tasso di crescita fino al limite massimo. */

    @Override
    public void updateOfOneTick()
    {
        if (canProduce())
        {
            refreshProduction();

            // Aumenta il tasso per il tick successivo.
            if (economyGrowthRate < getMaxEconomyGrowthRate())
            {
                economyGrowthRate += ECONOMY_GROWTH_INCREMENT;

                // Impedisce al growth rate di superare il massimo.
                economyGrowthRate = Math.min(economyGrowthRate, getMaxEconomyGrowthRate());
            }
        }
        else
        {
            // Senza personale, durante un blackout o uno sciopero la crescita si ferma.
            moneyProduction = 0;
        }
    }

    // Aggiorna le entrate senza far avanzare il tasso di crescita di un turno.
    public void refreshProduction()
    {
        if (canProduce())
        {
            int ordinaryProduction = Math.min((int) (getBaseMoneyProduction() * economyGrowthRate),
                    getMaxMoneyProduction());
            // Il tetto limita la crescita ordinaria, non il bonus temporaneo del boom.
            moneyProduction = (int) (ordinaryProduction * (1.0 + economicBoost));
        }
        else
        {
            moneyProduction = 0;
        }
    }

    // Applica il bonus economico temporaneo ricevuto da un evento.
    @Override
    public void applyEconomicBoost(double boost)
    {
        if (boost < 0)
        {
            throw new IllegalArgumentException("Economic boost cannot be negative");
        }

        economicBoost = boost;
    }

    // Rimuove il bonus economico temporaneo precedentemente applicato.
    @Override
    public void removeEconomicBoost()
    {
        if (economicBoost == 0) return;
        economicBoost = 0;
        refreshProduction();
    }


    // Imposta il tasso di crescita se il valore rispetta i limiti consentiti.
    public void setEconomyGrowthRate(double growthRate)
    {
        if (growthRate >= 0 && growthRate <= getMaxEconomyGrowthRate())
        {
            economyGrowthRate = growthRate;
        }
    }

    // Restituisce il massimo tasso di crescita previsto dalla sottoclasse.
    public abstract double getMaxEconomyGrowthRate();

    // Restituisce la produzione economica di base prevista dalla sottoclasse.
    protected abstract double getBaseMoneyProduction();

    // Restituisce la produzione economica massima prevista dalla sottoclasse.
    protected abstract int getMaxMoneyProduction();


    /* Ripristina la produzione di denaro e il tasso di crescita economica
    utilizzando i valori recuperati dal salvataggio. */
    @Override
    public void restoreState(int population, int populationGrowthRate,
            int populationDecreaseRate, double economyGrowthRate, int moneyProduction)
    {
        super.restoreState(population, populationGrowthRate,
                populationDecreaseRate, economyGrowthRate, moneyProduction);

        setEconomyGrowthRate(economyGrowthRate);
    }

    // Verifica se ci sono abbastanza disoccupati per consentire il piazzamento.
    @Override
    public boolean isPlacementAllowed(int pollution, int unemployed)
    {
        return unemployed >= getNumberOfEmployee();
    }

    // Restituisce il messaggio che spiega quanti lavoratori sono necessari per la costruzione.
    @Override
    public String getPlacementErrorMessage(int pollution, int unemployed)
    {
        return "Cannot build " + getType() + ": at least "
                + getNumberOfEmployee() + " unemployed citizens are required";
    }
}