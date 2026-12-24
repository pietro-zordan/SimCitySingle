package audio;

import audio.DaytimeSounds.Cue;
import audio.DaytimeSounds.Setting;
import org.junit.jupiter.api.Test;
import util.DayCycle;

import java.util.EnumSet;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DaytimeSoundsTest
{
    private static final double PERIOD = DayCycle.SECONDS;

    @Test
    void keepsTheSameSettingAfterAnInterruptionAndRotatesEveryDay()
    {
        DaytimeSounds sounds = new DaytimeSounds(new Random(5));
        Setting last = null;
        var seen = EnumSet.noneOf(Setting.class);
        for (int day = 0; day < 60; day++)
        {
            double start = day * PERIOD + 17;
            Setting current = sounds.select(start, PERIOD);
            assertNotEquals(last, current);
            assertTrue(seen.add(current));
            sounds.pause(start + 3);
            sounds.setPopulation(1500);
            assertSame(current, sounds.select(start + 80, PERIOD));
            if (seen.size() == 3)
            {
                seen.clear();
            }
            last = current;
        }
    }

    @Test
    void leavesRoomForEventsAndSunset()
    {
        DaytimeSounds sounds = new DaytimeSounds(new Random(4));
        sounds.select(17, PERIOD);
        sounds.pause(32);
        assertNull(sounds.nextCue(35, PERIOD));
        assertEquals(0.22, sounds.backgroundGain(32));
        assertEquals(1, sounds.backgroundGain(35));
        assertNotNull(sounds.nextCue(36, PERIOD));
        assertNull(sounds.nextCue(135, PERIOD));
        assertNull(sounds.nextCue(200, PERIOD));
        sounds.reset();
        sounds.select(17, PERIOD);
        assertNotNull(sounds.nextCue(28, PERIOD));
    }

    @Test
    void aLargerCityHasMoreActivityWithoutStackingEffects()
    {
        int[] town = counts(0);
        int[] city = counts(3000);
        assertTrue(city[0] > town[0]);
        assertTrue(city[1] > town[1]);
    }

    private int[] counts(int population)
    {
        DaytimeSounds sounds = new DaytimeSounds(new Random(42));
        sounds.setPopulation(population);
        int total = 0;
        int urban = 0;
        int lastCafe = -3;
        for (int day = 0; day < 60; day++)
        {
            double start = day * PERIOD;
            Setting setting = sounds.select(start + 17, PERIOD);
            var seen = EnumSet.noneOf(Cue.class);
            double previous = 0;
            for (double t = start + 17; t < start + 141; t += 0.25)
            {
                Cue cue = sounds.nextCue(t, PERIOD);
                if (cue == null)
                {
                    continue;
                }
                assertTrue(t - previous >= 15);
                assertTrue(seen.add(cue));
                assertEquals(1, Ambience.DAY.gain(t + 6, PERIOD));
                assertFalse(setting == Setting.PLAZA && cue == Cue.FOUNTAIN);
                if (cue == Cue.CAFE)
                {
                    assertTrue(day - lastCafe >= 3);
                    lastCafe = day;
                }
                if (cue == Cue.CAR || cue == Cue.TRAM || cue == Cue.VOICES)
                {
                    urban++;
                }
                previous = t;
                total++;
            }
        }
        assertTrue(lastCafe >= 57);
        return new int[]{total, urban};
    }

    @Test
    void allNewClipsAreBundled()
    {
        for (Setting setting : Setting.values())
        {
            assertNotNull(getClass().getResource("/music-effects/" + setting.file));
        }
        for (Cue cue : Cue.values())
        {
            assertNotNull(getClass().getResource("/music-effects/" + cue.file));
        }
        assertNotNull(getClass().getResource("/music-effects/parchment.wav"));
    }
}
