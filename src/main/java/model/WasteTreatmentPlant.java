package model;

public class WasteTreatmentPlant extends Construction{

    // Crea un impianto di trattamento rifiuti con i relativi parametri.
    public WasteTreatmentPlant()
    {
        super(0,-400, -1600);
    }

    // Identifica la costruzione come impianto di trattamento rifiuti.
    @Override
    public ConstructionType getType() {
        return ConstructionType.WASTE_TREATMENT_PLANT;
    }

    // Restituisce la riduzione dell'inquinamento dovuta all'impianto.
    @Override
    public int getPollutionImpact() {
        return -1200;
    }

    // Restituisce il costo di manutenzione dell'impianto.
    @Override
    public int getMaintenanceCost() {
        return 160;
    }

    // Restituisce il tick di sblocco dell'impianto.
    @Override
    public int getUnlockTick()
    {
        return 70;
    }


}
