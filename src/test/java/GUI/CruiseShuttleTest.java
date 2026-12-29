package GUI;

import GUI.StreetTraffic.Cell;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseShuttleTest
{
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final VipNight casinos = new VipNight(traffic);
    private final CruiseShuttle shuttle = new CruiseShuttle(traffic, casinos::hosts);
    private final Cell port = new Cell(19, 10);
    private final Cell entrance = new Cell(16, 8);
    private final Cell corner = new Cell(18, 8);

    private void connect()
    {
        traffic.reset(31, 20, 20);
        for (int col = 8; col <= 10; col++) traffic.updateRoad(new Cell(18, col), true);
        traffic.updateRoad(new Cell(17, 8), true);
        casinos.update(entrance, true);
    }

    @Test void onlyZoomAtTheDestinationAsTheShuttleArrives()
    {
        connect();
        shuttle.update(14,port,14);
        assertFalse(shuttle.arrivingAt(16,8));
        shuttle.update(26,port,14);
        assertTrue(shuttle.arrivingAt(16,8));
        assertFalse(shuttle.arrivingAt(16,9));
        shuttle.update(31,port,14);
        assertFalse(shuttle.arrivingAt(16,8));
    }

    @Test void onlyTheHostingCasinoZoomsDuringVipNight()
    {
        connect();
        casinos.update(new Cell(16,9), true);
        assertFalse(casinos.at(16,8));
        assertTrue(casinos.launch(3));
        assertTrue(casinos.at(16,8));
        assertFalse(casinos.at(16,9));
        casinos.advance(3 + VipNight.DURATION);
        assertFalse(casinos.at(16,8));
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test void oneTripFromDockToCasinoWithReleaseBehindIt()
    {
        connect();
        shuttle.update(13, port, 14);
        assertFalse(shuttle.active());
        shuttle.update(14, port, 14);
        assertTrue(shuttle.active());
        assertEquals(4, traffic.deliveries.size());
        assertTrue(traffic.deliveries.contains(corner));
        shuttle.update(26, port, 14);
        assertTrue(shuttle.active());
        assertFalse(traffic.deliveries.contains(new Cell(18, 10)));
        assertTrue(traffic.deliveries.contains(new Cell(17, 8)));
        shuttle.update(30, port, 14);
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
        shuttle.update(314, port, 314);
        assertTrue(shuttle.active());
        shuttle.update(315, null, Double.NaN);
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
    }

    @Test void constructionAndPowerLossDoNotStrandOrDuplicateABus()
    {
        connect();
        traffic.deliveries.add(corner);
        shuttle.update(14, port, 14);
        assertFalse(shuttle.active());
        traffic.deliveries.remove(corner);
        shuttle.update(15, port, 14);
        assertTrue(shuttle.active());
        new RebuildSite(traffic).clear();
        assertTrue(traffic.deliveries.contains(corner));
        casinos.update(entrance, false);
        shuttle.update(16, port, 14);
        assertTrue(traffic.deliveries.isEmpty());
        casinos.update(entrance, true);
        shuttle.update(17, port, 14);
        assertFalse(shuttle.active());
    }

    @Test void noCrossingMissingRoadsAndNoAbandonedReservations()
    {
        connect();
        traffic.updateRoad(corner,false);
        shuttle.update(14, port, 14);
        assertFalse(shuttle.active());
        traffic.updateRoad(corner,true);
        shuttle.update(15, port, 14);
        assertTrue(shuttle.active());
        traffic.updateRoad(corner,false);
        shuttle.update(16, port, 14);
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
    }
}
