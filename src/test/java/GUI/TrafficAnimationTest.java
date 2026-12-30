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
        assertTrue(cars.stream().noneMatch(v -> v.destination != null));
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
