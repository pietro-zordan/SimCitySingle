package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import GUI.StreetTraffic.Vehicle;
import controller.Controller;
import model.ConstructionType;
import model.Road;
import model.RoadQueues;
import model.TrafficLights;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static model.TrafficLights.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class SignalTrafficTest
{
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final Cell center = new Cell(9, 10);

    private Controller.CellState road(int load, TrafficLights lights)
    {
        return new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                ConstructionType.ROAD, null, null, Road.Kind.CLASSIC, load, null, 0, 0, 0, 0, RoadQueues.NONE, lights);
    }

    private void cross(int load, TrafficLights lights)
    {
        traffic.reset(31, 20, 20);
        traffic.allowChase(false);
        for (int r = 0; r < 20; r++)
            for (int c = 0; c < 20; c++)
            {
                var cell = new Cell(r, c);
                if (r == center.row() || c == center.column())
                    traffic.updateRoad(cell, true, road(load, cell.equals(center) ? lights : TrafficLights.NONE));
                else traffic.updateBuilding(cell, r % 2 == 0 ? ConstructionType.RESIDENTIAL : ConstructionType.INDUSTRIAL);
            }
    }

    private Vehicle approach()
    {
        var cars = traffic.advance(0, 0, 0, 1, 0);
        var car = new Vehicle(0, traffic.lane(new Cell(8, 10), Direction.SOUTH, Direction.SOUTH));
        cars.add(car);
        car.opacity = 1;
        return car;
    }

    private void advance(int frames)
    {
        for (int i = 0; i < frames; i++) traffic.advance(0.05, 200, 0, 1, 0);
    }

    @Test
    void redStopsTheCarAndGreenRestartsItWithoutATick()
    {
        cross(0, new TrafficLights(List.of(NORTH, EAST)));
        var car = approach();
        advance(100);
        assertEquals(new Cell(8, 10), car.lane.cell);
        assertTrue(car.progress > 0 && car.position.distance(car.lane.d) >= car.kind.halfLength);
        var stopped = car.position;
        advance(65);
        assertEquals(stopped, car.position);
        advance(40);
        assertTrue(car.lane.cell.row() >= 9);
    }

    @Test
    void loneOrUnpairedLightsDoNotStopCarsAndRemovalReleasesTheQueue()
    {
        for (var lights : List.of(List.of(NORTH), List.of(EAST, SOUTH, NORTH)))
        {
            cross(0, new TrafficLights(lights));
            var car = approach();
            advance(28);
            assertEquals(center, car.lane.cell);
        }
        cross(0, new TrafficLights(List.of(NORTH, EAST)));
        var car = approach();
        advance(60);
        traffic.updateRoad(center, true, road(0, new TrafficLights(List.of(NORTH))));
        advance(40);
        assertTrue(car.lane.cell.row() >= 9);
        traffic.reset(31, 20, 20);
        assertFalse(traffic.hasSignals());
    }

    @Test
    void yellowLetsOnlyCarsTooCloseToBrakeFinishCrossing()
    {
        for (boolean near : new boolean[]{true, false})
        {
            cross(0, new TrafficLights(List.of(NORTH, EAST)));
            advance(120);
            var cars = traffic.advance(0, 0, 0, 1, 0);
            var car = new Vehicle(0, traffic.lane(new Cell(9, 11), Direction.WEST, Direction.WEST));
            car.progress = near ? 0.6 : 0;
            car.position = car.lane.point(car.progress);
            car.opacity = 1;
            cars.add(car);
            advance(26);
            if (near) assertTrue(car.lane.cell.column() <= center.column());
            else assertEquals(new Cell(9, 11), car.lane.cell);
        }
    }

    @Test
    void busyTurnsKeepClearingAcrossMultipleCycles()
    {
        cross(138, new TrafficLights(List.of(NORTH, EAST, SOUTH, WEST)));
        var entries = new HashSet<StreetTraffic.Lane>();
        var recent = new HashSet<Direction>();
        for (int frame = 0; frame < 5000; frame++)
            for (var car : traffic.advance(0.05, 210 + frame * 0.05, 1600, 0.8, 0))
                if (car.lane.cell.equals(center) && entries.add(car.lane) && frame > 4000)
                    recent.add(car.lane.in);
        assertEquals(4, recent.size());
    }
}
