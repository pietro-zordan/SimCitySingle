package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TickGateTest
{
    @Test
    void longPressStopsAtFiveOrAtTheFirstEvent()
    {
        for (int stop : new int[]{3, 5})
        {
            TickGate gate = new TickGate();
            int left = TickGate.LONG_PRESS_TICKS;
            int completed = 0;
            while (left > 0)
            {
                assertTrue(gate.tryStart(left));
                assertFalse(gate.tryStart(5));
                completed++;
                if (completed == 3 && stop == 3) gate.cancelSequence();
                left = gate.finishCooldown();
                assertEquals(0, gate.finishCooldown());
            }
            assertEquals(stop, completed);
            assertTrue(gate.tryStart(1));
            assertEquals(0, gate.finishCooldown());
        }
    }

    @Test
    void repeatedClicksAreIgnoredUntilTheCooldownEnds()
    {
        TickGate gate = new TickGate();
        for (int tick = 0; tick < 100; tick++)
        {
            assertTrue(gate.tryStart(1));
            for (int click = 0; click < 1000; click++)
            {
                assertTrue(gate.isBusy());
                assertFalse(gate.tryStart(1));
            }
            assertEquals(0, gate.finishCooldown());
            assertFalse(gate.isBusy());
        }
    }
}
