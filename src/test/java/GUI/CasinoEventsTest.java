package GUI;

import GUI.StreetTraffic.Cell;
import java.util.Random;
import org.junit.jupiter.api.Test;
import util.DayCycle;
import static org.junit.jupiter.api.Assertions.*;

class CasinoEventsTest
{
    @Test void drawsOncePerDayRegardlessOfFrameRate()
    {
        var clock = new CasinoEvents();
        var faster = new CasinoEvents();
        int cruises = 0, nights = 0;
        for (int day = 0; day < 300; day++)
        {
            boolean cruise = false, vip = false;
            for (int s = 0; s < DayCycle.SECONDS; s++)
            {
                double now = day * DayCycle.SECONDS + s;
                var event = clock.due(now, 37);
                var first = faster.due(now - 0.5, 37);
                var second = faster.due(now, 37);
                assertSame(event, first == null ? second : first);
                if (event == CasinoEvents.Event.CRUISE)
                {
                    assertFalse(cruise);
                    assertTrue(s >= 24 && s <= 145);
                    cruise = true;
                    cruises++;
                }
                if (event == CasinoEvents.Event.VIP)
                {
                    assertFalse(vip);
                    assertTrue(s >= 183 && s <= 238);
                    vip = true;
                    nights++;
                }
            }
        }
        assertTrue(cruises > 70 && cruises < 130);
        assertTrue(nights > 30 && nights < cruises);
    }

    @Test void cruiseStopsThenLeavesInTheSameDirection()
    {
        assertEquals(-1, CruiseShip.distance(0));
        for (int second = 14; second <= 26; second++) assertEquals(0, CruiseShip.distance(second));
        assertEquals(1, CruiseShip.distance(40));
        for (int i = 1; i <= 400; i++)
            assertTrue(CruiseShip.distance(i / 10.0) >= CruiseShip.distance((i - 1) / 10.0));
    }

    @Test void vipNeedsPowerAndRoadAndReleasesItsLaneOnPowerLoss()
    {
        var traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        var vip = new VipNight(traffic);
        var entrance = new Cell(2, 4);
        var venue = new Cell(3, 4);
        vip.update(venue, true);
        assertFalse(vip.launch(0));
        traffic.updateRoad(entrance, true);
        assertTrue(vip.launch(1));
        assertFalse(vip.launch(2));
        assertFalse(traffic.availableForTruck(entrance));
        vip.update(venue, false);
        assertTrue(traffic.availableForTruck(entrance));
        assertFalse(vip.launch(3));
    }
}
