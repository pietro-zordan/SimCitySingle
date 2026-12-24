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
            assertEquals(1, Ambience.DAWN.gain(period * 0.10, period));
            assertEquals(1, Ambience.DAY.gain(period * 0.35, period));
            assertEquals(1, Ambience.DUSK.gain(period * 0.64, period));
            assertEquals(1, Ambience.NIGHT.gain(period * 0.88, period));
            assertEquals(1, Ambience.NIGHT.gain(period, period));
        }
    }

    @Test
    void fiveMinuteCycleSwitchesWithTheSky()
    {
        for (double offset : new double[]{0, 300})
        {
            assertEquals(1, Ambience.NIGHT.gain(offset, 300), 1e-9);
            assertEquals(1, Ambience.DAWN.gain(offset + DayCycle.DAWN * 300, 300), 1e-9);
            assertEquals(1, Ambience.DAY.gain(offset + DayCycle.DAY * 300, 300), 1e-9);
            assertEquals(1, Ambience.DAY.gain(offset + DayCycle.LATE_DAY * 300, 300), 1e-9);
            assertEquals(1, Ambience.DUSK.gain(offset + DayCycle.SUNSET * 300, 300), 1e-9);
            assertEquals(1, Ambience.NIGHT.gain(offset + DayCycle.NIGHT * 300, 300), 1e-9);
            double sunrise = offset + (DayCycle.DAWN_START + DayCycle.DAWN) * 150;
            assertEquals(0.5, Ambience.NIGHT.gain(sunrise, 300), 1e-9);
            assertEquals(0.5, Ambience.DAWN.gain(sunrise, 300), 1e-9);
        }
    }

    @Test
    void crossfadesWithoutGapsAcrossTwoDays()
    {
        for (int i = 0; i <= 60000; i++)
        {
            double total = 0;
            int active = 0;
            for (Ambience phase : Ambience.values())
            {
                double gain = phase.gain(i / 100.0, 300);
                assertTrue(gain >= 0 && gain <= 1);
                if (gain > 0)
                {
                    active++;
                }
                total += gain;
                assertEquals(DayCycle.blend(i / 100.0, 300).weight(DayCycle.Phase.valueOf(phase.name())), gain, 1e-10);
            }
            assertTrue(active <= 2);
            assertEquals(1, total, 1e-10);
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
