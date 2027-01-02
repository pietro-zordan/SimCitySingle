package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Vehicle;
import GUI.StreetTraffic.Kind;
import model.Product;
import java.util.Set;
import controller.Controller;
import model.ConstructionType;
import model.FireStation;
import model.Grid;
import model.Port;
import model.Residential;
import model.Road;
import model.Traffic;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TrafficAnimationTest
{
    private void street(StreetTraffic traffic, int row, int load)
    {
        for (int col = 1; col <= 13; col++)
        {
            var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, load);
            traffic.updateRoad(new Cell(row, col), true, state);
        }
    }

    @Test
    void freeTurnsKeepMovingSmoothlyAcrossTileBoundaries()
    {
        for (var kind : Road.Kind.values())
        {
            for (boolean right : new boolean[]{true, false})
            {
                var game = new Controller(new Grid(), new StandardPolicy(), 100000, 0, 0);
                for (int c = 6; c <= 18; c++) game.placeRoad(kind, 8, c, Road.Axis.HORIZONTAL);
                for (int r = right ? 1 : 8 + kind.width(); r <= (right ? 7 : 18); r++)
                    game.placeRoad(kind, r, 6, Road.Axis.VERTICAL);
                var traffic = new StreetTraffic(new Random(5));
                traffic.reset(31, 20, 20);
                for (int r = 0; r < 20; r++)
                    for (int c = 0; c < 20; c++)
                    {
                        var state = game.getCellState(r, c);
                        if (state.roadKind() != null) traffic.updateRoad(new Cell(r, c), true, state);
                    }
                var vehicles = traffic.advance(0, 0, 0, 1, 0);
                var car = new Vehicle(0, traffic.lane(new Cell(8, 17), Direction.WEST, Direction.WEST));
                vehicles.add(car);
                car.opacity = 1;
                double cruise = car.lane.speed * car.kind.speed;
                double speed = cruise;
                boolean turned = false;
                for (int frame = 0; frame < 1000 && !car.arrived; frame++)
                {
                    var previous = car.position;
                    traffic.advance(0.05, 200, 80, 1, 0);
                    if (car.lastBlock) continue;
                    var delta = car.position.subtract(previous);
                    assertTrue(delta.getX() <= 0.001);
                    assertTrue(delta.getY() * (right ? -1 : 1) >= -0.001);
                    double current = delta.magnitude() / 0.05;
                    assertTrue(current >= 0.64 * cruise && current <= cruise + 0.01, kind.name());
                    assertTrue(Math.abs(current - speed) <= 2.15, kind.name());
                    speed = current;
                    if (car.lane.bend != null || car.lane.in != car.lane.out) turned = true;
                }
                assertTrue(turned && car.arrived);
                assertEquals(right ? 1 : 18, car.lane.cell.row());
            }
        }
    }

    @Test
    void aQueueIsNotTheEndOfTheRoad()
    {
        var traffic = new StreetTraffic(new Random(7));
        traffic.reset(31, 20, 20);
        for (int col = 0; col <= 16; col++)
        {
            var road = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, col == 8 ? 220 : 0);
            traffic.updateRoad(new Cell(4, col), true, road);
        }
        var car = traffic.advance(0.05, 200, 80, 1, 0).get(0);
        for (int i = 0; i < 1200 && !car.arrived; i++)
        {
            assertTrue(traffic.advance(0.05, 200, 80, 1, 0).contains(car));
            assertEquals(1, car.opacity);
        }
        assertTrue(car.arrived);
        assertEquals(new Cell(4, 16), car.lane.cell);
    }

    @Test
    void conflictingTurnsDoNotPermanentlyReserveAnEmptyIntersection()
    {
        StreetTraffic traffic = new StreetTraffic(new Random(1));
        traffic.reset(31, 20, 20);
        var road = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 65);
        for (int r = 0; r < 20; r++)
            for (int c = 0; c < 20; c++)
            {
                if (r == 9 || c == 10) traffic.updateRoad(new Cell(r, c), true, road);
                else traffic.updateBuilding(new Cell(r, c),
                        r % 2 == 0 ? ConstructionType.RESIDENTIAL : ConstructionType.INDUSTRIAL);
            }
        int crossings = 0;
        Set<Vehicle> inside = new java.util.HashSet<>();
        for (int frame = 0; frame < 3600; frame++)
        {
            for (Vehicle v : traffic.advance(0.05, 210 + frame * 0.05, 1600, 0.8, 0))
            {
                assertTrue(v.waiting < 20);
                if (!v.lane.cell.equals(new Cell(9, 10))) inside.remove(v);
                else if (inside.add(v) && frame > 2400) crossings++;
            }
        }
        assertTrue(crossings > 5);
    }

    @Test
    void queueUsesBothLanesAndClearsByFinishingTrips()
    {
        var traffic = new StreetTraffic(new Random(25));
        traffic.reset(31, 10, 15);
        street(traffic, 3, 170);
        traffic.updateBuilding(new Cell(3, 0), ConstructionType.RESIDENTIAL);
        traffic.updateBuilding(new Cell(3, 14), ConstructionType.INDUSTRIAL);
        int peak = 0;
        boolean braking = false;
        for (int frame = 0; frame < 1000; frame++)
        {
            var cars = traffic.advance(0.05, 45 + frame * 0.05, 350, 0, 0);
            peak = Math.max(peak, cars.size());
            for (Vehicle car : cars)
            {
                if (!car.bike && car.brakes > 0 && car.beyond == 0) braking = true;
                for (Vehicle other : cars)
                {
                    if (car == other || car.beyond != 0 || other.beyond != 0) continue;
                    double distance = car.position.distance(other.position);
                    if (car.lane.out == other.lane.out) assertTrue(distance >= 17);
                    else assertTrue(distance >= 9);
                }
            }
        }
        assertTrue(peak > StreetTraffic.MAX_CARS);
        assertTrue(braking);
        var cars = traffic.advance(0, 95, 350, 0, 0);
        var queued = cars.stream().filter(v -> v.destination != null && !v.arrived).toList();
        assertFalse(queued.isEmpty());
        street(traffic, 3, 20);
        traffic.advance(0.05, 95.05, 350, 0, 0);
        assertTrue(cars.containsAll(queued));
        for (int i = 2; i < 1000; i++) traffic.advance(0.05, 95 + i * 0.05, 350, 0, 0);
        assertTrue(queued.stream().allMatch(v -> v.arrived));
        // Anche le auto ordinarie ora hanno una destinazione. Restano solo loro e la bici.
        assertTrue(cars.stream().noneMatch(queued::contains));
        assertTrue(cars.stream().allMatch(v -> v.id <= StreetTraffic.MAX_CARS));
    }

    private void avenue(StreetTraffic traffic, int row, int load, Road.Kind kind)
    {
        for (int col = 0; col < 20; col++)
        {
            var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, kind, load);
            traffic.updateRoad(new Cell(row, col), true, state);
        }
    }

    @Test
    void changingTrafficAndRebuildingRoutesNeverInsertCarsBetweenQueues()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        traffic.allowChase(false);
        avenue(traffic, 7, 95, Road.Kind.CLASSIC);
        var seen = new java.util.HashSet<>(traffic.advance(0.05, 45, 1600, 1, 0));
        assertFalse(seen.isEmpty());
        var entries = java.util.EnumSet.noneOf(Direction.class);
        double time = 45;
        for (int load : new int[]{230, 260, 235, 65})
        {
            avenue(traffic, 7, load, Road.Kind.CLASSIC);
            for (int row = 0; row < 20; row++)
            {
                var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                        ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, load);
                traffic.updateRoad(new Cell(row, 9), true, state);
            }
            for (int frame = 0; frame < 500; frame++)
            {
                time += 0.05;
                for (Vehicle v : traffic.advance(0.05, time, 1600, 1, 0))
                {
                    if (!seen.add(v)) continue;
                    assertTrue(v.beyond < 0, "Veicolo apparso in strada " + v.lane.cell);
                    assertTrue(traffic.gateway(v.lane.cell, v.lane.in.opposite()));
                    if (load > 150) entries.add(v.lane.in);
                }
            }
        }
        assertEquals(java.util.EnumSet.allOf(Direction.class), entries);
    }

    @Test
    void blockedStreetFeedsBothQueuesOnlyFromTheTwoBuildings()
    {
        var traffic = new StreetTraffic(new Random(25));
        traffic.reset(31, 10, 15);
        street(traffic, 3, 170);
        Cell home = new Cell(3, 0);
        Cell factory = new Cell(3, 14);
        traffic.updateBuilding(home, ConstructionType.RESIDENTIAL);
        traffic.updateBuilding(factory, ConstructionType.INDUSTRIAL);
        var seen = new java.util.HashSet<>(traffic.advance(0.05, 45, 350, 0, 0));
        var origins = new java.util.HashSet<Cell>();
        for (int frame = 1; frame <= 600; frame++)
        {
            if (frame == 300) street(traffic, 3, 250);
            for (Vehicle v : traffic.advance(0.05, 45 + frame * 0.05, 350, 0, 0))
            {
                if (!seen.add(v)) continue;
                assertTrue(v.starting && v.beyond < 0);
                Cell origin = v.lane.cell.next(v.lane.in.opposite());
                origins.add(origin);
                assertEquals(origin.equals(home) ? factory : home, v.destination.building());
            }
        }
        assertEquals(Set.of(home, factory), origins);
    }

    @Test
    void saturatedCarsCreepInBothDirectionsAndSpeedUpAfterTheQueueClears()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        avenue(traffic, 2, 151, Road.Kind.CLASSIC);
        avenue(traffic, 5, 150, Road.Kind.CLASSIC);
        avenue(traffic, 8, 151, Road.Kind.FOUR_LANES);
        var cars = traffic.advance(0.05, 40, 350, 1, 0);
        int dense = 0;
        double denseDistance = 0;
        int slow = 0, fast = 0;
        double slowDistance = 0, fastDistance = 0;
        for (int i = 1; i <= 800; i++)
        {
            var previous = new java.util.HashMap<Vehicle, javafx.geometry.Point2D>();
            for (Vehicle car : cars) previous.put(car, car.position);
            traffic.advance(0.05, 40 + i * 0.05, 350, 1, 0);
            for (Vehicle car : cars)
            {
                if (!previous.containsKey(car) || car.beyond != 0) continue;
                double step = previous.get(car).distance(car.position);
                assertTrue(step < 2);
                if (car.lane.cell.row() == 2)
                {
                    if (car.lane.cell.column() > 0 && car.lane.cell.column() < 19)
                    {
                        dense++;
                        denseDistance += step;
                        assertTrue((car.position.getX() - previous.get(car).getX()) * car.lane.out.dx >= 0);
                    }
                    continue;
                }
                if (car.lane.cell.row() == 5)
                {
                    slow++;
                    slowDistance += step;
                }
                else
                {
                    fast++;
                    fastDistance += step;
                }
            }
        }
        assertTrue(fast > 0 && slow > fast && dense > slow);
        assertTrue(denseDistance > 0 && denseDistance / dense < slowDistance / slow);
        assertTrue(slowDistance / slow < fastDistance / fast);
        var before = new java.util.HashMap<Vehicle, javafx.geometry.Point2D>();
        for (Vehicle car : cars)
            if (car.lane.cell.row() == 2 && car.lane.cell.column() >= 3 && car.lane.cell.column() <= 16)
                before.put(car, car.position);
        avenue(traffic, 2, 25, Road.Kind.CLASSIC);
        for (int i = 1; i <= 40; i++) traffic.advance(0.05, 80 + i * 0.05, 350, 1, 0);
        assertTrue(cars.containsAll(before.keySet()));
        assertTrue(before.entrySet().stream().anyMatch(e -> e.getValue().distance(e.getKey().position) > 8));
    }

    @Test
    void sixBusyTilesBetweenJunctionsKeepTwoContinuousQueues()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 3; row < 20; row += 4) avenue(traffic, row, 300, Road.Kind.CLASSIC);
        for (int row = 0; row < 20; row++)
        {
            for (int col : new int[]{2, 9})
            {
                var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                        ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 300);
                traffic.updateRoad(new Cell(row, col), true, state);
            }
        }
        // Segui la sezione interna anche dopo il passaggio delle auto iniziali.
        var east = new java.util.HashSet<Vehicle>();
        var west = new java.util.HashSet<Vehicle>();
        for (int frame = 0; frame < 2400; frame++)
        {
            var cars = traffic.advance(0.05, 45 + frame * 0.05, 1600, 1, 0);
            if (frame % 20 != 0) continue;
            for (Direction dir : new Direction[]{Direction.EAST, Direction.WEST})
            {
                var lane = cars.stream().filter(v -> v.lane.cell.row() == 7 && v.lane.out == dir
                        && v.lane.cell.column() >= 3 && v.lane.cell.column() <= 8).toList();
                assertTrue(lane.size() >= 7, "Fila incompleta " + dir + " al frame " + frame);
                var positions = lane.stream().mapToDouble(v -> v.position.getX()).sorted().toArray();
                for (int i = 1; i < positions.length; i++)
                {
                    double distance = positions[i] - positions[i-1];
                    assertTrue(distance >= 17 && distance < 55, "Distanza in fila " + distance);
                }
                if (frame == 0) continue;
                for (Vehicle car : lane)
                {
                    if (car.lane.cell.column() != 6) continue;
                    if (dir == Direction.EAST) east.add(car);
                    else west.add(car);
                }
            }
        }
        assertTrue(east.size() >= 4 && west.size() >= 4);
    }

    @Test
    void aFullNetworkStillLeavesRoomForMovingTrafficAndHasNoCarsWithoutResidents()
    {
        var traffic = new StreetTraffic(new Random(8));
        traffic.reset(31, 20, 20);
        for (int row = 1; row < 17; row += 2) avenue(traffic, row, 220, Road.Kind.CLASSIC);
        avenue(traffic, 19, 95, Road.Kind.CLASSIC);
        assertTrue(traffic.advance(0.05, 45, 0, 1, 0).isEmpty());
        var cars = traffic.advance(0.05, 45.05, 1600, 1, 0);
        // Il campione dipende dalla lunghezza delle code e non da un limite globale.
        for (int row = 1; row < 17; row += 2)
        {
            int r = row;
            assertTrue(cars.stream().filter(v -> v.lane.cell.row() == r).count() >= 50);
        }
        assertTrue(cars.size() < 1600);
        assertTrue(cars.stream().anyMatch(v -> v.lane.cell.row() == 19));
        assertTrue(cars.stream().anyMatch(v -> v.lane.cell.row() != 19));
        var leaving = java.util.List.copyOf(cars);
        for (int i = 1; i <= 30; i++) traffic.advance(0.05, 45.05 + i * 0.05, 0, 1, 0);
        assertFalse(cars.isEmpty());
        assertTrue(cars.stream().allMatch(v -> v.opacity == 1));
        for (int row = 1; row <= 19; row += 2) avenue(traffic, row, 0, Road.Kind.CLASSIC);
        for (int i = 0; i < 800 && !cars.isEmpty(); i++) traffic.advance(0.1, 47 + i * 0.1, 0, 1, 0);
        assertTrue(cars.isEmpty());
        assertTrue(leaving.stream().allMatch(v -> v.beyond > v.kind.halfLength));
    }

    @Test
    void mixedQueuesRespectVehicleLengthsAndWeather()
    {
        for (int load : new int[]{140, 300})
        {
            var traffic = new StreetTraffic(new Random(25));
            traffic.reset(31, 20, 20);
            avenue(traffic, 8, load, Road.Kind.CLASSIC);
            var vehicles = traffic.advance(0.05, 45, 1600, 0, 0);
            var seen = java.util.EnumSet.noneOf(Kind.class);
            for (int i = 0; i < 600; i++)
            {
                traffic.advance(0.05, 45 + i * 0.05, 1600, 0, 0);
                for (Kind kind : new Kind[]{Kind.BUS, Kind.POLICE, Kind.BIKE})
                    assertTrue(vehicles.stream().filter(v -> v.kind == kind).count() <= 1);
                for (Vehicle v : vehicles)
                {
                    if (v.beyond != 0) continue;
                    if (v.id > StreetTraffic.MAX_CARS || v.bike) seen.add(v.kind);
                    for (Vehicle other : vehicles)
                    {
                        if (other == v || other.beyond != 0 || other.lane.out != v.lane.out) continue;
                        assertTrue(v.position.distance(other.position) >= v.kind.halfLength + other.kind.halfLength + 2);
                    }
                }
            }
            assertTrue(seen.containsAll(Set.of(Kind.CAR, Kind.SPORT, Kind.BUS, Kind.POLICE)), seen.toString());
            if (load == 300) assertTrue(seen.contains(Kind.BIKE));
            assertFalse(seen.contains(Kind.FREIGHT));
            traffic.reset(31, 20, 20);
            avenue(traffic, 8, load, Road.Kind.CLASSIC);
            assertFalse(traffic.advance(0.05, 45, 1600, 0, 1).stream().anyMatch(v -> v.bike));
        }
    }

    @Test
    void freightCanJoinAFullQueueFromEitherSideAndReachThePort()
    {
        for (int row : new int[]{7, 9})
        {
            var traffic = new StreetTraffic(new Random(5));
            traffic.reset(31, 20, 20);
            avenue(traffic, 8, 300, Road.Kind.CLASSIC);
            var port = new Cell(9, 12);
            traffic.updateBuilding(port, ConstructionType.PORT);
            traffic.updateBuilding(new Cell(row, 6), ConstructionType.COMMERCIAL, Product.GROCERIES);
            var vehicles = traffic.advance(0.05, 0, 1000, 1, 0);
            assertFalse(traffic.availableForTruck(new Cell(8, 6)));
            traffic.dispatchFreight(port, Set.of(Product.GROCERIES));
            traffic.dispatchFreight(port, Set.of(Product.GROCERIES));
            var trucks = vehicles.stream().filter(v -> v.kind == Kind.FREIGHT).toList();
            assertEquals(1, trucks.size());
            var truck = trucks.get(0);
            assertEquals(Product.GROCERIES, truck.cargo);
            for (int i = 1; i < 4000 && !truck.arrived; i++)
                traffic.advance(0.05, i * 0.05, 1000, 1, 0);
            assertTrue(truck.arrived);
            assertEquals(port, truck.destination.building());
        }
    }

    @Test
    void freightCanCrossBothQueuesAndThreeBusyJunctionsWithoutGridlock()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        traffic.allowChase(false);
        avenue(traffic, 18, 200, Road.Kind.CLASSIC);
        var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 200);
        for (int col : new int[]{5, 9, 15})
            for (int row = 0; row < 20; row++) traffic.updateRoad(new Cell(row, col), true, state);
        Cell port = new Cell(19, 12);
        traffic.updateBuilding(port, ConstructionType.PORT);
        traffic.updateBuilding(new Cell(17, 3), ConstructionType.COMMERCIAL, Product.GROCERIES);
        var cars = traffic.advance(0.05, 45, 1600, 1, 0);
        var truck = traffic.dispatchFreight(port, Set.of(Product.GROCERIES));
        assertNotNull(truck);
        for (int frame = 1; frame <= 12000 && !truck.arrived; frame++)
        {
            traffic.advance(0.05, 45 + frame * 0.05, 1600, 1, 0);
            assertTrue(cars.contains(truck));
            if (truck.beyond == 0)
                for (Vehicle car : cars)
                    if (car != truck && car.beyond == 0) assertTrue(car.position.distance(truck.position) >= 9);
        }
        assertTrue(truck.arrived);
        assertEquals(port, truck.destination.building());
    }

    @Test
    void sideStreetOnABendKeepsBothTrafficDirectionsConnected()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        var busy = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 210);
        for (int col = 3; col <= 15; col++) traffic.updateRoad(new Cell(7, col), true, busy);
        for (int row = 4; row < 7; row++) traffic.updateRoad(new Cell(row, 15), true, busy);
        traffic.updateRoad(new Cell(8, 15), true);
        Cell home = new Cell(7, 2);
        Cell casino = new Cell(3, 15);
        traffic.updateBuilding(home, ConstructionType.RESIDENTIAL);
        traffic.updateBuilding(casino, ConstructionType.CASINO);
        var turns = java.util.EnumSet.noneOf(Direction.class);
        var seen = new java.util.HashSet<Vehicle>();
        for (int frame = 0; frame < 2400; frame++)
        {
            for (Vehicle v : traffic.advance(0.05, 45 + frame * 0.05, 150, 1, 0))
            {
                if (seen.add(v) && frame > 0) assertTrue(v.starting && v.beyond < 0);
                if (v.lane.cell.equals(new Cell(7, 15))) turns.add(v.lane.out);
            }
        }
        assertEquals(Set.of(Direction.NORTH, Direction.WEST), turns);
        assertTrue(seen.stream().anyMatch(v -> v.arrived && v.destination.building().equals(home)));
        assertTrue(seen.stream().anyMatch(v -> v.arrived && v.destination.building().equals(casino)));
    }

    @Test
    void closingADestinationOrBreakingARoadPreservesVisibleTripsOnIntactTiles()
    {
        for (boolean demolition : new boolean[]{false, true})
        {
            var traffic = new StreetTraffic(new Random(25));
            traffic.reset(31, 20, 20);
            street(traffic, 3, 180);
            Cell factory = new Cell(3, 14);
            Cell gap = new Cell(3, 9);
            Cell shop = new Cell(4, 13);
            traffic.updateBuilding(new Cell(3, 0), ConstructionType.RESIDENTIAL);
            traffic.updateBuilding(factory, ConstructionType.INDUSTRIAL);
            var cars = traffic.advance(0.05, 45, 350, 1, 0);
            for (int i = 0; i < 200; i++) traffic.advance(0.05, 45 + i * 0.05, 350, 1, 0);
            var before = cars.stream().filter(v -> v.beyond == 0 && !v.arrived
                    && (!demolition || !v.lane.cell.equals(gap))).toList();
            var approaching = before.stream().filter(v -> v.lane.cell.column() < 6
                    && v.lane.out == Direction.EAST).toList();
            assertFalse(approaching.isEmpty());
            if (demolition)
            {
                traffic.updateRoad(gap, false);
                for (int col = 7; col <= 11; col++) traffic.updateRoad(new Cell(4, col), true);
            }
            else
            {
                traffic.updateBuilding(factory, null);
                traffic.updateBuilding(shop, ConstructionType.COMMERCIAL);
            }
            var positions = before.stream().map(v -> v.position).toList();
            traffic.advance(0, 55, 350, 1, 0);
            assertTrue(cars.containsAll(before));
            assertEquals(positions, before.stream().map(v -> v.position).toList());
            for (Vehicle car : approaching)
                assertEquals(demolition ? factory : shop, car.destination.building());
            for (int col = 1; col <= 13; col++)
                if (!demolition || col != gap.column()) traffic.updateRoad(new Cell(3, col), true);
            for (int i = 0; i < 4000 && before.stream().anyMatch(v -> !v.arrived); i++)
            {
                traffic.advance(0.05, 55 + i * 0.05, 350, 1, 0);
                if (demolition) assertTrue(cars.stream().noneMatch(v -> v.lane.cell.equals(gap)));
            }
            assertTrue(before.stream().allMatch(v -> v.arrived));
        }
    }

    @Test
    void crowdedCasinoKeepsBothLanesOpenDuringVipNight()
    {
        var traffic = new StreetTraffic(new Random(2));
        traffic.reset(31, 20, 20);
        avenue(traffic, 8, 300, Road.Kind.CLASSIC);
        var vip = new VipNight(traffic);
        vip.update(new Cell(7, 6), true);
        traffic.advance(0.05, 45, 1600, 1, 0);
        assertTrue(vip.launch(45));
        assertEquals(Set.of(new Cell(8, 6)), traffic.curbs);
        assertTrue(traffic.deliveries.isEmpty());
        vip.advance(45 + VipNight.DURATION);
        assertTrue(traffic.curbs.isEmpty());
    }

    @Test
    void shuttleWaitsInLineAndUnloadsAfterTheShipLeaves()
    {
        var traffic = new StreetTraffic(new Random(2));
        traffic.reset(31, 20, 20);
        avenue(traffic, 8, 300, Road.Kind.CLASSIC);
        var port = new Cell(9, 6);
        var casino = new Cell(9, 11);
        var shuttle = new CruiseShuttle(traffic, casino::equals);
        var vehicles = traffic.advance(0.05, 0, 1600, 1, 0);
        boolean reached = false;
        for (int i = 0; i < 4800; i++)
        {
            double now = i * 0.05;
            boolean docked = now < CruiseShip.AFTER_DOCKING;
            shuttle.update(now, docked ? port : null, docked ? 0 : Double.NaN);
            traffic.advance(0.05, now, 1600, 1, 0);
            if (i == 600) assertTrue(shuttle.onRoad());
            if (vehicles.stream().anyMatch(v -> shuttle.driving(v) && v.arrived))
                reached = shuttle.arrivingAt(9, 11);
            if (!shuttle.active()) break;
        }
        assertTrue(reached);
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test
    void sameVehicleWaitsAtAnOccupiedJunctionUntilTheQueueMoves()
    {
        for (int load : new int[]{140, 300, 60})
        {
            var traffic = new StreetTraffic(new Random(5));
            traffic.reset(31, 20, 20);
            var crossing = new Cell(8, 8);
            var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, load);
            traffic.updateRoad(crossing, true, state);
            for (Direction side : Direction.values()) traffic.updateRoad(crossing.next(side), true, state);
            var vehicles = traffic.advance(0, 0, 1200, 1, 0);
            // Una consegna occupa l'uscita a sud. Il primo mezzo ha già impegnato
            // il centro dell'incrocio e impedisce al secondo di attraversarlo.
            var south = new Vehicle(0, traffic.lane(crossing, Direction.SOUTH, Direction.SOUTH));
            south.progress = 0.53;
            south.position = south.lane.point(south.progress);
            south.opacity = 1;
            var west = new Vehicle(1, traffic.lane(crossing, Direction.WEST, Direction.WEST));
            west.opacity = 1;
            vehicles.add(south);
            vehicles.add(west);
            traffic.deliveries.add(crossing.next(Direction.SOUTH));
            for (int frame = 1; frame <= 700; frame++)
            {
                traffic.advance(0.05, frame * 0.05, 1200, 1, 0);
                assertTrue(vehicles.contains(west));
                assertEquals(1, west.opacity, "Scomparsa in coda al frame " + frame + " con carico " + load);
            }
            assertEquals(crossing, west.lane.cell);
            traffic.deliveries.clear();
            for (int frame = 1; frame <= 500 && !west.arrived; frame++)
                traffic.advance(0.05, 35 + frame * 0.05, 1200, 1, 0);
            assertTrue(west.arrived);
            assertEquals(crossing.next(Direction.WEST), west.lane.cell);
        }
    }

    private StreetTraffic dividedRoad(Road.Kind start, Road.Kind end, boolean vertical, int percent)
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        traffic.allowChase(false);
        for (int i = 0; i < 20; i++)
        {
            var kind = i < 10 ? start : end;
            int row = vertical ? i : 5, column = vertical ? 5 : i;
            for (int strip = 0; strip < kind.width(); strip++)
            {
                var axis = vertical ? Road.Axis.VERTICAL : Road.Axis.HORIZONTAL;
                var section = new Road.Section(axis, row, column, kind.width(), strip);
                var state = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                        ConstructionType.ROAD, null, null, kind, kind.capacity * percent / 100, section, 0, 0, 0);
                traffic.updateRoad(new Cell(vertical ? row : row + strip, vertical ? column + strip : column), true, state);
            }
        }
        return traffic;
    }

    @Test
    void wideRoadsUseEveryLaneInBothDirectionsAndHaveDifferentCruisingSpeeds()
    {
        double previous = 32;
        for (var kind : new Road.Kind[]{Road.Kind.EXPRESSWAY, Road.Kind.MOTORWAY})
        {
            for (boolean vertical : new boolean[]{false, true})
            {
                var traffic = dividedRoad(kind, kind, vertical, 170);
                var cars = traffic.advance(0.05, 0, 1600, 1, 0);
                Direction forward = vertical ? Direction.SOUTH : Direction.EAST;
                for (Direction direction : new Direction[]{forward, forward.opposite()})
                {
                    long count = cars.stream().filter(v -> v.lane.out == direction)
                            .map(v -> v.lane.track).distinct().count();
                    assertEquals(kind.width(), count);
                }
                double speed = traffic.lane(new Cell(5, 5), forward, forward).speed;
                assertTrue(speed > previous);
                if (vertical) previous = speed;
            }
        }
    }

    @Test
    void overtakingAndMergingKeepCarsSeparateAndAllowReturningToTheRight()
    {
        for (var end : new Road.Kind[]{Road.Kind.MOTORWAY, Road.Kind.EXPRESSWAY})
        {
            var traffic = dividedRoad(Road.Kind.MOTORWAY, end, false, 95);
            var overtaking = new java.util.HashSet<Vehicle>();
            boolean returned = false;
            var previous = new java.util.HashMap<Vehicle, javafx.geometry.Point2D>();
            for (int frame = 0; frame < 800; frame++)
            {
                var cars = traffic.advance(0.05, frame * 0.05, 1600, 1, 0);
                for (Vehicle car : cars)
                {
                    if (car.beyond != 0 || car.opacity < 0.5) continue;
                    if (car.lane.track > car.lane.firstTrack) overtaking.add(car);
                    if (car.lane.track < car.lane.firstTrack && overtaking.contains(car)) returned = true;
                    assertTrue(car.waiting < 10);
                    if (previous.containsKey(car)) assertTrue(previous.get(car).distance(car.position) < 3.6);
                    for (Vehicle other : cars)
                        if (other != car && other.beyond == 0 && other.opacity >= 0.5)
                            assertTrue(car.position.distance(other.position) >= 9);
                }
                previous.clear();
                for (Vehicle car : cars) previous.put(car, car.position);
            }
            assertTrue(returned);
        }
    }

    @Test
    void fourLaneRoadUsesTwoSeparateLanesInEachDirection()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        avenue(traffic, 5, 500, Road.Kind.FOUR_LANES);
        var cars = traffic.advance(0.05, 45, 1600, 1, 0);
        for (Direction side : new Direction[]{Direction.EAST, Direction.WEST})
        {
            assertEquals(2, cars.stream().filter(v -> v.lane.out == side).map(v -> v.lane.track).distinct().count());
            for (Vehicle car : cars)
            {
                assertTrue(car.lane.compact);
                for (Vehicle other : cars)
                    if (other != car) assertTrue(other.position.distance(car.position) >= 5.4);
            }
        }
    }

    @Test
    void fullQueueFollowsConsecutiveBendsAndLetsFreightReachTheDock()
    {
        var traffic = new StreetTraffic(new Random(1));
        traffic.reset(31, 20, 20);
        var port = new Cell(0, 5);
        var shop = new Cell(5, 7);
        traffic.updateBuilding(port, ConstructionType.PORT);
        traffic.updateBuilding(shop, ConstructionType.COMMERCIAL, Product.CLOTHING);
        var route = java.util.List.of(new Cell(1, 5), new Cell(2, 5), new Cell(2, 6),
                new Cell(3, 6), new Cell(3, 7), new Cell(4, 7));
        for (Cell road : route)
            traffic.updateRoad(road, true, new Controller.CellState(false, ConstructionType.ROAD, false, true,
                    false, ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, 170));
        var cars = traffic.advance(0.05, 45, 50, 1, 0);
        assertTrue(cars.size() >= 4);
        assertTrue(cars.stream().anyMatch(v -> v.lane.out == Direction.WEST));
        assertTrue(cars.stream().anyMatch(v -> v.lane.out == Direction.EAST));
        var truck = traffic.dispatchFreight(port, Set.of(Product.CLOTHING));
        assertNotNull(truck);
        var visited = new java.util.HashSet<Cell>();
        for (int i = 0; i < 4000 && !truck.arrived; i++)
        {
            visited.add(truck.lane.cell);
            traffic.advance(0.05, 45 + i * 0.05, 50, 1, 0);
            for (Vehicle car : cars)
                if (car != truck && car.beyond == 0 && truck.beyond == 0)
                    assertTrue(truck.position.distance(car.position) >= 9);
        }
        assertTrue(truck.arrived);
        assertTrue(visited.containsAll(route));
        assertEquals(port, truck.destination.building());
    }

    @Test
    void localCommutesFollowOccupancyAtBothEndsOfTheTrip()
    {
        var trips = new StreetTrips(Set.of());
        var home = new StreetTrips.Entrance(new Cell(5, 1), Direction.NORTH);
        var empty = new StreetTrips.Entrance(new Cell(5, 2), Direction.NORTH);
        var factory = new StreetTrips.Entrance(new Cell(5, 6), Direction.SOUTH);
        var small = new StreetTrips.Entrance(new Cell(5, 7), Direction.SOUTH);
        trips.setPeople(home.building(), 50);
        trips.setPeople(empty.building(), 5);
        trips.setPeople(factory.building(), 100);
        trips.setPeople(small.building(), 10);
        var paths = new java.util.ArrayList<StreetTrips.Trip>();
        for (var start : java.util.List.of(home, empty))
            for (var end : java.util.List.of(factory, small))
                paths.add(new StreetTrips.Trip(start, end, java.util.List.of(Direction.EAST)));
        var random = new Random(11);
        int busy = 0;
        for (int i = 0; i < 1000; i++)
            if (trips.commute(paths, random) == paths.get(0)) busy++;
        assertTrue(busy > 750 && busy < 900);
    }

    @Test
    void blackoutRemovesDestinationsAndLowOccupancyDimsTheWindows()
    {
        var life = new CityLife();
        life.reset(619, 619, 31);
        for (int i = 1; i <= 6; i++) life.traffic.updateRoad(new Cell(3, i), true);
        life.traffic.updateBuilding(new Cell(2, 6), ConstructionType.INDUSTRIAL);
        for (boolean powered : new boolean[]{false, true})
        {
            var state = new Controller.CellState(false, ConstructionType.RESIDENTIAL, false, powered, false,
                    ConstructionType.RESIDENTIAL, null, null, null, 0, null, 0, 0, 0, 5);
            life.updateCell(31, 62, 2, 1, state);
            var cars = life.traffic.advance(0.05, 45, 50, 1, 0);
            assertEquals(powered, !cars.isEmpty());
            assertEquals(powered ? 0.1 : 0, state.activity());
        }
        assertEquals(0, CityLife.windowLight(2, 1, 10, 0.1));
        assertTrue(CityLife.windowLight(0, 0, 5, 1) > CityLife.windowLight(0, 0, 5, 0.1));
    }

    @Test
    void firefightersCannotCrossTheMedianToReachAnOppositeBuilding()
    {
        var grid = new Grid();
        for (int col = 1; col < 15; col++)
            grid.restoreConstruction(new Road(Road.Kind.MOTORWAY, Road.Axis.HORIZONTAL), 6, col);
        grid.restoreConstruction(new FireStation(), 5, 4);
        grid.restoreConstruction(new Residential(), 9, 10);
        grid.restoreConstruction(new Residential(), 5, 10);
        assertTrue(FireStation.route(grid, grid.getCell(9, 10), Set.of()).isEmpty());
        assertFalse(FireStation.route(grid, grid.getCell(5, 10), Set.of()).isEmpty());
    }

    private Controller response()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new FireStation(), 3, 0);
        for (int col = 1; col <= 13; col++) grid.restoreConstruction(new Road(), 3, col);
        grid.restoreConstruction(new Port(), 2, 7);
        grid.restoreConstruction(new Residential(), 3, 14);
        var game = new Controller(grid, new StandardPolicy(), 5000, 120, 0);
        assertTrue(game.igniteFromLightning(3, 14));
        return game;
    }

    @Test
    void fireEngineIsDelayedOnApproachButNotByTheOppositeQueue()
    {
        var game = response();
        var route = game.fireRoutes().get(0);
        var engine = new FireEngine(route, 0, game);
        var clear = new FireEngine(route, 0);
        double usual = -clear.parked(0);
        assertTrue(game.getCellState(3, 7).traffic() > 150);
        double extra = 0;
        for (int col = 1; col <= 13; col++)
        {
            var road = game.getCellState(3, col);
            if (col < 7) assertTrue(road.queues().east() > 0);
            if (col > 7)
            {
                assertTrue(road.queues().west() > 0);
                assertEquals(road.traffic(), road.trafficToward(0, 1));
            }
            extra += 1 - Traffic.level(road.trafficToward(0, 1), road.roadKind().capacity).speed;
        }
        assertTrue(extra > 0.70);
        assertEquals(usual + usual / 13 * extra, -engine.parked(0), 0.0001);
        double previous = 0;
        for (double t = 0; t < 6; t += 0.01)
        {
            double current = engine.distance(t);
            assertTrue(current >= previous && current - previous < 0.05);
            previous = current;
        }
        assertEquals(13, previous);
    }

    @Test
    void fireEngineReactsToCongestionAndRecoveryMidTripWithoutJumping()
    {
        var game = response();
        var engine = new FireEngine(game.fireRoutes().get(0), 0, game);
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 10, 15);
        street(traffic, 3, 10);
        engine.watchTraffic(traffic);
        double start = engine.distance(0.7);
        double before = engine.distance(1);
        street(traffic, 3, 300);
        assertEquals(before, engine.distance(1));
        double blocked = engine.distance(1.3);
        street(traffic, 3, 10);
        assertEquals(blocked, engine.distance(1.3));
        double after = engine.distance(1.6);
        assertTrue(blocked > before);
        assertTrue(before - start > 1.5 * (blocked - before));
        assertEquals(before - start, after - blocked, 0.001);
        assertTrue(engine.parked(6) > 0);
    }

    @Test
    void fireEngineFollowsTheCarAheadUntilItPullsOver()
    {
        var game = response();
        var route = game.fireRoutes().get(0);
        var engine = new FireEngine(route, 0, game);
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 10, 15);
        street(traffic, 3, 10);
        street(traffic, 4, 10);
        var cars = traffic.advance(0, 0, 0, 0, 0);
        engine.watchTraffic(traffic);
        double start = engine.distance(0.8);
        var parallel = new Vehicle(1, traffic.lane(new Cell(4, 4), Direction.EAST, Direction.EAST));
        parallel.opacity = 1;
        cars.add(parallel);
        double before = engine.distance(1);
        var ahead = new Vehicle(2, traffic.lane(new Cell(3, 4), Direction.EAST, Direction.EAST));
        ahead.opacity = 1;
        cars.add(ahead);
        double slowed = engine.distance(1.2);
        ahead.pullOver = 1;
        double clear = engine.distance(1.4);
        assertTrue(slowed > before && slowed - before < 0.65 * (before - start));
        assertEquals(before - start, clear - slowed, 0.001);
        game.setTrafficEnabled(false);
        ahead.pullOver = 0;
        assertEquals(clear - slowed, engine.distance(1.6) - clear, 0.001);
    }

    @Test
    void carsYieldGraduallyOnlyOnTheFireRouteAndReturnToTheirLane()
    {
        var brigade = new FireBrigadeView();
        brigade.reset(465, 310, 31);
        brigade.dispatch(response(), 0);
        var traffic = new StreetTraffic(new Random(1));
        traffic.reset(31, 10, 15);
        traffic.watchBrigade(brigade);
        street(traffic, 3, 40);
        street(traffic, 6, 40);
        var cars = traffic.advance(0, 0, 0, 0, 0);
        var car = new Vehicle(0, traffic.lane(new Cell(3, 5), Direction.EAST, Direction.EAST));
        var parallel = new Vehicle(1, traffic.lane(new Cell(6, 5), Direction.EAST, Direction.EAST));
        cars.add(car);
        cars.add(parallel);
        double maximum = 0;
        for (int i = 0; i < 90; i++)
        {
            double before = car.pullOver;
            brigade.draw(i * 0.05);
            traffic.advance(0.05, 50 + i * 0.05, 700, 0, 0);
            assertTrue(Math.abs(car.pullOver - before) < 0.2);
            assertEquals(0, parallel.pullOver);
            maximum = Math.max(maximum, car.pullOver);
        }
        assertEquals(1, maximum);
        assertEquals(0, car.pullOver);
    }
}
