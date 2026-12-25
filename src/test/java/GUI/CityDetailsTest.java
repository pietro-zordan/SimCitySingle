package GUI;

import org.junit.jupiter.api.Test;
import util.DayCycle;

import static org.junit.jupiter.api.Assertions.*;

class CityDetailsTest
{
    @Test
    void treesWiltAfterThreeFullDryDaysAndRecoverAfterAShortShower()
    {
        var park = new ParkWeather();
        double days = 3 * DayCycle.SECONDS;
        assertEquals(0, park.update(days - 1, 0));
        assertEquals(0, park.update(days, 0));
        assertEquals(0.5, park.update(days + 10, 0));
        assertEquals(1, park.update(days + 20, 0));
        assertEquals(1, park.update(days + 21, 0.1));
        assertEquals(0.5, park.update(days + 23.5, 0));
        assertEquals(0, park.update(days + 26, 0));
        assertEquals(0, park.update(2 * days, 0));
        assertEquals(1, park.update(2 * days + 42, 0));
    }

    @Test
    void leavesNeedAnExistingParkWithoutSnow()
    {
        var details = new CityDetails();
        var cell = new StreetTraffic.Cell(3, 5);
        details.updatePark(cell, 155, 93, true);
        assertFalse(details.update(0, 1));
        assertTrue(details.update(16, 0));
        assertFalse(details.update(21, 0));
        details.updatePark(cell, 155, 93, false);
        assertFalse(details.update(33, 0));
    }

    @Test
    void dustSmokeAndLightningMarksExpireWithoutATick()
    {
        for (var kind : CityDetails.Kind.values())
        {
            var details = new CityDetails();
            details.add(kind, 30, 50, 1);
            assertTrue(details.update(1 + kind.lifetime / 2, 0));
            assertFalse(details.update(1 + kind.lifetime + 0.01, 0));
        }
    }
}
