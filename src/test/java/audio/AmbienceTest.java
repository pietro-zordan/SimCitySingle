package audio;

import org.junit.jupiter.api.Test;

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
    void crossfadesWithoutGapsAcrossTwoDays()
    {
        for (int i = 0; i <= 12000; i++)
        {
            double power = 0;
            int active = 0;
            for (Ambience phase : Ambience.values())
            {
                double gain = phase.gain(i / 100.0, 60);
                assertTrue(gain >= 0 && gain <= 1);
                if (gain > 0)
                {
                    active++;
                }
                power += gain * gain;
            }
            assertTrue(active <= 2);
            assertEquals(1, power, 1e-10);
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
