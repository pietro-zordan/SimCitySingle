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
    @Test
    void passesTheQueueAndDepartingCargoOnEveryCoast()
    {
        for (var cell : new int[][]{{0, 7}, {11, 19}, {19, 10}, {5, 0}})
        {
            voyage(cell[0], cell[1], 0.7, false);
            voyage(cell[0], cell[1], 1, true);
        }
    }

    private void voyage(int row, int col, double zoom, boolean departures)
    {
        var island = new BoundingBox(430, 90, 619*zoom, 619*zoom);
        var harbor = new HarborView();
        var market = mock(CargoView.class);
        var first = new PortTrade.Order(Map.of(Product.CLOTHING, 50));
        var second = new PortTrade.Order(Map.of(Product.GROCERIES, 30));
        when(market.ready()).thenReturn(true);
        when(market.cargoAt(row, col)).thenReturn(new Port.Cargo(first, second, true));
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(row, col, true);
        harbor.draw(1400, 900, island, island, 0, 0, 0);
        when(market.ready()).thenReturn(departures);
        var cruise = new CruiseShip();
        var shuttle = new CruiseShuttle(new StreetTraffic(new Random(5)), cell -> false);
        assertTrue(cruise.launch(0, harbor, shuttle));
        var dock = harbor.cruiseDock(cruise.pier());
        boolean vertical = col == 0 || col == 19;
        int encounters = 0;
        for (int i = 0; i < 800; i++)
        {
            double time = i/20.0;
            if (i%4 == 0)
            {
                harbor.draw(1400, 900, island, island, time, 0, 0);
                cruise.update(time, 1400, 900, harbor.cruiseDock(cruise.pier()));
            }
            else
            {
                harbor.moveShip(time);
                cruise.move(time);
            }
            double x = cruise.getLayoutX()+230, y = cruise.getLayoutY()+81;
            for (var node : harbor.getChildren())
            {
                if (!(node instanceof HarborView.Ship ship)) continue;
                double dx = Math.abs(ship.center().getX() - x);
                double dy = Math.abs(ship.center().getY() - y);
                if ((vertical ? dy : dx) > 152*cruise.getScaleX() + 0.75*dock.unit()) continue;
                encounters++;
                assertTrue((vertical ? dx : dy) >= 50*cruise.getScaleX() + 0.36*dock.unit(),
                        dock.side() + " at " + time);
            }
            if (!departures && time == 16)
            {
                assertTrue(Math.abs(vertical ? x-dock.x() : y-dock.y()) < 1.2*dock.unit());
                if (vertical || row == 19)
                {
                    var small = new BoatTraffic.Trip(BoatTraffic.Type.YACHT, 0, 42, vertical, col == 0, 1);
                    var boat = new BoatTraffic.Pose(x, y, dock.unit()/64, 0);
                    var free = cruise.pass(small, boat);
                    assertTrue(Math.hypot(free.x()-x, free.y()-y) > dock.unit());
                }
            }
        }
        assertTrue(encounters > 0);
        cruise.update(CruiseShip.END, 1400, 900, dock);
        assertFalse(cruise.active());
    }
}
