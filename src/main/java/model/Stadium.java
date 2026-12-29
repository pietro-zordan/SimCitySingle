package model;

// Le nove celle condividono lo stesso stadio. Solo il centro avanza i lavori.
public final class Stadium extends Construction
{
    public static final int BUILD_TICKS = 5;
    public static final int REVENUE = 150;
    public static final int MATCH_REVENUE = 4500;
    public static final int HAPPINESS = 3000;
    public static final int POLLUTION = 2400;
    private int centerRow = -1;
    private int centerColumn = -1;
    private int work;

    public Stadium() { super(0, 0, -150_000); }

    @Override public ConstructionType getType() { return ConstructionType.STADIUM; }
    @Override public int getUnlockTick() { return 650; }
    @Override public int getHappinessImpact() { return work == BUILD_TICKS ? HAPPINESS : 0; }
    @Override public int getPollutionImpact() { return work == BUILD_TICKS ? POLLUTION : 0; }
    @Override public int getMoneyProduction() { return work == BUILD_TICKS ? REVENUE : 0; }
    @Override public void updateOfOneTick() { if (work < BUILD_TICKS) work++; }

    public int work() { return work; }
    public void restoreWork(int ticks) { work = Math.max(0, Math.min(ticks, BUILD_TICKS)); }

    public boolean isCenter(int row, int column)
    {
        return row == centerRow && column == centerColumn;
    }

    // Coordinate relative per ritagliare il settore corretto durante gli eventi.
    public record Section(int row, int column, int work) { }
    public Section section(int row, int column)
    {
        return new Section(row - centerRow + 1, column - centerColumn + 1, work);
    }

    public static boolean hasRoad(Grid grid, int row, int column)
    {
        for (int i = -1; i <= 1; i++)
        {
            if (road(grid, row - 2, column + i) || road(grid, row + 2, column + i)
                    || road(grid, row + i, column - 2) || road(grid, row + i, column + 2)) return true;
        }
        return false;
    }

    private static boolean road(Grid grid, int row, int column)
    {
        return grid.isInside(row, column) && grid.getCell(row, column).getConstruction() instanceof Road;
    }

    // Controlla l'intera area prima di scrivere anche una sola casella.
    public static boolean free(Grid grid, int row, int column)
    {
        return free(grid, row, column, false);
    }

    private static boolean free(Grid grid, int row, int column, boolean reconstruction)
    {
        for (int r = row - 1; r <= row + 1; r++)
            for (int c = column - 1; c <= column + 1; c++)
                if (!grid.isInside(r, c) || !grid.getCell(r, c).isEmpty()
                        || (!reconstruction && grid.isCellReservedForReconstruction(r, c))) return false;
        return true;
    }

    void occupy(Grid grid, int row, int column)
    {
        occupy(grid, row, column, false);
    }

    void occupy(Grid grid, int row, int column, boolean reconstruction)
    {
        if (centerRow >= 0 || !free(grid, row, column, reconstruction))
            throw new IllegalStateException("Lo stadio richiede un'area libera di 3 × 3 caselle.");
        centerRow = row;
        centerColumn = column;
        for (int r = row - 1; r <= row + 1; r++)
            for (int c = column - 1; c <= column + 1; c++)
                grid.getCell(r, c).placeConstruction(this);
        setRoadConnected(hasRoad(grid, row, column));
    }

    void vacate(Grid grid)
    {
        for (int r = centerRow - 1; r <= centerRow + 1; r++)
            for (int c = centerColumn - 1; c <= centerColumn + 1; c++)
                if (grid.getCell(r, c).getConstruction() == this) grid.getCell(r, c).removeConstruction();
        centerRow = -1;
        centerColumn = -1;
    }
}
