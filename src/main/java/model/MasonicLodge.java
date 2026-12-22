package model;

/* La loggia compare automaticamente dopo l'adesione alla massoneria. */
public final class MasonicLodge extends Construction
{
    // Crea la loggia massonica con i parametri previsti.
    public MasonicLodge()
    {
        super(0, 20, 0);
    }

    // Identifica la costruzione come loggia massonica.
    @Override
    public ConstructionType getType()
    {
        return ConstructionType.MASONIC_LODGE;
    }
}
