package GUI;

import GUI.StreetTraffic.*;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WaveDriftTest
{
    private final TsunamiWave wave = new TsunamiWave();

    private void phase(double phase)
    {
        wave.advance(phase * 500 / wave.durationMillis());
    }

    private Vehicle vehicle(Kind type, int id, double x, double y)
    {
        var lane = new Lane(new Cell(1, 3), Direction.EAST, Direction.EAST, 31, false);
        var vehicle = new Vehicle(id, lane, type);
        vehicle.position = new Point2D(x, y);
        vehicle.opacity = 1;
        return vehicle;
    }

    @Test
    void allCoastsCheckActualPositionAndOrientationRatherThanWholeRows()
    {
        for (String side : List.of("UP", "DOWN", "LEFT", "RIGHT"))
        {
            wave.begin(side, 4, 929, 619, 0);
            phase(5);
            boolean reverse = side.equals("DOWN") || side.equals("RIGHT");
            double edge = wave.horizontal() ? 619 : 929;
            double offset = reverse ? edge - 132 : 132;
            double x = wave.horizontal() ? 310 : offset;
            double y = wave.horizontal() ? offset : 310;
            double angle = wave.horizontal() ? 90 : 0;
            assertTrue(wave.touches(x, y, angle, 12, 4.5), side);
            assertFalse(wave.touches(x, y, angle + 90, 12, 4.5), side);
            assertFalse(wave.touches(300, 300, angle, 12, 4.5));
        }
    }

    @Test
    void trafficCanEnterWaterDuringReturnWithoutHittingDryOrPreviouslySweptVehicles()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        var vehicles = traffic.advance(0, 0, 0, 0, 0);
        var dry = vehicle(Kind.POLICE, 3, 250, 154);
        var late = vehicle(Kind.BIKE, StreetTraffic.MAX_CARS, 310, 127);
        vehicles.addAll(List.of(vehicle(Kind.BUS, 1, 80, 52), late, dry));
        wave.begin("UP", 4, 619, 619, 0);
        phase(1);
        traffic.sweep(wave);
        assertEquals(3, vehicles.size());
        phase(3.6);
        traffic.sweep(wave);
        assertEquals(1, wave.driftingCount());
        phase(5);
        traffic.sweep(wave);
        assertEquals(List.of(late, dry), vehicles);
        late.position = new Point2D(310, 119);
        phase(5.1);
        traffic.sweep(wave);
        assertEquals(List.of(dry), vehicles);
        assertEquals(2, wave.driftingCount());
        assertTrue(traffic.hitByRing(1, 3, 0, 1).contains(dry));
        phase(6.6);
        assertFalse(wave.touches(310, 5, 0, 9, 4));
        wave.clear();
        assertEquals(0, wave.driftingCount());
    }

    @Test
    void skippedPeakStillCatchesTrafficAndCarriesItOffshore()
    {
        wave.begin("UP", 4, 619, 619, 0);
        phase(4.1);
        assertFalse(wave.touches(100, 117, 0, 7, 4));
        phase(5.7);
        assertTrue(wave.touches(100, 117, 0, 7, 4));
        for (double start : new double[]{2, 5, 5.5})
        {
            var drift = new WaveDrift(100, 40, 0, start, 1, g -> { });
            assertEquals(40, drift.distance(start, 5, 124, 6.65), 0.001);
            double distance = drift.distance(Math.max(5, start), 5, 124, 6.65);
            if (start < 5) assertTrue(distance > 40);
            for (double t = Math.max(5, start); t <= 6.65; t += 0.02)
            {
                double next = drift.distance(t, 5, 124, 6.65);
                assertTrue(next <= distance);
                distance = next;
            }
            assertTrue(distance < -45);
        }
    }

    @Test
    void chaseLosesOnlyTheCarInTheWaterAndCannotRestartTheSiren()
    {
        var road = new ArrayList<Cell>();
        for (int c = 1; c < 14; c++) road.add(new Cell(6, c));
        var chase = PoliceChase.find(road, List.of(), 31, new Random(11));
        assertNotNull(chase);
        assertTrue(chase.advance(1.1));
        wave.begin("UP", 4, 619, 619, 0);
        phase(4);
        chase.driver.position = new Point2D(100, 35);
        assertFalse(chase.sweep(wave));
        assertTrue(chase.advance(0.1));
        assertEquals(0, chase.driver.opacity);
        assertTrue(chase.patrol.opacity > 0);
        assertFalse(chase.patrol.pursuing);
        assertEquals(1, wave.driftingCount());
        chase.patrol.position = new Point2D(150, 40);
        assertTrue(chase.sweep(wave));
        assertEquals(2, wave.driftingCount());
    }
}
