package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaViewTest
{
    @Test
    void manualSeaStaysOpenUntilABlockingScene()
    {
        assertFalse(SeaView.shouldClose(false, false, false));
        assertTrue(SeaView.shouldClose(true, false, false));
        assertTrue(SeaView.shouldClose(false, true, false));
        assertTrue(SeaView.shouldClose(false, false, true));
    }
}
