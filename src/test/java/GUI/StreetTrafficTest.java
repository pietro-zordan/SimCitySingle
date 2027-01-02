package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Lane;
import GUI.StreetTraffic.Kind;
import model.ConstructionType;
import model.Product;
import java.util.Set;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class StreetTrafficTest
{
    @Test
    void freightLeavesTheMatchingShopTurnsAndEntersThePort()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 8, 8);
        var port = new Cell(7, 5);
        traffic.updateBuilding(port, ConstructionType.PORT);
        for (int col = 1; col <= 5; col++) traffic.updateRoad(new Cell(4, col), true);
        traffic.updateRoad(new Cell(5, 5), true);
        traffic.updateRoad(new Cell(6, 5), true);
        traffic.updateBuilding(new Cell(3, 1), ConstructionType.COMMERCIAL, Product.GROCERIES);
        traffic.updateBuilding(new Cell(3, 4), ConstructionType.COMMERCIAL, Product.CLOTHING);
        var request = Set.of(Product.GROCERIES);
        traffic.dispatchFreight(port, request);
        traffic.dispatchFreight(port, request);
        var vehicles = traffic.advance(0, 0, 0, 0, 0);
        assertEquals(1, vehicles.size());
        var truck = vehicles.get(0);
        assertEquals(Kind.FREIGHT, truck.kind);
        assertEquals(Product.GROCERIES, truck.cargo);
        assertEquals(new Cell(4, 1), truck.lane.cell);
        assertEquals(port, truck.destination.building());
        for (int frame = 0; frame < 500; frame++) traffic.advance(0.05, frame * 0.05, 0, 0, 0);
        assertTrue(truck.arrived);
        assertEquals(new Cell(6, 5), truck.lane.cell);
        assertTrue(vehicles.isEmpty());
    }

    @Test
    void freightNeedsPowerAConnectedRoadAndAnOpenEntrance()
    {
        var traffic = new StreetTraffic(new Random(2));
        traffic.reset(31, 8, 8);
        var port = new Cell(7, 5);
        var shop = new Cell(7, 1);
        traffic.updateBuilding(port, ConstructionType.PORT);
        traffic.updateBuilding(shop, ConstructionType.COMMERCIAL);
        for (int col = 1; col <= 5; col++) traffic.updateRoad(new Cell(6, col), true);
        var request = Set.of(Product.FURNITURE);
        var vehicles = traffic.advance(0, 0, 0, 0, 0);
        traffic.dispatchFreight(port, request);
        assertTrue(vehicles.isEmpty());
        traffic.updateBuilding(shop, ConstructionType.COMMERCIAL, Product.FURNITURE);
        traffic.updateRoad(new Cell(6, 3), false);
        traffic.dispatchFreight(port, request);
        assertTrue(vehicles.isEmpty());
        traffic.updateRoad(new Cell(6, 3), true);
        traffic.deliveries.add(new Cell(6, 1));
        traffic.dispatchFreight(port, request);
        assertTrue(vehicles.isEmpty());
        traffic.deliveries.clear();
        traffic.dispatchFreight(port, request);
        assertEquals(1, vehicles.size());
        traffic.updateBuilding(port, ConstructionType.PARK);
        assertTrue(traffic.advance(0.1, 0, 0, 0, 0).isEmpty());
    }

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
    void shortDisconnectedStreetsStayEmptyEvenWithHomesAndPowerPlants()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 2; row < 19; row += 4)
        {
            traffic.updateBuilding(new Cell(row - 1, 1), ConstructionType.RESIDENTIAL);
            traffic.updateBuilding(new Cell(row + 1, 1), ConstructionType.RESIDENTIAL);
            traffic.updateBuilding(new Cell(row - 1, 3), ConstructionType.POWER_PLANT);
            for (int col = 1; col <= 3; col++)
            {
                traffic.updateRoad(new Cell(row, col), true);
                assertTrue(traffic.advance(0.1, 10, 3500, 0, 0).isEmpty());
            }
        }
        for (int i = 0; i < 400; i++)
            assertTrue(traffic.advance(0.1, i, 3500, 0, 0).isEmpty());
        assertNull(traffic.chase());
    }

    @Test
    void commutersPullOverWithoutDrivingThroughHomesOrFactories()
    {
        var traffic = new StreetTraffic(new Random(25));
        traffic.reset(31, 20, 20);
        for (int col = 2; col <= 5; col++) traffic.updateRoad(new Cell(3, col), true);
        Cell home = new Cell(2, 2);
        Cell factory = new Cell(4, 5);
        traffic.updateBuilding(home, ConstructionType.RESIDENTIAL);
        assertTrue(traffic.advance(0.05, 0, 80, 0, 0).isEmpty());
        traffic.updateBuilding(factory, ConstructionType.INDUSTRIAL);
        boolean toWork = false, toHome = false;
        StreetTraffic.Vehicle previous = null;
        for (int i = 0; i < 1400; i++)
        {
            var cars = traffic.advance(0.05, i * 0.05, 80, 0, 0);
            if (cars.isEmpty()) continue;
            assertEquals(1, cars.size());
            var car = cars.get(0);
            if (car != previous)
            {
                if (previous != null) assertTrue(previous.arrived);
                assertTrue(car.beyond < 0);
                assertTrue(car.starting);
                assertEquals(car.lane.a, car.position);
                assertEquals(car.lane.cell.column() == 2 ? factory : home, car.destination.building());
                previous = car;
            }
            assertTrue(Math.abs(car.position.getY() - (3 * 31 + 15)) <= 9);
            assertTrue(car.position.getX() >= 2 * 31 + 14 && car.position.getX() <= 5 * 31 + 16);
            assertEquals(car.lane.in, car.lane.out);
            if (!car.arrived) continue;
            assertEquals(1, car.progress);
            assertEquals(0, car.beyond);
            assertEquals(car.destination.street(), car.lane.cell);
            assertEquals(car.lane.d, car.position);
            toWork |= car.destination.building().equals(factory);
            toHome |= car.destination.building().equals(home);
        }
        assertTrue(toWork && toHome);
    }

    @Test
    void smallNetworkNeedsConnectedBuildingsAndReactsToDemolitionAndReset()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int col = 0; col < 12; col++) traffic.updateRoad(new Cell(3, col), true);
        traffic.updateBuilding(new Cell(2, 0), ConstructionType.RESIDENTIAL);
        var shop = new Cell(2, 11);
        traffic.updateBuilding(shop, ConstructionType.COMMERCIAL);
        var gap = new Cell(3, 5);
        assertEquals(1, traffic.advance(0.1, 0, 500, 0, 0).size());
        traffic.updateRoad(gap, false);
        assertTrue(traffic.advance(0.1, 1, 500, 0, 0).isEmpty());
        traffic.updateRoad(gap, true);
        assertEquals(1, traffic.advance(0.1, 2, 500, 0, 0).size());
        traffic.updateBuilding(shop, null);
        assertTrue(traffic.advance(0.1, 3, 500, 0, 0).isEmpty());
        traffic.reset(31, 32, 32);
        assertTrue(traffic.advance(0.1, 4, 500, 0, 0).isEmpty());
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
        trips.updateBuilding(new Cell(8, 5), ConstructionType.INDUSTRIAL);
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
    void aCarKeepsDrivingOnACircuitWithoutExitsOrBuildings()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 12, 12);
        for (int i = 2; i <= 8; i++)
        {
            traffic.updateRoad(new Cell(i, 2), true);
            traffic.updateRoad(new Cell(i, 8), true);
            traffic.updateRoad(new Cell(2, i), true);
            traffic.updateRoad(new Cell(8, i), true);
        }
        var car = traffic.advance(0.05, 200, 80, 1, 0).get(0);
        double distance = 0;
        for (int i = 0; i < 1400; i++)
        {
            var previous = car.position;
            assertTrue(traffic.advance(0.05, 200, 80, 1, 0).contains(car));
            assertFalse(car.arrived);
            assertEquals(1, car.opacity);
            double step = previous.distance(car.position);
            assertTrue(step < 2);
            distance += step;
        }
        assertTrue(distance > 2 * 24 * 31);
    }

    @Test
    void carsPassAnIntersectionAndPullOverOnlyAtARightHandEntrance()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int col = 2; col <= 14; col++) traffic.updateRoad(new Cell(5, col), true);
        traffic.updateRoad(new Cell(4, 5), true);
        var cars = traffic.advance(0, 200, 0, 1, 0);
        var car = new StreetTraffic.Vehicle(0, traffic.lane(new Cell(5, 4), Direction.EAST, Direction.EAST));
        car.opacity = 1;
        cars.add(car);
        traffic.updateBuilding(new Cell(6, 5), ConstructionType.RESIDENTIAL);
        traffic.updateBuilding(new Cell(4, 6), ConstructionType.COMMERCIAL);
        Cell shop = new Cell(6, 8);
        traffic.updateBuilding(shop, ConstructionType.COMMERCIAL);
        for (int i = 0; i < 200 && !car.arrived; i++)
        {
            assertTrue(traffic.advance(0.05, 200, 80, 1, 0).contains(car));
            assertEquals(1, car.opacity);
            if (car.lastBlock && car.progress > 0.4) traffic.updateBuilding(shop, null);
        }
        assertTrue(car.arrived);
        assertEquals(shop, car.destination.building());
        assertEquals(new Cell(5, 8), car.lane.cell);
        assertEquals(1, car.progress);
        assertEquals(5 * 31 + 26, car.position.getY(), 0.001);
        assertTrue(car.brakes > 0);
        traffic.advance(0.1, 200, 80, 1, 0);
        assertEquals(1, car.opacity);
    }

    @Test
    void extendingADeadEndBeforeArrivalKeepsTheSameCarMoving()
    {
        var traffic = new StreetTraffic(new Random(8));
        traffic.reset(31, 20, 20);
        for (int col = 0; col <= 13; col++) traffic.updateRoad(new Cell(3, col), true);
        var car = traffic.advance(0.05, 200, 80, 1, 0).get(0);
        for (int i = 0; i < 500 && !car.lastBlock; i++) traffic.advance(0.05, 200, 80, 1, 0);
        assertTrue(car.lastBlock);
        assertFalse(car.arrived);
        for (int col = 14; col <= 16; col++) traffic.updateRoad(new Cell(3, col), true);
        for (int i = 0; i < 300 && !car.arrived; i++)
            assertTrue(traffic.advance(0.05, 200, 80, 1, 0).contains(car));
        assertTrue(car.arrived);
        assertEquals(new Cell(3, 16), car.lane.cell);
    }

    @Test
    void demolitionFurtherAlongTheRouteStopsTheCarBeforeTheGap()
    {
        var traffic = new StreetTraffic(new Random(9));
        traffic.reset(31, 20, 20);
        for (int col = 0; col <= 13; col++) traffic.updateRoad(new Cell(3, col), true);
        var car = traffic.advance(0.05, 10, 80, 1, 0).get(0);
        traffic.updateRoad(new Cell(3, 5), false);
        for (int i = 1; i < 300 && !car.arrived; i++)
            traffic.advance(0.05, 10 + i * 0.05, 80, 1, 0);
        assertTrue(car.arrived);
        assertEquals(new Cell(3, 4), car.lane.cell);
    }

    @Test
    void ordinaryPatrolNeverUsesItsSiren()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 2; row < 20; row += 3)
            for (int col = 0; col < 20; col++) traffic.updateRoad(new Cell(row, col), true);

        var seen = java.util.EnumSet.noneOf(Kind.class);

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
            if (patrol != null) assertFalse(patrol.pursuing);
        }
        assertEquals(java.util.EnumSet.complementOf(java.util.EnumSet.of(Kind.FREIGHT)), seen);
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
        // La rete ha uscite reali per smaltire il traffico dopo l'ora di punta.
        for (int row = 2; row <= 22; row += 5)
            for (int col = 0; col < 32; col++) traffic.updateRoad(new Cell(row, col), true);
        for (int i = 0; i < 75; i++) traffic.advance(0.1, 20 + i * 0.1, 3250, 0, 0);
        var vehicles = traffic.advance(0.1, 27.5, 3250, 0, 0);
        assertEquals(9, vehicles.stream().filter(v -> !v.bike).count());
        assertEquals(1, vehicles.stream().filter(v -> v.bike).count());
        var daytime = vehicles.stream().filter(v -> !v.bike).toList();
        for (int i = 0; i < 20; i++) traffic.advance(0.1, 200 + i * 0.1, 3250, 1, 0);
        assertTrue(vehicles.containsAll(daytime));
        assertTrue(daytime.stream().allMatch(v -> v.opacity == 1));
        for (int i = 20; i < 800; i++) traffic.advance(0.1, 200 + i * 0.1, 3250, 1, 0);
        assertTrue(daytime.stream().allMatch(v -> v.beyond > v.kind.halfLength));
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
        for (int col = 0; col < 5; col++) traffic.updateRoad(new Cell(2, col), true);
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
