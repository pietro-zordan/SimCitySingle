package model;

public class WasteTreatmentPlant extends Construction{

    // Crea un impianto di trattamento rifiuti con i relativi parametri.
    public WasteTreatmentPlant()
    {
        super(0, 400, -1600);
    }

    // Identifica la costruzione come impianto di trattamento rifiuti.
    @Override
    public ConstructionType getType() {
        return ConstructionType.WASTE_TREATMENT_PLANT;
    }

    // Riduce l'inquinamento soltanto quando l'impianto è alimentato.
    @Override
    public int getPollutionImpact() {
        if (isPowered())
        {
            return -1200;
        }
        return 0;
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
