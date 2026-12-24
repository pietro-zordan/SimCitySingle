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
