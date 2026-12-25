package model;

// Gli attracchi sono solo visivi. Il porto non produce entrate o costi di gestione.
public final class Port extends Construction
{
    public Port()
    {
        super(0, 0, -75_000);
    }

    @Override public ConstructionType getType() { return ConstructionType.PORT; }
    @Override public int getUnlockTick() { return 400; }

    static boolean onCoast(int row, int column, int rows, int columns)
    {
        return row == 0 || column == 0 || row == rows - 1 || column == columns - 1;
    }
}
