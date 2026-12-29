package GUI;

import GUI.StreetTraffic.Cell;
import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;
import util.DayCycle;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class StreetKittensTest
{
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final StreetKittens cats = new StreetKittens(traffic);
    private final BoundingBox view = new BoundingBox(0,0,619,619);

    @Test void onlyFreeVisibleStreetsAndNoDoubleBooking()
    {
        traffic.reset(31,20,20);
        for (int i=1;i<=3;i++) traffic.updateRoad(new Cell(2,i),true);
        assertFalse(cats.launch(1, new BoundingBox(0,0,65,125)));
        var middle = new Cell(2,2);
        traffic.deliveries.add(middle);
        assertFalse(cats.launch(1,view));
        traffic.deliveries.remove(middle);
        assertTrue(cats.launch(2,view));
        assertFalse(cats.launch(3,view));
        assertEquals(3,traffic.deliveries.size());
        cats.advance(2+StreetKittens.DURATION);
        assertFalse(cats.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test void verticalStreetIsReleasedOnDemolition()
    {
        traffic.reset(31,20,20);
        for (int i=1;i<=3;i++) traffic.updateRoad(new Cell(i,3),true);
        assertTrue(cats.launch(1,view));
        traffic.updateRoad(new Cell(2,3),false);
        cats.advance(1.05);
        assertFalse(cats.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test void rareAndAtMostOnceEachDay()
    {
        var clock = new CasinoEvents();
        int count = 0;
        for (int day = 0; day < 600; day++)
        {
            int before = count;
            for (double t = 148; t < 178; t += 0.125)
                if (clock.due(day*DayCycle.SECONDS+t, 443) == CasinoEvents.Event.KITTENS) count++;
            assertTrue(count-before <= 1);
        }
        assertTrue(count > 70 && count < 130);
    }
}
