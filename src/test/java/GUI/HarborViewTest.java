package GUI;

import javafx.geometry.BoundingBox;
import javafx.geometry.Point2D;
import model.ExplosionInfo;
import model.Port;
import model.PortTrade;
import model.Product;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

class HarborViewTest
{
    // I test di navigazione simulano una consegna con il camion già al molo.
    private StreetTraffic.Vehicle arrivedTruck()
    {
        var east = StreetTraffic.Direction.EAST;
        var lane = new StreetTraffic.Lane(new StreetTraffic.Cell(1, 7), east, east, 31, false);
        var truck = new StreetTraffic.Vehicle(10, lane, StreetTraffic.Kind.FREIGHT);
        truck.arrived = true;
        return truck;
    }

    private CargoView marketWithTruck()
    {
        var market = mock(CargoView.class);
        when(market.dispatch(anyInt(), anyInt(), any(), anyMap())).thenReturn(arrivedTruck());
        return market;
    }

    private final BoundingBox grid = new BoundingBox(430, 60, 619, 619);

    @Test
    void blastUsesEachShipsPositionAtEveryZoomAndOnEveryCoast()
    {
        var blast = new ExplosionInfo(1, 5, 4, true);
        for (double zoom : new double[]{0.6, 1, 1.6})
        {
            double size = 619 * zoom;
            var island = new BoundingBox(430, 60, size, size);
            double edge = 0.82 * 30 * zoom;
            double along = (10 * 31 + 15) * zoom;
            var first = new Point2D(430 + along, 60 - edge);
            var queue = first.subtract(1.85 * 30 * zoom, 0);
            assertEquals(5, HarborView.blastRing(blast, first, island, 619, 31));
            assertEquals(3, HarborView.blastRing(blast, queue, island, 619, 31));

            var positions = new Point2D[]{first, new Point2D(430 + size + edge, 60 + along),
                    new Point2D(430 + along, 60 + size + edge), new Point2D(430 - edge, 60 + along)};
            int[][] plants = {{1, 10}, {10, 18}, {18, 10}, {10, 1}};
            for (int i = 0; i < plants.length; i++)
            {
                var nearby = new ExplosionInfo(plants[i][0], plants[i][1], 4, true);
                assertEquals(2, HarborView.blastRing(nearby, positions[i], island, 619, 31));
            }
        }
    }

