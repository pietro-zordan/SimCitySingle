package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SmogTest
{
    @Test
    void smogStartsAboveTenThousandAndIsCapped()
    {
        assertEquals(0, Smog.intensity(-500));
        assertEquals(0, Smog.intensity(10_000));
        assertTrue(Smog.intensity(10_001) > 0);
        assertTrue(Smog.intensity(15_000) > Smog.intensity(10_001));
        assertEquals(1, Smog.intensity(20_000));
        assertEquals(1, Smog.intensity(Integer.MAX_VALUE));
    }

    @Test
    void hazeFadesInRealTimeAndClearsAtThreshold()
    {
        var smog = new Smog();
        assertFalse(smog.advance(0));
        smog.setPollution(18_000);
        for (int i = 1; i <= 40; i++) assertTrue(smog.advance(i / 10.0));
        smog.setPollution(10_000);
        assertTrue(smog.advance(4.1));
        for (int i = 42; i <= 80; i++) smog.advance(i / 10.0);
        assertFalse(smog.isVisible());
    }
}
