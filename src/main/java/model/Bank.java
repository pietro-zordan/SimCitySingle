package model;

public class Bank extends Construction
{

    private final static int PLACEMENT_PRICE= -800;
    private static final int MAINTENANCE_COST = 60;

    // Crea una banca con i costi e il consumo energetico previsti.
    public Bank()
    {
        super(0, 100, PLACEMENT_PRICE);
    }

    // Identifica la costruzione come banca.
    @Override
    public ConstructionType getType()
    {
        return ConstructionType.BANK;
    }

    // Restituisce il contributo della banca all'inquinamento.
    @Override
    public int getPollutionImpact() {
        return 50;
    }

    // Restituisce il costo di manutenzione della banca.
    @Override
    public int getMaintenanceCost()
    {
        return MAINTENANCE_COST;
    }

    // Restituisce il tick a partire dal quale la banca è disponibile.
    @Override
    public int getUnlockTick()
    {
        return 30;
    }

}
