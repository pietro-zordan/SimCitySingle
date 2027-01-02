package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;

import java.util.List;

import static model.TrafficLights.Lamp.*;
import static model.TrafficLights.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class TrafficLightsTest
{
    private final Grid grid = new Grid();

    private void cross()
    {
        grid.restoreConstruction(new Road(), 5, 5);
        for (var side : TrafficLights.Side.values())
            grid.restoreConstruction(new Road(), 5 + side.dr, 5 + side.dc);
    }

    @Test
    void onlyConnectedApproachesAtRealIntersectionsCanHaveLights()
    {
        grid.restoreConstruction(new Road(), 5, 5);
        grid.restoreConstruction(new Road(), 5, 4);
        grid.restoreConstruction(new Road(), 6, 5);
        assertThrows(IllegalArgumentException.class, () -> grid.toggleLight(5, 5, WEST));
        grid.restoreConstruction(new Road(), 5, 6);
        assertEquals(List.of(EAST, SOUTH, WEST), grid.junctionSides(5, 5));
        assertThrows(IllegalArgumentException.class, () -> grid.toggleLight(5, 5, NORTH));
        assertThrows(IllegalArgumentException.class, () -> grid.toggleLight(5, 6, WEST));
        assertThrows(IllegalArgumentException.class, () -> grid.toggleLight(4, 5, SOUTH));
        grid.toggleLight(5, 5, WEST);
        grid.toggleLight(5, 5, SOUTH);
        assertFalse(grid.toggleLight(5, 5, EAST).active(EAST));
    }

    @Test
    void installationOrderSurvivesSavingAndRemovalRestoresPairs()
    {
        cross();
        Controller game = new Controller(grid, new StandardPolicy());
        int budget = game.getBudget();
        assertEquals(OFF, game.toggleLight(5, 5, WEST).lamp(WEST, 0));
        assertEquals(2, game.toggleLight(5, 5, SOUTH).activeCount());
        assertEquals(OFF, game.toggleLight(5, 5, NORTH).lamp(NORTH, 10));
        assertEquals(budget, game.getBudget());
        Gson gson = new Gson();
        var loaded = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
        var lights = loaded.getCellState(5, 5).lights();
        assertEquals(List.of(WEST, SOUTH, NORTH), lights.installed());
        assertEquals(GREEN, lights.lamp(WEST, 0));
        assertEquals(RED, lights.lamp(SOUTH, 0));
        assertEquals(OFF, lights.lamp(NORTH, 0));
        assertEquals(4, loaded.toggleLight(5, 5, EAST).activeCount());
        assertEquals(OFF, loaded.toggleLight(5, 5, WEST).lamp(EAST, 0));
        assertEquals(List.of(NORTH, EAST), loaded.toggleLight(5, 5, SOUTH).installed());
        assertEquals(0, loaded.toggleLight(5, 5, NORTH).activeCount());
        assertEquals(TrafficLights.NONE, loaded.toggleLight(5, 5, EAST));
    }

    @Test
    void oppositeApproachesShareGreenAndCrossTrafficWaitsForClearance()
    {
        var lights = new TrafficLights(List.of(NORTH, SOUTH, EAST, WEST));
        assertEquals(GREEN, lights.lamp(WEST, 5.99));
        assertEquals(YELLOW, lights.lamp(EAST, 6));
        assertEquals(RED, lights.lamp(EAST, 7.5));
        assertEquals(RED, lights.lamp(NORTH, 8.49));
        assertEquals(GREEN, lights.lamp(NORTH, 8.5));
        assertEquals(YELLOW, lights.lamp(SOUTH, 14.5));
        assertEquals(RED, lights.lamp(SOUTH, 16));
        assertEquals(GREEN, lights.lamp(EAST, 17));
        for (int i = 0; i < 340; i++)
        {
            double t = i / 10.0;
            assertEquals(lights.lamp(NORTH, t), lights.lamp(SOUTH, t));
            assertEquals(lights.lamp(EAST, t), lights.lamp(WEST, t));
            assertTrue(lights.lamp(EAST, t) == RED || lights.lamp(NORTH, t) == RED);
        }
    }
}