    @Test
    void tsunamiShortcutPrefersThePierWithTwoStationaryShips()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        when(market.ready()).thenReturn(true);
        var first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
        var second = new PortTrade.Order(Map.of(Product.GROCERIES, 30));
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(first, null, true));
        when(market.cargoAt(19, 5)).thenReturn(new Port.Cargo(first, second, true));
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        assertNull(harbor.tsunamiTarget(20));
        harbor.updateCell(0, 7, true);
        harbor.updateCell(19, 5, true);
        harbor.draw(1400, 900, grid, grid, 20, 0, 0);
        assertEquals(19, harbor.tsunamiTarget(20).row());
        harbor.updateCell(19, 5, false);
        assertEquals(0, harbor.tsunamiTarget(20).row());
    }

    @Test
    void tsunamiHitsBothStationaryShipsOnlyOnceOnTheAffectedLine()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
        var second = new PortTrade.Order(Map.of(Product.GROCERIES, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(first, second, true));
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.draw(1400, 900, grid, grid, 20, 0, 0);
        try (var impacts = mockStatic(ShipImpact.class))
        {
            harbor.wave("UP", 1, 20);
            impacts.verifyNoInteractions();
            harbor.wave("UP", 0, 20);
            harbor.wave("UP", 0, 21);
            impacts.verify(() -> ShipImpact.play(eq(harbor), any(), eq("UP")), times(2));
            verify(market).destroy(0, 7, first);
            verify(market).destroy(0, 7, second);
        }
    }

    @Test
    void piersFaceWaterAndDoNotAppearAtACroppedEdge()
    {
        int[][] ports = {{0, 7}, {4, 19}, {19, 11}, {5, 0}};
        for (int i = 0; i < ports.length; i++)
        {
            var dock = HarborView.berth(ports[i][0], ports[i][1], 619, 619, 31, grid, grid, 900);
            assertEquals(HarborView.Side.values()[i], dock.side());
            assertEquals(30, dock.unit());
            assertEquals(i % 2 == 0 ? 1400 : 900, dock.before(1400, 900) + dock.after(1400, 900));
        }
        var cropped = new BoundingBox(437, 60, 612, 619);
        assertNull(HarborView.berth(5, 0, 619, 619, 31, grid, cropped, 900));
        assertNull(HarborView.berth(5, 6, 619, 619, 31, grid, grid, 900));
        assertNotNull(HarborView.berth(0, 0, 619, 619, 31, grid, grid, 900));
    }

    @Test
    void vesselApproachesStopsAndLeavesAlongEveryShore()
    {
        for (var side : HarborView.Side.values())
        {
            var dock = new HarborView.Berth(side, 440, 335, 30);
            double previous = Double.NEGATIVE_INFINITY;
            for (int i = 0; i <= 280; i++)
            {
                var motion = HarborView.motion(dock, 1400, 900, i / 10.0);
                assertTrue(motion.along() >= previous);
                assertTrue(motion.offshore() >= 0.81 * dock.unit());
                assertEquals(i >= 100 && i <= 180, motion.moored());
                if (motion.moored())
                {
                    assertEquals(0, motion.along(), 0.001);
                    assertEquals(0, motion.angle(), 0.001);
                    assertEquals(0, motion.wake());
                }
                previous = motion.along();
            }
            assertTrue(HarborView.motion(dock, 1400, 900, 0).along() < -dock.before(1400, 900));
            assertTrue(previous > dock.after(1400, 900));
        }
    }

    @Test
    void exhaustedQuotaDoesNotSpawnExtraLeisureBoatsAtThePier()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(null, null, false));
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        for (int i = 0; i < 40; i++) harbor.draw(1400, 900, grid, grid, i, 0, 0);
        verify(market, atLeastOnce()).approach(0, 7);
        assertFalse(harbor.getChildren().stream().anyMatch(HarborView.Ship.class::isInstance));
    }

    @Test
    void onlyTheDockedShipCanSellAndItRetriesOncePerTick()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
        var waiting = new PortTrade.Order(Map.of(Product.FURNITURE, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(null, null, false));
        when(market.approach(0, 7)).thenReturn(first, waiting);
        when(market.deliver(0, 7, first)).thenReturn(false, true);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        for (double t : new double[]{0, 5, 10, 11, 15})
            harbor.draw(1400, 900, grid, grid, t, 0, 0);
        verify(market, times(2)).approach(0, 7);
        verify(market).deliver(0, 7, first);
        verify(market, never()).deliver(0, 7, waiting);
        when(market.tick()).thenReturn(1);
        harbor.draw(1400, 900, grid, grid, 16, 0, 0);
        verify(market, times(2)).deliver(0, 7, first);

        // Anche fuori inquadratura la prima nave parte e la successiva consegna.
        var cropped = new BoundingBox(430, 200, 619, 479);
        harbor.draw(1400, 900, grid, cropped, 17, 0, 0);
        verify(market, never()).depart(0, 7, first);
        harbor.draw(1400, 900, grid, cropped, 19, 0, 0);
        verify(market).depart(0, 7, first);
        verify(market, never()).deliver(0, 7, waiting);
        harbor.draw(1400, 900, grid, cropped, 22, 0, 0);
        verify(market).deliver(0, 7, waiting);
        harbor.draw(1400, 900, grid, grid, 23, 0, 0);
        verify(market, times(1)).deliver(0, 7, waiting);
    }

    @Test
    void orderWaitsForItsOwnTruckAndPaysOnceEvenWithoutAnotherTick()
    {
        var harbor = new HarborView();
        var market = mock(CargoView.class);
        var order = new PortTrade.Order(Map.of(Product.CLOTHING, 30));
        var truck = arrivedTruck();
        truck.arrived = false;
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(null, null, false));
        when(market.approach(0, 7)).thenReturn(order).thenReturn(null);
        when(market.dispatch(eq(0), eq(7), same(order), anyMap())).thenReturn(truck);
        when(market.driving(truck)).thenReturn(true);
        when(market.deliver(0, 7, order)).thenReturn(true);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.advanceTrade(0);
        harbor.advanceTrade(9);
        verify(market, never()).dispatch(anyInt(), anyInt(), any(), anyMap());
        harbor.advanceTrade(10);
        harbor.advanceTrade(80);
        verify(market).dispatch(eq(0), eq(7), same(order), anyMap());
        verify(market, never()).deliver(anyInt(), anyInt(), any());
        verify(market, never()).depart(anyInt(), anyInt(), any());
        truck.arrived = true;
        harbor.advanceTrade(81);
        harbor.advanceTrade(82);
        verify(market).deliver(0, 7, order);
        harbor.advanceTrade(90);
        verify(market).depart(0, 7, order);
    }

    @Test
    void streetRepairAllowsOneMoreDeliveryAttemptDuringTheSameStop()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var order = new PortTrade.Order(Map.of(Product.CLOTHING, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(order, null, false));
        when(market.deliver(0, 7, order)).thenReturn(true);
        when(market.dispatch(eq(0), eq(7), same(order), anyMap())).thenReturn(null, arrivedTruck());
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.advanceTrade(0);
        harbor.advanceTrade(1);
        verify(market, never()).deliver(0, 7, order);
        harbor.updateCell(1, 7, false);
        harbor.advanceTrade(2);
        harbor.advanceTrade(3);
        verify(market).deliver(0, 7, order);
        verify(market, times(2)).dispatch(eq(0), eq(7), same(order), anyMap());
    }

    @Test
    void monsterRemovesOnlyThePassingShipAndPromotesItsSuccessor()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
        var second = new PortTrade.Order(Map.of(Product.GROCERIES, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(null, null, false));
        when(market.approach(0, 7)).thenReturn(first, second, null);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        for (double t : new double[]{0, 5, 6})
            harbor.draw(1400, 900, grid, grid, t, 0, 0);
        var target = harbor.passingShip(6, SeaHunt.BITE);
        assertSame(first, target.order);
        when(market.ready()).thenReturn(false);
        assertFalse(harbor.devour(target, 7));
        when(market.ready()).thenReturn(true);
        when(market.cancel(0, 7, first)).thenReturn(true);
        assertTrue(harbor.devour(target, 7.2));
        assertFalse(harbor.devour(target, 7.3));
        verify(market).cancel(0, 7, first);
        harbor.draw(1400, 900, grid, grid, 18.1, 0, 0);
        verify(market, never()).deliver(0, 7, first);
        verify(market).deliver(0, 7, second);
        assertNull(harbor.passingShip(18.1, SeaHunt.BITE));
    }

    @Test
    void blockedTradesDoNotStopApproachingOrDepartingShips()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var order = new PortTrade.Order(Map.of(Product.CLOTHING, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(null, null, false));
        when(market.approach(0, 7)).thenReturn(order).thenReturn(null);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.draw(1400, 900, grid, grid, 0, 0, 0);
        harbor.draw(1400, 900, grid, grid, 4, 0, 0);
        var ship = harbor.getChildren().stream().filter(HarborView.Ship.class::isInstance)
                .map(HarborView.Ship.class::cast).findFirst().orElseThrow();
        double before = ship.center().getX();
        when(market.ready()).thenReturn(false);
        harbor.draw(1400, 900, grid, grid, 4.1, 0, 0);
        harbor.moveShip(5);
        assertTrue(ship.center().getX() > before + 20);
        for (double t : new double[]{6, 9.9, 10.1, 11, 25})
            harbor.draw(1400, 900, grid, grid, t, 0, 0);
        assertTrue(ship.moored);
        verify(market, never()).deliver(anyInt(), anyInt(), any());
        verify(market, never()).depart(anyInt(), anyInt(), any());
        when(market.ready()).thenReturn(true);
        harbor.draw(1400, 900, grid, grid, 26, 0, 0);
        harbor.draw(1400, 900, grid, grid, 27, 0, 0);
        verify(market).deliver(0, 7, order);
        harbor.draw(1400, 900, grid, grid, 34, 0, 0);
        verify(market).depart(0, 7, order);
        double departure = ship.center().getX();
        when(market.ready()).thenReturn(false);
        harbor.draw(1400, 900, grid, grid, 34.1, 0, 0);
        harbor.moveShip(36);
        assertTrue(ship.center().getX() > departure + 20);
    }

    @Test
    void blastFollowsTheShipInsteadOfHittingItsOldPosition()
    {
        var harbor = new HarborView();
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.draw(1400, 900, grid, grid, 0, 0, 0);
        harbor.draw(1400, 900, grid, grid, 4, 0, 0);
        var ship = harbor.getChildren().stream().filter(HarborView.Ship.class::isInstance)
                .map(HarborView.Ship.class::cast).findFirst().orElseThrow();
        var blast = new ExplosionInfo(1, 0, 4, true);
        assertTrue(HarborView.blastRing(blast, ship.center(), grid, 619, 31) <= 4);
        harbor.prepareBlast(blast);
        harbor.moveShip(8);
        assertTrue(HarborView.blastRing(blast, ship.center(), grid, 619, 31) > 4);
        try (var impacts = mockStatic(ShipImpact.class))
        {
            for (int ring = 0; ring <= 4; ring++) harbor.blastRing(blast, ring, 8);
            impacts.verifyNoInteractions();
            assertTrue(harbor.getChildren().contains(ship));
        }
    }

    @Test
    void trafficWaitUsesTicksEvenIfRealTimePassesOrAnEventBlocksTrade()
    {
        var harbor = new HarborView();
        var market = marketWithTruck();
        var order = new PortTrade.Order(Map.of(Product.CLOTHING, 30));
        var waiting = new PortTrade.Order(Map.of(Product.FURNITURE, 50));
        when(market.ready()).thenReturn(true);
        when(market.tick()).thenReturn(420);
        when(market.cargoAt(0, 7)).thenReturn(new Port.Cargo(order, waiting, false, 422));
        when(market.deliver(0, 7, order)).thenAnswer(call -> market.tick() >= 422);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        harbor.advanceTrade(0);
        harbor.advanceTrade(30);
        when(market.tick()).thenReturn(421);
        harbor.advanceTrade(40);
        verify(market, never()).depart(anyInt(), anyInt(), any());
        verify(market, never()).deliver(0, 7, waiting);
        when(market.ready()).thenReturn(false);
        when(market.tick()).thenReturn(422);
        harbor.advanceTrade(60);
        when(market.ready()).thenReturn(true);
        harbor.advanceTrade(90);
        harbor.advanceTrade(91);
        verify(market, times(3)).deliver(0, 7, order);
        harbor.advanceTrade(99);
        verify(market).depart(0, 7, order);
        harbor.advanceTrade(103);
        verify(market).deliver(0, 7, waiting);
    }
}
