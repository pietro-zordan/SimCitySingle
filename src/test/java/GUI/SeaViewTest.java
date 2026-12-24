package GUI;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SeaViewTest
{
    @Test
    void seaIsVisibleOnlyDuringTheTenPreviewTicks()
    {
        assertFalse(SeaView.isVisibleAt(19));
        for (int tick = 20; tick < 30; tick++)
        {
            assertTrue(SeaView.isVisibleAt(tick));
        }
        assertFalse(SeaView.isVisibleAt(30));
        assertFalse(SeaView.isVisibleAt(510));
    }
}
