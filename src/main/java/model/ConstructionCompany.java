package model;

public class ConstructionCompany extends Construction
{
    private static final int MAINTENANCE_COST = 40;

    // Crea un'impresa di costruzione con i parametri previsti.
    public ConstructionCompany()
    {
        super(0, 200, -1000);
    }

    // Identifica la costruzione come impresa di costruzione.
    @Override
    public ConstructionType getType() {
        return ConstructionType.CONSTRUCTION_COMPANY;
    }

    // Restituisce il contributo dell'impresa all'inquinamento.
    @Override
    public int getPollutionImpact() {
        return 150;
    }

    // Restituisce il costo di manutenzione dell'impresa.
    @Override
    public int getMaintenanceCost()
    {
        return MAINTENANCE_COST;
    }

    // Restituisce il tick di sblocco dell'impresa di costruzione.
    @Override
    public int getUnlockTick()
    {
        return 40;
    }
}
