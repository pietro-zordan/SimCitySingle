package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PoliceChaseTest
{
    @Test
    void patrolFollowsTheSameCornerAfterTheDriverAndNeverGoesOffRoad()
    {
        var road = new ArrayList<Cell>();
        for (int x = 1; x <= 8; x++) road.add(new Cell(2, x));
        for (int y = 3; y <= 10; y++) road.add(new Cell(y, 8));
        var chase = PoliceChase.find(road, List.of(), 31, new Random(11));
        assertNotNull(chase);
        assertEquals(Kind.SPORT, chase.driver.kind);
        assertEquals(Kind.POLICE, chase.patrol.kind);
        assertFalse(chase.patrol.pursuing);
        var visited = new ArrayList<Cell>();
        boolean skid = false;
        boolean chasedAroundCorner = false;
        for (int frame = 0; frame < 250 && chase.advance(0.05); frame++)
        {
            var driver = chase.driver;
            var patrol = chase.patrol;
            assertTrue(road.contains(driver.lane.cell));
            visited.add(driver.lane.cell);
            if (Math.abs(driver.skidAngle) > 10) skid = true;
            if (patrol.pursuing && driver.opacity > 0)
            {
                assertTrue(visited.contains(patrol.lane.cell));
                assertTrue(patrol.position.distance(driver.position) > 16);
                if (patrol.lane.in != patrol.lane.out) chasedAroundCorner = true;
            }
        }
        assertTrue(skid);
        assertTrue(chasedAroundCorner);
        assertFalse(chase.advance(1));
    }

    @Test
    void captureStopsTheSirenWhileBothCarsStayParkedAndEscapeDoesNot()
    {
        var road = new ArrayList<Cell>();
        for (int x = 1; x <= 16; x++) road.add(new Cell(2, x));
        int arrests = 0, escapes = 0;
        for (int seed = 0; seed < 40; seed++)
        {
            var chase = PoliceChase.find(road, List.of(), 31, new Random(seed));
            assertNotNull(chase);
            chase.advance(1);
            assertTrue(chase.patrol.pursuing);
            boolean escaped = false;
            for (int i = 0; i < 130 && chase.patrol.pursuing; i++)
            {
                if (chase.driver.opacity == 0) escaped = true;
                if (!chase.advance(0.05)) break;
            }
            if (escaped)
            {
                escapes++;
                assertEquals(0, chase.patrol.opacity);
            }
            else
            {
                arrests++;
                var patrol = chase.patrol.position;
                var driver = chase.driver.position;
                assertTrue(patrol.distance(driver) > 18);
                assertTrue(chase.advance(4.5));
                assertFalse(chase.patrol.pursuing);
                assertEquals(1, chase.patrol.opacity);
                assertEquals(1, chase.driver.opacity);
                assertEquals(driver, chase.driver.position);
                assertEquals(patrol, chase.patrol.position);
                assertTrue(chase.uses(chase.patrol.lane.cell));
                assertTrue(chase.uses(chase.patrol.lane.cell.next(chase.patrol.lane.out.opposite())));
            }
            assertFalse(chase.advance(2));
            assertFalse(chase.patrol.pursuing);
            assertFalse(road.stream().anyMatch(chase::uses));
        }
        assertTrue(arrests > 0 && escapes > 0);
    }

    private StreetTraffic city()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 2; row < 20; row += 3)
            for (int col = 0; col < 20; col++) traffic.updateRoad(new Cell(row, col), true);
        for (int i = 0; i < 3600; i++)
        {
            var normal = traffic.advance(0.1, i / 10.0, 3250, 0, 0);
            if (i < 1800) assertNull(traffic.chase());
            for (var vehicle : normal) assertFalse(vehicle.pursuing);
            if (traffic.chase() != null && traffic.chase().patrol.pursuing) return traffic;
        }
        return fail("No pursuit on a populated grid");
    }

    @Test
    void pursuitEndsBetweenTicksAndDoesNotRepeatImmediately()
    {
        var traffic = city();
        for (int i = 0; i < 130; i++) traffic.advance(0.1, 360 + i / 10.0, 3250, 0, 0);
        assertNull(traffic.chase());
    }

    @Test
    void demolitionAndMissileHitsInterruptThePursuit()
    {
        var traffic = city();
        traffic.updateRoad(traffic.chase().driver.lane.cell, false);
        assertNull(traffic.chase());

        traffic = city();
        var patrol = traffic.chase().patrol;
        var cell = patrol.lane.cell;
        assertTrue(traffic.hitByRing(cell.row(), cell.column(), 0, 1).contains(patrol));
        assertNull(traffic.chase());
    }

    @Test
    void disconnectedStreetsCannotBeJoinedByAPursuit()
    {
        var road = new ArrayList<Cell>();
        for (int x = 1; x <= 5; x++)
        {
            road.add(new Cell(1, x));
            road.add(new Cell(4, x));
        }
        assertNull(PoliceChase.find(road, List.of(), 31, new Random(1)));
    }
}
