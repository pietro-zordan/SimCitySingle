package model;

/*
 * Rappresenta una piccola area verde generata automaticamente
 * nelle celle rimaste inutilizzabili.
 */
public class Grass extends Construction
{
    private static final int POLLUTION_REDUCTION = -10;

    // Crea una cella d'erba senza costo né consumo di energia.
    public Grass()
    {
        super(0, 0, 0);
    }

    // Restituisce la riduzione dell'inquinamento dovuta all'erba.
    @Override
    public int getPollutionImpact()
    {
        return POLLUTION_REDUCTION;
    }

    // Identifica la costruzione come erba.
    @Override
    public ConstructionType getType()
    {
        return ConstructionType.GRASS;
    }
}
