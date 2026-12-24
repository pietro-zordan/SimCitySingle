package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TickGateTest
{
    @Test
    void repeatedClicksAreIgnoredUntilTheCooldownEnds()
    {
        TickGate gate = new TickGate();
        for (int tick = 0; tick < 100; tick++)
        {
            assertTrue(gate.tryStart());
            for (int click = 0; click < 1000; click++)
            {
                assertTrue(gate.isBusy());
                assertFalse(gate.tryStart());
            }
            gate.finishCooldown();
            assertFalse(gate.isBusy());
        }
    }
}
