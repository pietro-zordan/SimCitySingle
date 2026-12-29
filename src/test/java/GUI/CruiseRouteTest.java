package GUI;

import javafx.geometry.BoundingBox;
import model.Port;
import model.PortTrade;
import model.Product;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CruiseRouteTest
{
    private final HarborView harbor = new HarborView();
    private final CargoView market = mock(CargoView.class);
    private final CruiseShip cruise = new CruiseShip();
    private final StreetTraffic traffic = new StreetTraffic(new Random(5));
    private final CruiseShuttle shuttle = new CruiseShuttle(traffic, new StreetTraffic.Cell(16, 8)::equals);
    private final PortTrade.Order first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
    private final PortTrade.Order second = new PortTrade.Order(Map.of(Product.GROCERIES, 30));
    private BoundingBox island;

    private void launch(int row, int col, double zoom, Port.Cargo cargo)
    {
        island = new BoundingBox(430, 90, 619*zoom, 619*zoom);
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(row, col)).thenReturn(cargo);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(row, col, true);
        harbor.draw(1400, 900, island, island, 0, 0, 0);
        assertTrue(cruise.launch(0, harbor, shuttle));
        frame(0);
    }

    private void frame(double now)
    {
        harbor.draw(1400, 900, island, island, now, 0, 0);
        cruise.update(now, 1400, 900, harbor.cruiseDock(cruise.pier()));
        shuttle.update(now, cruise.pier(), cruise.dockingTime());
    }

    @Test void waitsForBothShipsWithoutOvertakingOrSwerving()
    {
        for (var cell : new int[][]{{0, 7}, {11, 19}, {19, 10}, {5, 0}})
        {
            for (double zoom : new double[]{0.7, 1})
            {
                launch(cell[0], cell[1], zoom, new Port.Cargo(first, second, true));
                var dock = harbor.cruiseDock(cruise.pier());
                double a = Math.toRadians(dock.heading());
                double last = Double.NEGATIVE_INFINITY;
                for (int i = 0; i <= 800; i++)
                {
                    double time = i/20.0;
                    if (i%4 == 0) frame(time);
                    else
                    {
                        harbor.moveShip(time);
                        cruise.move(time);
                    }
                    double x = cruise.getLayoutX()+230, y = cruise.getLayoutY()+81;
                    double dx = x-dock.x(), dy = y-dock.y();
                    double along = dx*Math.cos(a) + dy*Math.sin(a);
                    double offshore = dx*Math.sin(a) - dy*Math.cos(a);
                    assertTrue(along >= last - 1e-6);
                    if (time > 14 && time < 19) assertEquals(last, along, 1e-6);
                    last = along;
                    assertEquals(42*cruise.getScaleX() + 0.46*dock.unit(), offshore, 1.1);
                    for (var node : harbor.getChildren())
                    {
                        if (!(node instanceof HarborView.Ship ship)) continue;
                        var shipCenter = ship.center();
                        double ahead = (shipCenter.getX()-x)*Math.cos(a) + (shipCenter.getY()-y)*Math.sin(a);
                        assertTrue(ahead > 152*cruise.getScaleX() + 0.75*dock.unit(), dock.side()+" at "+time);
                    }
                }
                assertTrue(cruise.dockingTime() > 19);
                assertEquals(0, last, 1e-6);
                frame(cruise.dockingTime() + 27);
                assertFalse(cruise.active());
            }
        }
    }

    @Test void touristsWaitEvenWhenTheQueueLastsLongerThanTheOriginalCruise()
    {
        Runnable horn = mock(Runnable.class);
        cruise.setOnDock(horn);
        traffic.reset(31, 20, 20);
        for (int col = 8; col <= 10; col++) traffic.updateRoad(new StreetTraffic.Cell(18, col), true);
        traffic.updateRoad(new StreetTraffic.Cell(17, 8), true);
        launch(19, 10, 1, new Port.Cargo(first, null, true));
        when(market.ready()).thenReturn(false);
        frame(1);
        frame(45);
        assertTrue(cruise.active());
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
        when(market.ready()).thenReturn(true);
        for (int second = 46; second < 65 && Double.isNaN(cruise.dockingTime()); second++) frame(second);
        double docking = cruise.dockingTime();
        assertTrue(docking > 53);
        frame(docking-0.1);
        assertFalse(shuttle.active());
        verifyNoInteractions(horn);
        frame(docking);
        frame(docking + 0.2);
        verify(horn).run();
        assertTrue(shuttle.active());
        frame(docking+26);
        assertFalse(cruise.active());
        assertTrue(traffic.deliveries.isEmpty());
        verify(market).depart(19, 10, first);
    }

    @Test void reservationOnlyAffectsChosenPierAndIsReleasedOnCancellation()
    {
        launch(0, 7, 1, new Port.Cargo(null, null, false));
        harbor.updateCell(19, 10, true);
        clearInvocations(market);
        frame(14);
        assertEquals(14, cruise.dockingTime());
        verify(market, never()).approach(0,7);
        verify(market).approach(19,10);
        cruise.cancel();
        frame(15);
        verify(market).approach(0,7);
    }

    @Test void followsAnIncomingShipAndReopensThePierOnceClear()
    {
        when(market.approach(19, 10)).thenReturn(first, second);
        launch(19, 10, 1, new Port.Cargo(null, null, false));
        for (int i = 1; i <= 180; i++)
        {
            frame(i/10.0);
            var cargo = harbor.getChildren().stream().filter(HarborView.Ship.class::isInstance)
                    .map(HarborView.Ship.class::cast).findFirst().orElseThrow();
            double ahead = cruise.getLayoutX()+230 - cargo.center().getX();
            assertTrue(ahead > 152*cruise.getScaleX() + 0.75*30);
        }
        assertTrue(Double.isNaN(cruise.dockingTime()));
        for (int i = 19; i <= 35; i++) frame(i);
        verify(market).approach(19,10);
        frame(cruise.dockingTime()+20);
        frame(cruise.dockingTime()+21);
        assertTrue(cruise.active());
        verify(market, times(2)).approach(19,10);
    }

    @Test void removingAndRebuildingThePierDoesNotReviveTheOldQueue()
    {
        launch(19, 10, 1, new Port.Cargo(first, second, true));
        harbor.updateCell(19, 10, false);
        harbor.updateCell(19, 10, true);
        frame(16);
        assertFalse(cruise.active());
        assertTrue(cruise.launch(17, harbor, shuttle));
    }

    @Test void iceCapsizesOnceOnEveryCoastAndReleasesThePier()
    {
        SnowWeather snow = new SnowWeather();
        snow.toggle(0);
        double early = CoastalIce.amount(snow.update(3).cover());
        double frozen = CoastalIce.amount(snow.update(7).cover());
        for (var cell : new int[][]{{0, 7}, {11, 19}, {19, 10}, {5, 0}})
        {
            launch(cell[0], cell[1], 0.8, new Port.Cargo(null, null, false));
            Runnable plunge = mock(Runnable.class);
            cruise.setOnPlunge(plunge);
            assertFalse(cruise.hitIce(0, frozen));
            var port = harbor.cruiseDock(cruise.pier());
            double entry = 14*(1-Math.sqrt(port.before(1400,900)/(port.before(1400,900)+160*cruise.getScaleX())));
            frame(entry+0.01);
            assertFalse(cruise.hitIce(entry+0.01, frozen));
            frame(9);
            assertFalse(cruise.hitIce(9, early));
            assertTrue(cruise.hitIce(9, frozen));
            for (int i = 0; i < 55; i++)
            {
                double now = 9 + i/10.0;
                frame(now);
                assertTrue(cruise.sinking());
                assertFalse(cruise.hitIce(now, frozen));
                assertTrue(Double.isNaN(cruise.dockingTime()));
            }
            frame(15);
            verify(plunge).run();
            assertFalse(cruise.active());
            assertFalse(cruise.isVisible());
            assertFalse(cruise.hitIce(15, frozen));
            assertTrue(cruise.launch(16, harbor, shuttle));
            frame(30);
            assertFalse(cruise.sinking());
            assertTrue(cruise.isVisible());
            assertEquals(30, cruise.dockingTime());
            cruise.cancel();
        }
    }

    @Test void iceAtDockStopsTheShuttleAndReleasesItsRoads()
    {
        traffic.reset(31, 20, 20);
        for (int col = 8; col <= 10; col++) traffic.updateRoad(new StreetTraffic.Cell(18, col), true);
        traffic.updateRoad(new StreetTraffic.Cell(17, 8), true);
        launch(19, 10, 1, new Port.Cargo(null, null, false));
        frame(15);
        assertTrue(shuttle.active());
        assertTrue(cruise.hitIce(15, 1));
        assertFalse(shuttle.active());
        assertTrue(traffic.deliveries.isEmpty());
        frame(16);
        assertFalse(shuttle.active());
        harbor.updateCell(19, 10, false);
        frame(18);
        assertTrue(cruise.sinking());
        frame(21);
        assertFalse(cruise.active());
    }
}
