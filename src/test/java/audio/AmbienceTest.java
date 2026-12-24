package audio;

import org.junit.jupiter.api.Test;
import util.DayCycle;

import static org.junit.jupiter.api.Assertions.*;

class AmbienceTest
{
    @Test
    void matchesSkyAtDawnDaySunsetAndNight()
    {
        for (double period : new double[]{60, 300})
        {
            assertEquals(1, Ambience.DAWN.gain(0, period));
            assertEquals(1, Ambience.DAY.gain(period * 0.25, period));
            assertEquals(1, Ambience.DUSK.gain(period * 0.54, period));
            assertEquals(1, Ambience.NIGHT.gain(period * 0.78, period));
            assertEquals(0, Ambience.NIGHT.gain(0, period));
            assertEquals(1, Ambience.DAWN.gain(period, period));
        }
    }

    @Test
    void fiveMinuteCycleSwitchesWithTheSkyWithoutOverlap()
    {
        double[] boundaries = {291, 16.5, 141, 181.5};
        Ambience[] phases = Ambience.values();
        for (int i = 0; i < phases.length; i++)
        {
            Ambience before = phases[(i + 3) % 4];
            Ambience after = phases[i];
            for (double offset : new double[]{0, 300})
            {
                double time = boundaries[i] + offset;
                assertEquals(1, before.gain(time - 1, 300), 1e-9);
                assertEquals(0, after.gain(time - 0.4, 300), 1e-9);
                assertEquals(0.5, before.gain(time - 0.4, 300), 1e-9);
                assertEquals(0, before.gain(time, 300), 1e-9);
                assertEquals(0, after.gain(time, 300), 1e-9);
                assertEquals(0.5, after.gain(time + 0.4, 300), 1e-9);
                assertEquals(0, before.gain(time + 0.4, 300), 1e-9);
                assertEquals(1, after.gain(time + 1, 300), 1e-9);
            }
        }
    }

    @Test
    void neverPlaysTwoPhaseTracksAtOnce()
    {
        for (int i = 0; i <= 60000; i++)
        {
            double total = 0;
            int active = 0;
            DayCycle.Blend blend = DayCycle.blend(i / 100.0, 300);
            DayCycle.Phase dominant = blend.progress() < 0.5 ? blend.from() : blend.to();
            for (Ambience phase : Ambience.values())
            {
                double gain = phase.gain(i / 100.0, 300);
                assertTrue(gain >= 0 && gain <= 1);
                if (gain > 0)
                {
                    active++;
                    assertEquals(dominant.name(), phase.name());
                }
                total += gain;
            }
            assertTrue(active <= 1);
            assertTrue(total <= 1);
        }
    }

    @Test
    void includesAmbienceSeaAndNavigationClips()
    {
        for (Ambience phase : Ambience.values())
        {
            assertNotNull(getClass().getResource("/music-effects/" + phase.file), phase.file);
        }
        for (String sound : new String[]{"theme", "breach", "plunge"})
        {
            assertNotNull(getClass().getResource("/music-effects/sea_" + sound + ".wav"), sound);
        }
        for (String action : new String[]{"home", "restart", "achievements", "new_game"})
        {
            assertNotNull(getClass().getResource("/music-effects/menu_" + action + ".wav"), action);
        }
    }
}
