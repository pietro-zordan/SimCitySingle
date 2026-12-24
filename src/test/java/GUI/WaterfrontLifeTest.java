package GUI;

import org.junit.jupiter.api.Test;
import util.DayCycle;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class WaterfrontLifeTest
{
    @Test
    void appearancesAreSeparatedAndTheMeteorIsOnlyAtNight()
    {
        double end = 0;
        for (var scene : WaterfrontLife.Scene.values())
        {
            assertTrue(scene.earliest > end);
            end = scene.latest + scene.duration;
        }
        assertTrue(end < DayCycle.SECONDS);
        var life = new WaterfrontLife(32);
        for (int day = 0; day < 20; day++)
        {
            var seen = EnumSet.noneOf(WaterfrontLife.Scene.class);
            WaterfrontLife.Scene previous = null;
            int emptyFrames = 0;
            for (double t = 0; t < DayCycle.SECONDS; t += 0.25)
            {
                double time = day * DayCycle.SECONDS + t;
                var scene = life.sceneAt(time);
                if (scene == null)
                {
                    emptyFrames++;
                }
                else if (scene != previous)
                {
                    assertTrue(seen.add(scene));
                    if (scene == WaterfrontLife.Scene.METEOR)
                    {
                        assertEquals(1, DayNightView.lightingAt(time).moon());
                    }
                }
                previous = scene;
            }
            assertEquals(3, seen.size());
            assertTrue(emptyFrames > 0.7 * DayCycle.SECONDS / 0.25);
        }
    }

    @Test
    void nosePointsAlongTheFlightPathInBothDirections()
    {
        var life = new WaterfrontLife(32);
        boolean east = false, west = false, up = false, down = false;
        for (int day = 0; day < 20; day++)
        {
            double time = day * DayCycle.SECONDS + 49;
            while (time < day * DayCycle.SECONDS + 75 && life.sceneAt(time) == null) time += 0.1;
            assertEquals(WaterfrontLife.Scene.PLANE, life.sceneAt(time + 10));
            var a = life.flight(1400, 900);
            assertEquals(WaterfrontLife.Scene.PLANE, life.sceneAt(time + 12));
            var b = life.flight(1400, 900);
            assertEquals(Math.toDegrees(Math.atan2(b.y() - a.y(), b.x() - a.x())), a.angle(), 1e-7);
            assertTrue(a.x() > 433 && a.x() < 1052 && a.y() > 59 && a.y() < 678);
            east |= a.x() < b.x();
            west |= a.x() > b.x();
            up |= a.y() > b.y();
            down |= a.y() < b.y();
        }
        assertTrue(east && west && up && down);
    }

    @Test
    void jumpingAheadAndRedrawingDoNotRestartTheAnimation()
    {
        var life = new WaterfrontLife(111);
        double time = 3 * DayCycle.SECONDS + 49;
        while (time < 3 * DayCycle.SECONDS + 75 && life.sceneAt(time) == null) time++;
        assertEquals(WaterfrontLife.Scene.PLANE, life.sceneAt(time));
        assertNull(life.sceneAt(time + 60));
        assertEquals(WaterfrontLife.Scene.PLANE, life.sceneAt(time));
        assertEquals(WaterfrontLife.Scene.PLANE, life.sceneAt(time));
    }
}
