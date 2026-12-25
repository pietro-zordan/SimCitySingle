package GUI;

import javafx.geometry.BoundingBox;
import model.Port;
import model.PortTrade;
import model.Product;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

class HarborViewTest
{
    private final BoundingBox grid = new BoundingBox(430, 60, 619, 619);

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
    void onlyTheDockedShipCanSellAndItRetriesOncePerTick()
    {
        var harbor = new HarborView();
        var market = mock(CargoView.class);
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

        // Se lo zoom nasconde il porto, il tempo di sosta non scade.
        var cropped = new BoundingBox(430, 200, 619, 479);
        harbor.draw(1400, 900, grid, cropped, 17, 0, 0);
        harbor.draw(1400, 900, grid, cropped, 40, 0, 0);
        harbor.draw(1400, 900, grid, grid, 47, 0, 0);
        verify(market, never()).depart(0, 7, first);
        harbor.draw(1400, 900, grid, grid, 49, 0, 0);
        verify(market).depart(0, 7, first);
        verify(market, never()).deliver(0, 7, waiting);
        harbor.draw(1400, 900, grid, grid, 52, 0, 0);
        verify(market).deliver(0, 7, waiting);
    }

    @Test
    void monsterRemovesOnlyThePassingShipAndPromotesItsSuccessor()
    {
        var harbor = new HarborView();
        var market = mock(CargoView.class);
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
}
