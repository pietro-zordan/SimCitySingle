package model;

// Gli incassi richiedono corrente. La manutenzione resta dovuta anche durante un blackout.
public final class Casino extends Construction
{
    public static final int REVENUE = 1200;
    public static final int MAINTENANCE = 500;

    public Casino() { super(REVENUE, 300, -250_000); }

    @Override public ConstructionType getType() { return ConstructionType.CASINO; }
    @Override public int getUnlockTick() { return 850; }
    @Override public int getMoneyProduction() { return isPowered() ? REVENUE : 0; }
    @Override public int getMaintenanceCost() { return MAINTENANCE; }
}
