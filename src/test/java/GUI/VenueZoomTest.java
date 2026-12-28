package GUI;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VenueZoomTest
{
    @Test void cropAndLensRemainInsideTheGridEvenAtTheCoast()
    {
        for (int position = 15; position < 619; position += 31)
        {
            double crop = VenueZoom.origin(position, 619, 100, 0);
            double lens = VenueZoom.origin(position, 619, 300, 12);
            assertTrue(crop >= 0 && crop + 100 <= 619);
            assertTrue(lens >= 12 && lens + 300 <= 619 - 12);
            assertTrue(position >= crop && position <= crop + 100);
        }
        assertEquals(275, VenueZoom.origin(325, 619, 100, 0));
        assertEquals(175, VenueZoom.origin(325, 619, 300, 12));
    }
}
