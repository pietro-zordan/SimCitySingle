package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaJumpTest
{
    @Test
    void everyFifteenthJumpIsAcrobatic()
    {
        for (int jump = 1; jump <= 46; jump++)
        {
            boolean expected = jump == 15 || jump == 30 || jump == 45;
            assertEquals(expected, SeaJump.isAcrobatic(jump - 1));
        }
    }

    @Test
    void oneFullRollBetweenTakeoffAndLanding()
    {
        assertEquals(0, SeaJump.rollAngle(0.20));
        assertEquals(Math.PI, SeaJump.rollAngle(0.50), 1e-9);
        assertEquals(2 * Math.PI, SeaJump.rollAngle(0.80), 1e-9);
        for (int i = 1; i <= 100; i++)
        {
            assertTrue(SeaJump.rollAngle(i / 100.0) >= SeaJump.rollAngle((i - 1) / 100.0));
        }
    }
}
