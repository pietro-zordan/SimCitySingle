package model;

/* Rappresenta un edificio commerciale.
   Produce denaro, offre posti di lavoro e richiede energia. */
public class Commercial extends EconomicBuilding
{
    private static final int HAPPINESS_INCREASE = 150;
    private static final double MAX_ECONOMY_GROWTH_RATE = 3.0;
    private static final int POLLUTION_GENERATED = 150;
    private static final int POWER_CONSUMPTION = 200;
    private static final int PLACEMENT_PRICE = -300;
    private static final int MAX_MONEY_PRODUCTION = 300;
    private static final double BASE_MONEY_PRODUCTION = 50;
    private static final int NUM_EMPLOYEE = 30;
    private static final int MAINTENANCE_COST = 30;

    public static final int TICKS_PER_UNIT = 2;
    // A organico pieno serve il lavoro di 30 addetti per due tick.
    private static final int WORK_PER_UNIT = NUM_EMPLOYEE * TICKS_PER_UNIT;
    private int productionWork;
    private boolean onStrike;
    private final Product product;

    // Il sorteggio avviene una volta sola per negozio.
    public Commercial()
    {
        this(Product.random());
    }

    public Commercial(Product product)
    {
        super(POWER_CONSUMPTION, PLACEMENT_PRICE, NUM_EMPLOYEE);
        this.product = java.util.Objects.requireNonNull(product);
    }

    public Product getProduct() { return product; }

    public boolean isOnStrike() { return onStrike; }

    // Gli addetti restano assunti e la rete continua ad alimentare il negozio.
    public void setOnStrike(boolean active)
    {
        onStrike = active;
        invalidateTraffic();
        refreshProduction();
    }

    @Override
    protected boolean canProduce()
    {
        return !onStrike && super.canProduce();
    }

    // Lo sciopero e il blackout conservano il lavoro già svolto.
    boolean produceUnit()
    {
        if (!canProduce()) return false;
        productionWork += getWorkers();
        if (productionWork < WORK_PER_UNIT) return false;
        productionWork -= WORK_PER_UNIT;
        return true;
    }

    public int getProductionTicks() { return productionWork / NUM_EMPLOYEE; }
    public int getPartialWork() { return productionWork % NUM_EMPLOYEE; }

    public void restoreProductionTicks(int ticks)
    {
        restoreProductionWork(ticks, 0);
    }

    public void restoreProductionWork(int ticks, int partialWork)
    {
        productionWork = Math.max(0, Math.min(ticks, TICKS_PER_UNIT - 1)) * NUM_EMPLOYEE
                + Math.max(0, Math.min(partialWork, NUM_EMPLOYEE - 1));
    }

    // Restituisce l'inquinamento prodotto se l'edificio è alimentato.
    @Override
    public int getPollutionImpact()
    {
        if (canProduce())
        {
            return withStaff(POLLUTION_GENERATED);
        }

        return 0;
    }

    // Restituisce l'aumento della felicità se l'edificio è alimentato.
    @Override
    public int getHappinessImpact()
    {
        if (isPowered())
        {
            return withStaff(HAPPINESS_INCREASE);
        }

        return 0;
    }

    // Restituisce il massimo tasso di crescita economica raggiungibile.
    @Override
    public double getMaxEconomyGrowthRate()
    {
        return MAX_ECONOMY_GROWTH_RATE;
    }

    // Restituisce la produzione economica di base dell'edificio.
    @Override
    protected double getBaseMoneyProduction()
    {
        return BASE_MONEY_PRODUCTION;
    }

    // Restituisce la produzione economica massima raggiungibile.
    @Override
    protected int getMaxMoneyProduction()
    {
        return MAX_MONEY_PRODUCTION;
    }

    // Restituisce il tipo corrispondente all'edificio commerciale.
    @Override
    public ConstructionType getType()
    {
        return ConstructionType.COMMERCIAL;
    }

    // Restituisce il costo di manutenzione della costruzione commerciale.
    @Override
    public int getMaintenanceCost()
    {
        return MAINTENANCE_COST;
    }
}
