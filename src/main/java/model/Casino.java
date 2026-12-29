package model;

// Gli incassi richiedono corrente. La manutenzione resta dovuta anche durante un blackout.
public final class Casino extends Construction
{
    public static final int MIN = 500, MAX = 2000;
    public static final int MAINTENANCE = 500;
    public static final int VIP_REVENUE = 2000;

    public Casino() { super(MIN, 300, -250_000); }

    @Override public ConstructionType getType() { return ConstructionType.CASINO; }
    @Override public int getUnlockTick() { return 850; }
    @Override public int getMoneyProduction() { return isPowered() ? Math.max(MIN, moneyProduction) : 0; }
    // Una sola estrazione per tick, indipendente da ridisegni e ricalcoli delle statistiche.
    @Override public void updateOfOneTick()
    {
        if (isPowered()) moneyProduction = java.util.concurrent.ThreadLocalRandom.current().nextInt(MIN, MAX + 1);
    }

    @Override public int getMaintenanceCost() { return MAINTENANCE; }
}
