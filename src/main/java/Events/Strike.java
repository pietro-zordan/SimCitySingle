package Events;

import model.Cell;
import model.City;
import model.Commercial;
import model.Construction;
import model.Grid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// La gravità viene fissata all'inizio. Nessun nuovo sorteggio durante lo sciopero.
public final class Strike extends Event
{
    private static final int DURATION = 3;
    private final Grid grid;
    private final List<Commercial> shops = new ArrayList<>();

    public Strike(City city, Grid grid)
    {
        super(DURATION, city, 0);
        this.grid = grid;
        launchNumber = 100_000;
    }

    // Un punto percentuale ogni 1.000 punti negativi, con un tetto del 25%.
    @Override
    public boolean canStart()
    {
        int severity = -Math.max(-25_000, city.getGlobalHappiness());
        if (probability >= severity) return false;
        for (Construction building : grid.getConstructions())
            if (building instanceof Commercial shop && shop.isPowered()) return true;
        return false;
    }

    // Il 5% dei negozi alimentati ogni 1.000 punti, fino all'80%, arrotondato in eccesso.
    static int affectedCount(int happiness, int available)
    {
        long severity = Math.min(16_000L, Math.max(0L, -(long) happiness));
        return (int) ((severity * available + 19_999) / 20_000);
    }

    @Override
    public void start()
    {
        List<Commercial> available = new ArrayList<>();
        for (Construction building : grid.getConstructions())
            if (building instanceof Commercial shop && shop.isPowered()) available.add(shop);
        Collections.shuffle(available);
        int count = affectedCount(city.getGlobalHappiness(), available.size());
        for (int i = 0; i < count; i++) close(available.get(i));
        city.refreshStatistics();
    }

    private void close(Commercial shop)
    {
        shops.add(shop);
        shop.setOnStrike(true);
    }

    void restoreShops(List<Cell> cells)
    {
        for (Cell cell : cells)
            if (cell.getConstruction() instanceof Commercial shop) close(shop);
    }

    @Override
    public void end()
    {
        for (Commercial shop : shops) shop.setOnStrike(false);
        shops.clear();
        city.refreshStatistics();
    }

    @Override public EventType getType() { return EventType.STRIKE; }
}
