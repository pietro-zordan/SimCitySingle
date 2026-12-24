package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoastalIceTest
{
    @Test
    void shoreFreezesAfterSnowSettlesAndThawsWhenStopped()
    {
        var snow = new SnowWeather();
        snow.toggle(0);
        assertEquals(0, CoastalIce.amount(snow.update(1).cover()));
        double early = CoastalIce.amount(snow.update(5).cover());
        assertTrue(early > 0 && early < 1);
        assertEquals(1, CoastalIce.amount(snow.update(11).cover()));
        snow.toggle(11);
        assertTrue(CoastalIce.amount(snow.update(14).cover()) < 1);
        assertEquals(0, CoastalIce.amount(snow.update(17).cover()));
        snow.toggle(20);
        assertEquals(0, CoastalIce.amount(snow.update(46).cover()));
    }

    @Test
    void iceLeavesRoomForHullsEvenWhenTheGridIsZoomed()
    {
        for (double width : new double[]{960, 1400, 1920})
        {
            double height = width * 0.625;
            var grid = new BoundingBox(width * 0.30, 10, width * 0.44, height * 0.75);
            double depth = CoastalIce.depth(grid, width, height);
            assertTrue(depth > 0);
            for (var trip : BoatTraffic.schedule(53, 1))
            {
                for (int i = 0; i <= 100; i++)
                {
                    var p = BoatTraffic.position(trip, width, height, grid, i / 100.0, 39);
                    if (trip.vertical())
                        assertTrue(p.x() + 35 * p.scale() < grid.getMinX() - depth
                                || p.x() - 35 * p.scale() > grid.getMaxX() + depth);
                    else assertTrue(p.y() - 55 * p.scale() > grid.getMaxY() + depth);
                }
            }
        }
    }
}
