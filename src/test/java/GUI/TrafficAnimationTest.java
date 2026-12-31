package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Vehicle;
import controller.Controller;
import model.ConstructionType;
import model.FireStation;
import model.Grid;
import model.Port;
import model.Residential;
import model.Road;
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
        for (int i = 1; i <= 30; i++) traffic.advance(0.05, 45.05 + i * 0.05, 0, 1, 0);
        assertTrue(cars.isEmpty());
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
    void oneCongestedCellOnlyDelaysItsOwnPartOfTheJourney()
    {
        var game = response();
        var route = game.fireRoutes().get(0);
        var engine = new FireEngine(route, 0, game);
        var clear = new FireEngine(route, 0);
        double usual = -clear.parked(0);
        assertTrue(game.getCellState(3, 7).traffic() > 150);
        assertEquals(usual + usual / 13 * 0.70, -engine.parked(0), 0.0001);
        double previous = 0;
        for (double t = 0; t < 5; t += 0.01)
        {
            double current = engine.distance(t);
            assertTrue(current >= previous && current - previous < 0.05);
            previous = current;
        }
        assertEquals(13, previous);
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
