package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Lane;
import GUI.StreetTraffic.Kind;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class StreetTrafficTest
{
    @Test
    void blastHitsCarThenBikeEvenWhenTheFirstRingBreaksTheRoute()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 10, 10);
        var vehicles = traffic.advance(0, 0, 0, 0, 0);
        for (int col = 1; col <= 8; col++) traffic.updateRoad(new Cell(2, col), true);
        for (int col : new int[]{3, 4, 7})
        {
            boolean bike = col == 4;
            var lane = new Lane(new Cell(2, col), Direction.EAST, Direction.EAST, 31, false);
            var vehicle = new StreetTraffic.Vehicle(bike ? StreetTraffic.MAX_CARS : col, lane);
            vehicle.opacity = 1;
            vehicles.add(vehicle);
        }
        var car = vehicles.get(0);
        var bike = vehicles.get(1);
        var safe = vehicles.get(2);
        assertEquals(java.util.List.of(car), traffic.hitByRing(2, 3, 0, 1));
        traffic.updateRoad(new Cell(2, 3), false);
        traffic.advance(0.05, 2, 1000, 0, 0);
        assertEquals(java.util.List.of(bike), traffic.hitByRing(2, 3, 1, 1));
        assertTrue(traffic.hitByRing(2, 3, 1, 1).isEmpty());
        traffic.endBlast();
        assertEquals(java.util.List.of(safe), vehicles);
    }

    @Test
    void trafficFollowsPopulationAndBothRushHours()
    {
        assertEquals(0, StreetTraffic.carCount(0, 40, 30));
        assertEquals(0, StreetTraffic.carCount(1500, 1, 30));
        assertEquals(1, StreetTraffic.carCount(100, 40, 30));
        assertEquals(3, StreetTraffic.carCount(350, 40, 30));
        assertEquals(7, StreetTraffic.carCount(1500, 40, 30));
        assertEquals(5, StreetTraffic.carCount(1500, 40, 80));
        assertEquals(7, StreetTraffic.carCount(1500, 40, 140));
        assertEquals(2, StreetTraffic.carCount(1500, 40, 230));
        assertEquals(7, StreetTraffic.carCount(1500, 40, 330));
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
        traffic.reset(31, 32, 32);
        traffic.updateRoad(new Cell(1, 2), true);
        assertTrue(traffic.advance(0.1, 10, 500, 0, 0).isEmpty());
        traffic.updateRoad(new Cell(1, 1), true);
        var first = traffic.advance(0.05, 10, 500, 0, 0).get(0);
        boolean pause = false;
        boolean newTrip = false;
        for (int i = 1; i < 300; i++)
        {
            var cars = traffic.advance(0.05, 10 + i * 0.05, 500, 0, 0);
            if (cars.isEmpty())
            {
                pause = true;
                continue;
            }
            assertEquals(1, cars.size());
            var car = cars.get(0);
            assertEquals(1, car.lane.cell.row());
            assertEquals(car.lane.in, car.lane.out);
            if (car != first)
            {
                newTrip = true;
                break;
            }
        }
        assertTrue(first.arrived);
        assertTrue(pause);
        assertTrue(newTrip);
        traffic.updateRoad(new Cell(1, 2), false);
        assertTrue(traffic.advance(0.1, 27, 500, 0, 0).isEmpty());
        traffic.reset(31, 32, 32);
        assertTrue(traffic.advance(0.1, 30, 500, 0, 0).isEmpty());
    }

    @Test
    void aDeadEndIsADestinationInsteadOfATurnaround()
    {
        var traffic = new StreetTraffic(new Random(25));
        traffic.reset(31, 10, 10);
        for (int col = 0; col <= 7; col++) traffic.updateRoad(new Cell(3, col), true);
        var car = traffic.advance(0.05, 10, 80, 1, 0).get(0);
        double previous = car.position.getX();
        for (int i = 1; i < 300 && !car.arrived; i++)
        {
            traffic.advance(0.05, 10 + i * 0.05, 80, 1, 0);
            assertEquals(Direction.EAST, car.lane.out);
            assertTrue(car.position.getX() >= previous);
            previous = car.position.getX();
        }
        assertTrue(car.arrived);
        assertEquals(new Cell(3, 7), car.lane.cell);
        assertEquals(0.5, car.progress);
        assertEquals(0, car.beyond);
    }

    @Test
    void aTripThroughACircuitUsesAShortestPathToAnAddress()
    {
        var roads = new java.util.HashSet<Cell>();
        for (int i = 1; i <= 7; i++)
        {
            roads.add(new Cell(i, 1));
            roads.add(new Cell(i, 7));
            roads.add(new Cell(1, i));
            roads.add(new Cell(7, i));
        }
        var trips = new StreetTrips(roads);
        trips.updateBuilding(new Cell(8, 5), true);
        for (int seed = 0; seed < 10; seed++)
        {
            var position = new Cell(1, 1);
            var route = trips.plan(position, false, 10, 10, new Random(seed));
            assertEquals(10, route.size());
            var visited = new java.util.HashSet<Cell>();
            visited.add(position);
            for (var turn : route)
            {
                position = position.next(turn);
                assertTrue(roads.contains(position));
                assertTrue(visited.add(position));
            }
            assertEquals(new Cell(7, 5), position);
        }
    }

    @Test
    void demolitionFurtherAlongTheRouteStopsTheCarBeforeTheGap()
    {
        var traffic = new StreetTraffic(new Random(9));
        traffic.reset(31, 10, 10);
        for (int col = 0; col <= 7; col++) traffic.updateRoad(new Cell(3, col), true);
        var car = traffic.advance(0.05, 10, 80, 1, 0).get(0);
        traffic.updateRoad(new Cell(3, 5), false);
        for (int i = 1; i < 300 && !car.arrived; i++)
            traffic.advance(0.05, 10 + i * 0.05, 80, 1, 0);
        assertTrue(car.arrived);
        assertEquals(new Cell(3, 4), car.lane.cell);
    }

    @Test
    void variedTrafficHasOnePatrolAndOnlySoundsTheSirenWhileDriving()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 2; row < 20; row += 3)
            for (int col = 0; col < 20; col++) traffic.updateRoad(new Cell(row, col), true);

        var seen = java.util.EnumSet.noneOf(Kind.class);
        double previous = Double.NEGATIVE_INFINITY;
        int sirens = 0;
        for (int frame = 0; frame < 1100; frame++)
        {
            double time = 20 + frame * 0.1;
            var vehicles = traffic.advance(0.1, time, 3250, 0, 0);
            StreetTraffic.Vehicle patrol = null;
            for (var vehicle : vehicles)
            {
                seen.add(vehicle.kind);
                if (vehicle.kind == Kind.POLICE)
                {
                    assertNull(patrol);
                    patrol = vehicle;
                }
            }
            if (Double.isFinite(traffic.sirenBalance()))
            {
                assertNotNull(patrol);
                assertEquals(0, patrol.beyond);
                assertEquals(0, patrol.waiting);
                assertEquals(time, patrol.sirenStart);
                assertTrue(Math.abs(traffic.sirenBalance()) <= 1);
                assertTrue(time - previous >= 35 - 1e-8);
                previous = time;
                sirens++;
            }
        }
        assertEquals(java.util.EnumSet.allOf(Kind.class), seen);
        assertTrue(sirens >= 2);
        assertNotNull(getClass().getResource("/music-effects/police_siren.wav"));
    }

    @Test
    void bikeAndNineCarsShareTheRoadAndThinOutAtNight()
    {
        var traffic = new StreetTraffic(new Random(9));
        traffic.reset(31, 32, 32);
        for (int i = 0; i < 21; i++)
        {
            for (int j = 0; j < 21; j++)
            {
                if (i % 5 == 0 || j % 5 == 0) traffic.updateRoad(new Cell(i + 2, j + 2), true);
            }
        }
        for (int i = 0; i < 75; i++) traffic.advance(0.1, 20 + i * 0.1, 3250, 0, 0);
        var vehicles = traffic.advance(0.1, 27.5, 3250, 0, 0);
        assertEquals(9, vehicles.stream().filter(v -> !v.bike).count());
        assertEquals(1, vehicles.stream().filter(v -> v.bike).count());
        for (int i = 0; i < 20; i++) traffic.advance(0.1, 200 + i * 0.1, 3250, 1, 0);
        assertEquals(3, vehicles.size());
        assertFalse(vehicles.get(0).bike);
        assertNotNull(getClass().getResource("/music-effects/wet_tires.wav"));
    }

    @Test
    void carsEnterAndLeaveThroughAllFourEdgesWithoutTeleporting()
    {
        for (boolean horizontal : new boolean[]{true, false})
        {
            var traffic = new StreetTraffic(new Random(25));
            traffic.reset(31, 7, 9);
            int length = horizontal ? 9 : 7;
            for (int i = 0; i < length; i++)
                traffic.updateRoad(horizontal ? new Cell(3, i) : new Cell(i, 4), true);
            boolean left = false, right = false;
            StreetTraffic.Vehicle previous = null;
            double last = 0;
            for (int i = 0; i < 3000; i++)
            {
                var cars = traffic.advance(0.05, 200, 80, 1, 0);
                if (cars.isEmpty()) continue;
                var car = cars.get(0);
                double pos = horizontal ? car.position.getX() : car.position.getY();
                if (car != previous) assertTrue(car.beyond < 0);
                else assertTrue(Math.abs(pos - last) <= 1.601);
                if (car.beyond > 10)
                {
                    left |= pos < 0;
                    right |= pos > length * 31;
                }
                last = pos;
                previous = car;
            }
            assertTrue(left && right);
        }
    }

    @Test
    void closingAnEntranceRemovesTheCarAndRestoresTheRouteWhenRebuilt()
    {
        var traffic = new StreetTraffic(new Random(7));
        traffic.reset(31, 5, 5);
        var road = new Cell(2, 1);
        traffic.updateRoad(new Cell(2, 0), true);
        traffic.updateRoad(road, true);
        assertTrue(traffic.advance(0.1, 10, 500, 0, 0).get(0).beyond < 0);
        traffic.updateRoad(road, false);
        assertTrue(traffic.advance(0.1, 11, 500, 0, 0).isEmpty());
        traffic.updateRoad(road, true);
        assertEquals(1, traffic.advance(0.1, 12, 500, 0, 0).size());
    }

    @Test
    void trafficStaysSeparatedAtBusyJunctionsAcrossTwoDays()
    {
        var traffic = new StreetTraffic(new Random(1));
        traffic.reset(31, 20, 20);
        for (int row = 0; row < 20; row++)
        {
            for (int col = 0; col < 20; col++)
            {
                if (row % 3 == 0 || col % 7 == 0 || col == 19)
                    traffic.updateRoad(new Cell(row, col), true);
            }
        }
        int departures = 0;
        for (int i = 0; i < 12000; i++)
        {
            var vehicles = traffic.advance(0.05, i * 0.05, 3250, 0, 0);
            for (var v : vehicles)
            {
                assertTrue(v.waiting < 8);
                assertTrue(Double.isFinite(v.position.getX()) && Double.isFinite(v.position.getY()));
                if (v.bike) assertEquals(0, v.beyond);
                if (v.beyond > 14) departures++;
                for (var other : vehicles)
                {
                    if (v == other) continue;
                    assertNotEquals(v.id, other.id);
                    assertTrue(v.position.distance(other.position) >= 9);
                }
            }
        }
        assertTrue(departures > 10);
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
