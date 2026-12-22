package model;

public class CriminalActivity extends Construction
{
    private static final int MIN_LIFETIME = 3;

    private int creationTick;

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

    // Verifica se è trascorso il tempo minimo per la rimozione da parte della polizia.
    public boolean canBeRemovedByPolice(int currentTick)
    {
        return currentTick - creationTick >= MIN_LIFETIME;
    }

}
