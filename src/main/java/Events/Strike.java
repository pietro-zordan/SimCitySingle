package Events;

import model.Cell;
import model.City;
import model.Commercial;
import model.Construction;
import model.Grid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

// Lo sciopero richiede felicità negativa e negozi alimentati con personale.
public final class Strike extends Event
{
    private final Grid grid;
    private final List<Commercial> shops = new ArrayList<>();

    public Strike(City city, Grid grid)
    {
        super(city);
        this.grid = grid;
        launchNumber = 100_000;
    }

    private static boolean canStrike(Commercial shop)
    {
        return shop.isPowered() && shop.getWorkers() > 0;
    }

    // Un punto percentuale ogni 1.000 punti negativi, con un tetto del 25%.
    @Override
    public boolean canStart()
    {
        int severity = -Math.max(-25_000, city.getGlobalHappiness());
        if (probability >= severity) return false;
        for (Construction building : grid.getConstructions())
            if (building instanceof Commercial shop && canStrike(shop)) return true;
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
        updateOfOneTick();
    }

    // Mantiene gli stessi negozi chiusi finché la gravità non cambia.
    // Se la felicità migliora riaprono alcuni negozi, se peggiora ne chiudono altri.
    @Override
    public void updateOfOneTick()
    {
        List<Commercial> available = new ArrayList<>();
        for (Construction building : grid.getConstructions())
            if (building instanceof Commercial shop && canStrike(shop)) available.add(shop);

        var powered = new HashSet<>(available);
        shops.removeIf(shop -> {
            if (powered.contains(shop)) return false;
            shop.setOnStrike(false);
            return true;
        });

        int count = affectedCount(city.getGlobalHappiness(), available.size());
        while (shops.size() > count)
        {
            Commercial shop = shops.remove(shops.size() - 1);
            shop.setOnStrike(false);
        }
        if (shops.size() < count)
        {
            available.removeAll(shops);
            Collections.shuffle(available);
            int missing = count - shops.size();
            for (int i = 0; i < missing; i++) close(available.get(i));
        }
        city.refreshStatistics();
    }

    @Override
    public boolean isFinished(int tickPassed)
    {
        return city.getGlobalHappiness() >= 0 || shops.isEmpty();
    }

    private void close(Commercial shop)
    {
        shops.add(shop);
        shop.setOnStrike(true);
    }

    // L'ultimo negozio chiuso è il primo a riaprire.
    List<Commercial> closedShops()
    {
        return List.copyOf(shops);
    }

    void restoreShops(List<Cell> cells)
    {
        for (Cell cell : cells)
            if (cell.getConstruction() instanceof Commercial shop && canStrike(shop)) close(shop);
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
