package model;

public class PoliceStation extends Construction implements DefenceSystem{

    private static final int MAINTENANCE_COST = 120;
    private int lastRemovalTick = -1;

    // Crea una stazione di polizia con i parametri previsti.
    public PoliceStation()
    {
        super(0, 200, -1200);
    }

    // Restituisce il contributo della stazione all'inquinamento.
    @Override
    public int getPollutionImpact()
    {
        return 110;
    }

    // Restituisce il costo di manutenzione della stazione di polizia.
    @Override
    public int getMaintenanceCost()
    {
        return MAINTENANCE_COST;
    }

    // Identifica la costruzione come stazione di polizia.
    @Override
    public ConstructionType getType() {
        return ConstructionType.POLICE_STATION;
    }

    // Restituisce il tick di sblocco della stazione di polizia.
    @Override
    public int getUnlockTick()
    {
        return 50;
    }

    // Verifica se sono trascorsi almeno quindici tick dall'ultima rimozione.
    public boolean canRemoveCriminalActivity(int currentTick)
    {
        return lastRemovalTick == -1 || currentTick - lastRemovalTick >= 15;
    }

    // Memorizza il tick dell'ultima rimozione effettuata dalla polizia.
    public void registerCriminalActivityRemoval(int currentTick)
    {
        lastRemovalTick = currentTick;
    }

    // Restituisce il tick dell'ultima rimozione.
    public int getLastRemovalTick()
    {
        return lastRemovalTick;
    }

    // Ripristina da un salvataggio il tick dell'ultima rimozione.
    public void restoreLastRemovalTick(int lastRemovalTick)
    {
        if (lastRemovalTick < -1)
        {
            throw new IllegalArgumentException("Invalid police removal tick");
        }

        this.lastRemovalTick = lastRemovalTick;
    }
}
