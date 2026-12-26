package model;

import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import static org.junit.jupiter.api.Assertions.*;

class OperatingCostTest
{
    @Test
    void marginalRatesApplyOnlyAboveEachThreshold()
    {
        assertEquals(0, City.administrativeCost(500));
        assertEquals(1, City.administrativeCost(504));
        assertEquals(250, City.administrativeCost(1500));
        assertEquals(251, City.administrativeCost(1501));
        assertEquals(1000, City.administrativeCost(3000));
        assertEquals(1004, City.administrativeCost(3005));
        assertEquals(1200, City.administrativeCost(3250));
    }

    @Test
    void serviceCostsAreChargedOncePerTickAndStopAtRemoval()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new MilitaryBase(), 5, 5);
        grid.restoreConstruction(new FireStation(), 6, 5);
        grid.restoreConstruction(new Port(), 0, 5);
        City city = new City(grid, new StandardPolicy(), 2000);
        city.refreshStatistics();
        assertEquals(500, city.getMaintenance());
        city.updateOfOneTick();
        assertEquals(1500, city.getBudget());
        grid.removeConstruction(0, 5);
        city.updateOfOneTick();
        assertEquals(1050, city.getBudget());
    }
}
