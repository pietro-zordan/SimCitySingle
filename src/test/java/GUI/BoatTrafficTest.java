package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;
import util.DayCycle;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class BoatTrafficTest
{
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
}
