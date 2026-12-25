package GUI;

import javafx.geometry.BoundingBox;
import org.junit.jupiter.api.Test;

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
}
