package GUI;

import javafx.geometry.BoundingBox;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MissileFlightTest
{
    private final Random random = new Random(42);

    @Test
    void keepsCurrentPositionWhenTargetIsOnScreen()
    {
        assertEquals(0.7, MissileFlight.scroll(0.7, 820, 0, 660, 12));
        assertEquals(0.7, MissileFlight.scroll(0.7, 820, 0, 660, 655));
        assertEquals(0.5, MissileFlight.scroll(0.5, 0, 100, 460, 110));
    }

    @Test
    void bringsOffscreenTargetIntoViewWithoutScrollingPastMap()
    {
        assertEquals(0, MissileFlight.scroll(0.5, 820, 0, 660, -390));
        assertEquals(1, MissileFlight.scroll(0.5, 820, 0, 660, 1050));
        assertEquals(0.6, MissileFlight.scroll(0, 820, 0, 660, 822), 1e-9);
    }

    @Test
    void entryStaysInsideOverlayEvenWhenIslandExtendsBeyondWindow()
    {
        var view = new BoundingBox(0, 0, 660, 660);
        var runway = new BoundingBox(-120, -120, 900, 900);
        for (int x : new int[]{12, 330, 648})
            for (int y : new int[]{12, 330, 648})
                for (int i = 0; i < 10; i++)
                {
                    Point2D target = new Point2D(x, y);
                    Point2D start = MissileFlight.entry(view, target, random);
                    assertTrue(runway.contains(start));
                    assertFalse(view.contains(start));
                    assertTrue(start.distance(target) >= 330);
                }
    }

    @Test
    void interceptionIsOnRealShieldAndVisibleAfterPanAtEveryZoom()
    {
        for (double zoom : new double[]{0.5, 0.667, 1, 1.6})
            for (double h : new double[]{0, 0.5, 1})
                for (double v : new double[]{0, 0.5, 1})
                {
                    double size = 929 * zoom;
                    double radius = size / 2 - 4;
                    double overflow = Math.max(0, size - 660);
                    var center = new Point2D(size / 2 - overflow * h, size / 2 - overflow * v);
                    var view = new BoundingBox(0, 0, Math.min(660, size), Math.min(660, size));
                    Point2D hit = MissileFlight.interception(view, center, radius, radius, random);
                    Point2D offset = hit.subtract(center);
                    assertEquals(1, Math.pow(offset.getX() / radius, 20)
                            + Math.pow(offset.getY() / radius, 20), 1e-8);
                    double nextH = MissileFlight.scroll(h, overflow, 0, view.getWidth(), hit.getX());
                    double nextV = MissileFlight.scroll(v, overflow, 0, view.getHeight(), hit.getY());
                    assertTrue(view.contains(hit.add((h - nextH) * overflow, (v - nextV) * overflow)));
                    if (h != 0.5 || v != 0.5 || overflow == 0) assertTrue(view.contains(hit));
                    Point2D start = MissileFlight.shieldEntry(hit, hit, center, radius, radius);
                    assertTrue(start.distance(hit) > 90);
                    assertTrue(start.distance(center) > hit.distance(center));
                }
    }
}
