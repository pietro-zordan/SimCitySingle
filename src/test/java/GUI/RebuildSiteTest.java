package GUI;

import GUI.StreetTraffic.Cell;
import com.google.gson.Gson;
import controller.Controller;
import audio.SoundManager;
import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RebuildSiteTest
{
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final RebuildSite site = new RebuildSite(traffic);
    private Controller game;

    private void hitPort(boolean roads, boolean insured)
    {
        Grid grid = new Grid(20, 20);
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();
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
    void trucksUseRoadsAndSiteStaysUntilLastOfTwoLiftsInSameTick()
    {
        hitPort(true, true);
        assertEquals(2, game.reconstructionLots().size());
        assertTrue(game.isReconstructionArea(3, 19));
        assertFalse(game.isReconstructionArea(4, 19));
        assertTrue(traffic.deliveries.size() >= 2);
        assertTrue(traffic.deliveries.stream().allMatch(c -> c.row() == 1));
        game.updateOfOneTick();
        sync(0.4);
        assertTrue(game.reconstructionLots().isEmpty());
        assertFalse(game.getCellState(0, 10).empty());
        assertFalse(game.getCellState(0, 11).empty());
        game.updateOfOneTick();
        sync(0.8);
        assertTrue(game.reconstructionLots().isEmpty());
        sync(2);
        site.advance(3.3);
        assertTrue(site.active());
        site.advance(3.5);
        assertFalse(site.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test
    void fiveBuildingsLandPerTickEvenAcrossRefreshAndReload()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();
        grid.restoreConstruction(new Port(), 0, 10);
        for (int c = 0; c < 10; c++) grid.restoreConstruction(new Residential(), 0, c);
        game = new Controller(grid, new StandardPolicy(), 65000, 507, 0);
        game.restoreFreemasonryChoice(FreemasonryChoice.ACCEPTED);
        assertTrue(game.buyTsunamiInsurance());
        assertTrue(game.triggerPortTsunami(0, 10));
        traffic.reset(31, 20, 20);
        sync(0);
        assertEquals(11, game.reconstructionLots().size());
        game.updateOfOneTick();
        sync(1);
        sync(1.02);
        assertEquals(6, game.reconstructionLots().size());
        assertTrue(game.isReconstructionArea(3, 19));
        assertFalse(game.wasTsunamiReconstructionCompletedThisTick());
        var audio = mock(SoundManager.class);
        for (int i = 0; i < 5; i++) site.playSounds(audio, 3.14 + i * 0.24, 619);
        verify(audio, times(5)).playBuildingLanding(anyDouble());

        var gson = new Gson();
        game = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        site.clear();
        sync(5);
        game.updateOfOneTick();
        sync(5.1);
        assertEquals(1, game.reconstructionLots().size());
        game.updateOfOneTick();
        sync(5.2);
        assertTrue(game.reconstructionLots().isEmpty());
        assertTrue(game.wasTsunamiReconstructionCompletedThisTick());
        assertFalse(game.isReconstructionArea(3, 19));
        for (int c = 0; c <= 10; c++) assertFalse(game.getCellState(0, c).empty());
        site.advance(8.7);
        assertTrue(site.active());
        site.advance(9);
        assertFalse(site.active());
    }

    @Test
    void dumperUnloadsAtTheCurbWhenBothLanesAreFull()
    {
        hitPort(true, true);
        site.clear();
        for (int col = 0; col < 20; col++)
        {
            var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 300);
            traffic.updateRoad(new Cell(1, col), true, state);
        }
        traffic.advance(0.05, 45, 1600, 1, 0);
        sync(1);
        assertFalse(traffic.curbs.isEmpty());
        assertTrue(traffic.deliveries.isEmpty());
        site.clear();
        assertTrue(traffic.curbs.isEmpty());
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

    @Test
    void soundsFollowEachActionOnceAndSkipMissedFrames()
    {
        var audio = mock(SoundManager.class);
        hitPort(true, true);
        site.playSounds(audio, 0.04, 619);
        site.playSounds(audio, 0.1, 619);
        verify(audio).playWorkTruck(anyDouble());
        game.updateOfOneTick();
        sync(0.3);
        site.playSounds(audio, 0.5, 619);
        verifyNoMoreInteractions(audio);
        site.playSounds(audio, 0.65, 619);
        site.playSounds(audio, 0.69, 619);
        verifyNoMoreInteractions(audio);
        verify(audio, never()).playBuildingLanding(anyDouble());
        site.playSounds(audio, 2.45, 619);
        site.playSounds(audio, 2.5, 619);
        verify(audio).playBuildingLanding(anyDouble());
        sync(2.6);
        site.playSounds(audio, 2.68, 619);
        verify(audio, times(2)).playBuildingLanding(anyDouble());
        site.playSounds(audio, 5, 619);
        verifyNoMoreInteractions(audio);
    }

    @Test
    void afterWaveLeavesTimeForTheCoastToClearEvenIfBothTicksArriveImmediately()
    {
        var audio = mock(SoundManager.class);
        site.afterWave(0, true);
        hitPort(true, true);
        assertTrue(traffic.deliveries.isEmpty());
        game.updateOfOneTick();
        sync(0.1);
        game.updateOfOneTick();
        sync(0.3);
        assertTrue(game.reconstructionLots().isEmpty());
        assertTrue(site.active());
        site.advance(1.2);
        site.playSounds(audio, 1.2, 619);
        verifyNoInteractions(audio);
        assertTrue(traffic.deliveries.isEmpty());
        site.advance(2);
        site.playSounds(audio, 2.1, 619);
        verify(audio).playWorkTruck(anyDouble());
        site.advance(4.5);
        site.playSounds(audio, 4.5, 619);
        verifyNoMoreInteractions(audio);
        site.playSounds(audio, 5.6, 619);
        verify(audio).playBuildingLanding(anyDouble());
        site.playSounds(audio, 5.9, 619);
        verify(audio, times(2)).playBuildingLanding(anyDouble());
        site.advance(6.6);
        assertFalse(site.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test
    void aSecondWaveDoesNotRestartSetupOrPauseTheTrucks()
    {
        hitPort(true, true);
        site.afterWave(1, false);
        game.updateOfOneTick();
        sync(1.1);
        var audio = mock(SoundManager.class);
        site.playSounds(audio, 3.25, 619);
        verify(audio).playBuildingLanding(anyDouble());
    }
}
