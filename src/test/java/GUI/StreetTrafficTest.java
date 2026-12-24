package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Lane;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class StreetTrafficTest
{
    @Test
    void trafficFollowsPopulationAndBothRushHours()
    {
        assertEquals(0, StreetTraffic.carCount(0, 40, 30));
        assertEquals(0, StreetTraffic.carCount(1500, 1, 30));
        assertEquals(1, StreetTraffic.carCount(100, 40, 30));
        assertEquals(2, StreetTraffic.carCount(350, 40, 30));
        assertEquals(3, StreetTraffic.carCount(1500, 40, 30));
        assertEquals(2, StreetTraffic.carCount(1500, 40, 80));
        assertEquals(3, StreetTraffic.carCount(1500, 40, 140));
        assertEquals(1, StreetTraffic.carCount(1500, 40, 230));
        assertEquals(3, StreetTraffic.carCount(1500, 40, 330));
    }

    @Test
    void everyTurnStaysInsideItsTileAndJoinsTheNextLane()
    {
        Cell cell = new Cell(1, 2);
        for (Direction in : Direction.values())
        {
            for (Direction out : Direction.values())
            {
                Lane lane = new Lane(cell, in, out, 31, false);
                Lane next = new Lane(cell.next(out), out, out, 31, false);
                assertEquals(0, lane.point(1).distance(next.point(0)), 1e-8);
                assertEquals(0, lane.tangent(1).angle(next.tangent(0)), 1e-5);
                if (in != out) assertTrue(lane.speed < next.speed);
                for (int i = 0; i <= 100; i++)
                {
                    var p = lane.point(i / 100.0);
                    assertTrue(Math.abs(p.getX() - 77) <= 15.5001);
                    assertTrue(Math.abs(p.getY() - 46) <= 15.5001);
                    assertTrue(lane.tangent(i / 100.0).magnitude() > 0);
                }
            }
        }
    }

    @Test
    void isolatedRoadsDemolitionAndResizeCannotLeaveStrayVehicles()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31);
        traffic.updateRoad(new Cell(1, 0), true);
        assertTrue(traffic.advance(0.1, 10, 500, 0, 0).isEmpty());
        traffic.updateRoad(new Cell(1, 1), true);
        for (int i = 0; i < 300; i++)
        {
            var cars = traffic.advance(0.05, 10 + i * 0.05, 500, 0, 0);
            assertEquals(1, cars.size());
            assertEquals(1, cars.get(0).lane.cell.row());
        }
        traffic.updateRoad(new Cell(1, 0), false);
        assertTrue(traffic.advance(0.1, 27, 500, 0, 0).isEmpty());
        traffic.reset(31);
        assertTrue(traffic.advance(0.1, 30, 500, 0, 0).isEmpty());
    }

    @Test
    void bikeAndThreeCarsShareTheRoadAndThinOutAtNight()
    {
        var traffic = new StreetTraffic(new Random(9));
        traffic.reset(31);
        for (int i = 0; i < 30; i++) traffic.updateRoad(new Cell(0, i), true);
        for (int i = 0; i < 60; i++) traffic.advance(0.1, 20 + i * 0.1, 1500, 0, 0);
        var vehicles = traffic.advance(0.1, 26, 1500, 0, 0);
        assertEquals(3, vehicles.stream().filter(v -> !v.bike).count());
        assertEquals(1, vehicles.stream().filter(v -> v.bike).count());
        for (int i = 0; i < 20; i++) traffic.advance(0.1, 200 + i * 0.1, 1500, 1, 0);
        assertEquals(1, vehicles.size());
        assertFalse(vehicles.get(0).bike);
        assertNotNull(getClass().getResource("/music-effects/wet_tires.wav"));
    }

    @Test
    void neighbouringWindowsAreNotSynchronized()
    {
        boolean independent = false;
        for (int t = 0; t < 60; t++)
        {
            double glow = CityLife.windowLight(127, 0, t);
            assertTrue(glow >= 0 && glow <= 1);
            if (glow != CityLife.windowLight(127, 1, t)) independent = true;
        }
        assertTrue(independent);
    }
}
