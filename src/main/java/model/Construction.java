package model;

/* Rappresenta la base comune di tutte le costruzioni.
   Gestisce produzione, consumi e collegamenti a strada e centrale elettrica. */
public abstract class Construction {

    private transient Grid grid;
    private boolean roadConnected;
    private boolean tsunamiInsured;
    private PowerPlant connectedPowerPlant;
    protected int moneyProduction;
    private final int powerConsumption;
    private final int placementPrice;


    // Inizializza le caratteristiche comuni della costruzione.
    public Construction(int moneyProduction, int powerConsumption, int placementPrice)
    {
        this.moneyProduction=moneyProduction;
        this.powerConsumption=powerConsumption;
        this.placementPrice=placementPrice;

    }

    /*Verifica dello stato della connessione della centrale elettrica
    passata come parametro*/
    // Indica se alla costruzione è associata una centrale elettrica.
    public boolean isPowerPlantConnected()
    {
        return connectedPowerPlant!=null;
    }


    //restituisce la centrale elettrica a cui è collegata la costruzione
    public PowerPlant getConnectedPowerPlant()
    {
        return connectedPowerPlant;
    }


    //effettua il collegamento alla centrale passata come parametro
    public void connectToPowerPlant(PowerPlant powerPlant)
    {
        if (powerPlant == null)
        {
            throw new IllegalArgumentException("Power plant cannot be null");
        }

        connectedPowerPlant=powerPlant;
        invalidateTraffic();
    }

    //scollega la costruzione dalla centrale elettrica a cui è collegato
    public void disconnectFromPowerPlant()
    {
        connectedPowerPlant = null;
        invalidateTraffic();
    }

    // Restituisce la quantità di energia consumata dalla costruzione.
    public int getPowerConsumption()
    {
        return powerConsumption;
    }

    // Verifica se la costruzione necessita di energia elettrica.
    public boolean requiresPower()
    {
        return powerConsumption > 0;
    }

    /* Restituisce l'impatto della costruzione sull'inquinamento.
       Le sottoclassi possono ridefinire questo valore. */
    public int getPollutionImpact()
    {
        return 0;
    }

    /* Restituisce l'impatto della costruzione sulla felicità.
       Le sottoclassi possono ridefinire questo valore. */
    public int getHappinessImpact()
    {
        return 0;
    }

    // Restituisce il prezzo base necessario per piazzare la costruzione.
    public int getPlacementPrice()
    {
        return placementPrice;
    }

    // Restituisce il denaro prodotto dalla costruzione a ogni tick.
    public int getMoneyProduction()
    {
        return moneyProduction;
    }

    /* Restituisce la popolazione presente nella costruzione.
      Il valore viene ridefinito dalle costruzioni residenziali. */
    public int getPopulation()
    {
        return 0;
    }

    /* Aggiorna la costruzione di un tick.
      L'implementazione di base non esegue alcuna operazione. */
    public void updateOfOneTick()
    {
        return;
    }

    //comunica alla classe cell se bisogna rimuovere la costruzione
    public boolean mustBeRemoved()
    {
        return false;
    }

    /* Esegue le operazioni necessarie prima di rimuovere la costruzione.
       Restituisce il raggio di un eventuale effetto di distruzione: 0 significa nessun effetto. */
    public int prepareForRemoval()
    {
        grid = null;
        if (isPowerPlantConnected())
        {
            disconnectFromPowerPlant();
        }

        return 0;
    }

    // Registra se la costruzione è collegata a una strada
    public void setRoadConnected(boolean connectedState) {
        this.roadConnected = connectedState; // "this." toglie ogni ambiguità
    }

    // Verifica se la costruzione è collegata a una strada.
    public boolean isRoadConnected() {
        return roadConnected;
    }

    // Considera alimentata una costruzione che non richiede energia o che è collegata a una centrale attiva.
    public boolean isPowered()
    {
        if (!requiresPower())
        {
            return true;
        }

        return connectedPowerPlant != null && connectedPowerPlant.isActive();
    }

    /* Restituisce il numero di posti di lavoro offerti.
      Le sottoclassi economiche ridefiniscono questo valore. */
    public int getNumberOfEmployee(){
        return 0;
    }

    /* Restituisce il tasso di crescita della popolazione.
     Il valore viene ridefinito dalle costruzioni residenziali. */
    public int getPopulationGrowthRate()
    {
        return 0;
    }


    /* Restituisce il tasso di diminuzione della popolazione.
      Il valore viene ridefinito dalle costruzioni residenziali. */
    public int getPopulationDecreaseRate()
    {
        return 0;
    }

    /* Restituisce il tasso di crescita economica.
      Il valore viene ridefinito dalle costruzioni economiche. */
    public double getEconomyGrowthRate()
    {
        return 0;
    }

    // Restituisce il tipo della costruzione
    public abstract ConstructionType getType();

    /* Ripristina gli attributi comuni della costruzione.
   Le sottoclassi ripristinano anche i propri attributi specifici. */
    public void restoreState(int population, int populationGrowthRate,
            int populationDecreaseRate, double economyGrowthRate, int moneyProduction)
    {
        this.moneyProduction = moneyProduction;
    }

    // Conserva la griglia per aggiornare i flussi anche fra due tick.
    public void initializeAfterPlacement(Grid grid, int row, int column)
    {
        this.grid = grid;
    }

    protected void invalidateTraffic()
    {
        if (grid != null) grid.invalidateTraffic();
    }

    //stabilisce se una costruzione può venir rimossa
    public boolean canBeRemoved()
    {
        return true;
    }

    // Restituisce il costo di manutenzione predefinito, ridefinibile dalle sottoclassi.
    public int getMaintenanceCost()
    {
        return 0;
    }

    // Indica se il piazzamento è consentito in base alle statistiche della città; di default non impone vincoli aggiuntivi.
    public boolean isPlacementAllowed(int pollution, int unempolyed)
    {
        return true;
    }

    // Restituisce il messaggio predefinito per un piazzamento non consentito.
    public String getPlacementErrorMessage(int pollution, int unemployed)
    {
        return "Construction cannot be placed";
    }

    // Restituisce il tick di sblocco predefinito della costruzione.
    public int getUnlockTick()
    {
        return 0;
    }

    // Indica se la costruzione è coperta dall'assicurazione contro lo tsunami.
    public boolean isTsunamiInsured()
    {
        return tsunamiInsured;
    }

    // Aggiorna lo stato della copertura assicurativa contro lo tsunami.
    public void setTsunamiInsured(boolean tsunamiInsured)
    {
        this.tsunamiInsured = tsunamiInsured;
    }

}
