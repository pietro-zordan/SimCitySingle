package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;
import util.DayCycle;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class BoatTrafficTest
{
    @Test
    void departingWakeFadesIndependentlyOfTheNextArrival()
    {
        var port = new HarborView();
        var grid = new BoundingBox(430, 60, 619, 619);
        port.reset(619, 619, 31);
        port.updateCell(0, 7, true);
        for (double time : new double[]{0, 27.7, 27.8, 27.9, 28, 28.1})
        {
            port.draw(1400, 900, grid, grid, time, 0, 0);
        }
        assertEquals(2, visibleWakes(port));
        port.draw(1400, 900, grid, grid, 31, 0, 0);
        port.draw(1400, 900, grid, grid, 31.1, 0, 0);
        assertEquals(1, visibleWakes(port));
        port.draw(1400, 900, grid, grid, 41, 0, 0);
        assertEquals(0, visibleWakes(port));
    }

    private long visibleWakes(HarborView port)
    {
        return port.getChildren().stream().filter(n -> n instanceof BoatWake && n.isVisible()).count();
    }

    @Test
    void boatMovesBetweenTwoDrawsOfTheSea()
    {
        var boat = new BoatTraffic(53);
        var grid = new BoundingBox(433, 59, 619, 619);
        for (var trip : BoatTraffic.schedule(53, 0))
        {
            double time = trip.start() + trip.duration() / 2;
            boat.draw(1400, 900, grid, 30, time, 0, 0, 0);
            for (int frame = 1; frame <= 4; frame++)
            {
                double before = trip.vertical() ? boat.getLayoutY() : boat.getLayoutX();
                boat.move(time + frame / 60.0);
                double after = trip.vertical() ? boat.getLayoutY() : boat.getLayoutX();
                assertTrue((after - before) * trip.direction() > 0);
            }
        }
    }

    @Test
    void wakeFadesAfterTheBoatLeavesAndNeverConnectsDifferentRoutes()
    {
        var wake = new BoatWake();
        wake.update(0, 30, 70, false, 1, 1);
        wake.update(0.1, 35, 70, false, 1, 1);
        wake.fade(1);
        assertTrue(wake.isVisible());
        wake.fade(3);
        assertFalse(wake.isVisible());
        wake.update(4, 20, 70, false, 1, 1);
        wake.update(4.1, 900, 70, false, 1, 1);
        assertFalse(wake.isVisible());
        wake.update(4.2, 900, 75, true, 1, 1);
        assertFalse(wake.isVisible());
    }

    @Test
    void allThreeBoatsPassWithoutOverlappingAndKeepTheirScheduleOnRedraw()
    {
        for (int day = 0; day < 40; day++)
        {
            var trips = BoatTraffic.schedule(53, day);
            assertArrayEquals(trips, BoatTraffic.schedule(53, day));
            var types = EnumSet.noneOf(BoatTraffic.Type.class);
            double last = 0;
            for (var trip : trips)
            {
                types.add(trip.type());
                assertTrue(trip.start() > last);
                last = trip.start() + trip.duration();
            }
            assertTrue(last < DayCycle.SECONDS);
            assertEquals(3, types.size());
        }
    }

    @Test
    void hullLengthTracksTheZoomOfOneGridCell()
    {
        var grid = new BoundingBox(433, 59, 619, 619);
        for (var trip : BoatTraffic.schedule(53, 0))
        {
            for (double size : new double[]{12, 20, 30, 39})
            {
                var pose = BoatTraffic.position(trip, 1400, 900, grid, 0.5, size);
                double length = trip.type() == BoatTraffic.Type.SAIL ? 50 : trip.vertical() ? 64 : 62;
                assertEquals(size, pose.scale() * length, 1e-8);
            }
        }
    }

    @Test
    void everyBoatAndItsWakeEnterAndLeaveTheScreenInOpenWater()
    {
        for (double width : new double[]{960, 1400, 1920})
        {
            double height = width * 0.625;
            var coast = new BoundingBox(width * 0.30, 10, width * 0.44, height * 0.75);
            for (var trip : BoatTraffic.schedule(25, 2))
            {
                double length = trip.vertical() ? height : width;
                double last = -Double.MAX_VALUE;
                for (int i = 0; i <= 500; i++)
                {
                    var p = BoatTraffic.position(trip, width, height, coast, i / 500.0, 39);
                    double along = trip.vertical() ? p.y() : p.x();
                    if (trip.direction() < 0) along = length - along;
                    assertTrue(along > last);
                    last = along;
                    if (i == 0) assertTrue(along < -140 * p.scale());
                    if (i == 500) assertTrue(along > length + 140 * p.scale());
                    if (trip.vertical())
                        assertTrue(p.x() + 85 * p.scale() < coast.getMinX()
                                || p.x() - 85 * p.scale() > coast.getMaxX());
                    else assertTrue(p.y() - 62 * p.scale() > coast.getMaxY());
                }
            }
        }
    }

    @Test
    void aSwallowedBoatStaysGoneUntilTheNextTrip()
    {
        var grid = new BoundingBox(430, 60, 619, 619);
        var boats = new BoatTraffic(53);
        boats.draw(1400, 900, grid, 30, 20, 0, 0, 0);
        var target = boats.passingTrip();
        assertNotNull(target);
        assertTrue(boats.devour(target));
        boats.draw(1400, 900, grid, 30, 21, 0, 0, 0);
        assertFalse(boats.isVisible());
        boats.draw(1400, 900, grid, 30, 72, 0, 0, 0);
        assertTrue(boats.isVisible());
        assertFalse(boats.devour(target));
    }
}
