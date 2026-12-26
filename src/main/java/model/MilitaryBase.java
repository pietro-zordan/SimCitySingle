package model;

public class MilitaryBase extends Construction implements DefenceSystem{

    private static final int TERRORIST_REMOVAL_COOLDOWN = 12;
    private int lastRemovalTick = -1;

    // Crea una base militare con i costi e il consumo energetico previsti.
    public MilitaryBase()
    {
        super(0, 500, -2250);
    }

    // Identifica la costruzione come base militare.
    @Override
    public ConstructionType getType() {
        return ConstructionType.MILITARY_BASE;
    }

    // Restituisce il contributo della base all'inquinamento.
    @Override
    public int getPollutionImpact() {
        return 300;
    }

    // Restituisce il tick di sblocco della base militare.
    @Override
    public int getUnlockTick()
    {
        return 80;
    }

    // Verifica se è terminato il tempo di attesa dall'ultima rimozione effettuata dalla base.
    public boolean canRemoveCriminalActivity(int currentTick)
    {
        return lastRemovalTick == -1 || currentTick - lastRemovalTick >= TERRORIST_REMOVAL_COOLDOWN;
    }

    // Memorizza il tick dell'ultima rimozione effettuata dalla base.
    public void registerCriminalActivityRemoval(int currentTick)
    {
        lastRemovalTick = currentTick;
    }

    public int getLastRemovalTick()
    {
        return lastRemovalTick;
    }

    public void restoreLastRemovalTick(int tick)
    {
        if (tick < -1) throw new IllegalArgumentException("Invalid military removal tick");
        lastRemovalTick = tick;
    }

    @Override public int getMaintenanceCost() { return 300; }
}
