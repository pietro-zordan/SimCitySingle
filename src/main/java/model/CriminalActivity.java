package model;

public class CriminalActivity extends Construction
{
    private static final int MIN_LIFETIME = 3;
    // Funzionalità temporaneamente sospesa; i dati dei vecchi salvataggi restano intatti.
    static final boolean DISGUISE_ENABLED = false;

    private int creationTick;
    private ConstructionType disguise;

    // Crea un'attività criminale con i relativi parametri.
    public CriminalActivity()
    {
        super(-300, 200, 0);
    }

    // Identifica la costruzione come attività criminale.
    @Override
    public ConstructionType getType()
    {
        return ConstructionType.CRIMINAL_ACTIVITY;
    }

    // Restituisce l'impatto dell'attività criminale sulla felicità.
    @Override
    public int getHappinessImpact()
    {
        return -400;
    }

    // Le attività di riciclaggio non producono denaro.
    @Override
    public int getMoneyProduction()
    {
        if (isDisguised())
        {
            return 0;
        }

        return super.getMoneyProduction();
    }

    // Memorizza il tick in cui è comparsa l'attività criminale.
    public void setCreationTick(int creationTick)
    {
        this.creationTick = creationTick;
    }

    // Restituisce il tick di comparsa dell'attività criminale.
    public int getCreationTick()
    {
        return creationTick;
    }

    // La polizia può individuare solo le attività senza copertura, dopo almeno tre tick.
    public boolean canBeRemovedByPolice(int currentTick)
    {
        return !isDisguised() && currentTick - creationTick >= MIN_LIFETIME;
    }

    // Camuffa l'attività criminale da edificio commerciale o industriale.
    public void disguiseAs(ConstructionType type)
    {
        if (type != ConstructionType.COMMERCIAL &&
                type != ConstructionType.INDUSTRIAL)
        {
            throw new IllegalArgumentException("Invalid disguise");
        }

        disguise = type;
    }

    public ConstructionType getDisguise()
    {
        return disguise;
    }

    public boolean isDisguised()
    {
        return DISGUISE_ENABLED && disguise != null;
    }

}
