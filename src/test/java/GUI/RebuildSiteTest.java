package GUI;

import GUI.StreetTraffic.Cell;
import com.google.gson.Gson;
import controller.Controller;
import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class RebuildSiteTest
{
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final RebuildSite site = new RebuildSite(traffic);
    private Controller game;

    private void hitPort(boolean roads, boolean insured)
    {
        Grid grid = new Grid(20, 20);
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new Port(), 0, 10);
        grid.restoreConstruction(new Residential(), 0, 11);
        if (roads) for (int i = 3; i <= 16; i++) grid.restoreConstruction(new Road(), 1, i);
        game = new Controller(grid, new StandardPolicy(), 65000, 420, 0);
        if (insured) assertTrue(game.buyTsunamiInsurance());
        assertTrue(game.triggerPortTsunami(0, 10));
        traffic.reset(31, 20, 20);
        sync(0);
    }

    private void sync(double now)
    {
        var states = new Controller.CellState[20][20];
        for (int r = 0; r < 20; r++)
            for (int c = 0; c < 20; c++)
            {
                states[r][c] = game.getCellState(r, c);
                traffic.updateRoad(new Cell(r, c), states[r][c].type() == ConstructionType.ROAD);
            }
        site.sync(game, states, now);
        site.advance(now);
    }

    @Test
    void trucksUseRoadsAndFenceStaysUntilFinalLiftEvenWithFastTicks()
    {
        hitPort(true, true);
        assertEquals(2, game.reconstructionLots().size());
        assertTrue(game.isReconstructionArea(3, 19));
        assertFalse(game.isReconstructionArea(4, 19));
        assertTrue(traffic.deliveries.size() >= 2);
        assertTrue(traffic.deliveries.stream().allMatch(c -> c.row() == 1));
        game.updateOfOneTick();
        sync(0.4);
        assertEquals(1, game.reconstructionLots().size());
        game.updateOfOneTick();
        sync(0.8);
        assertTrue(game.reconstructionLots().isEmpty());
        sync(2);
        site.advance(3.4);
        assertTrue(site.active());
        site.advance(3.7);
        assertFalse(site.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test
    void restoredSiteWorksOnLotsWithoutRoads()
    {
        hitPort(false, true);
        var gson = new Gson();
        game = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        site.clear();
        sync(5);
        assertTrue(site.active());
        assertTrue(traffic.deliveries.isEmpty());
        assertEquals(2, game.reconstructionLots().size());
    }

    @Test
    void noSiteForUninsuredDamage()
    {
        hitPort(true, false);
        assertFalse(site.active());
        assertTrue(traffic.deliveries.isEmpty());
    }
}
