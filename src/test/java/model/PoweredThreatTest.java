package model;

import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import static org.junit.jupiter.api.Assertions.*;

class PoweredThreatTest
{
    @Test
    void bothThreatsNeedRoadAndActivePower()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        City city = new City(grid, new StandardPolicy());
        CrimeManager crime = new CrimeManager(city, grid);
        TerrorManager terror = new TerrorManager(city, grid);
        assertFalse(crime.placeCriminalActivity(20));
        assertFalse(terror.placeTG());

        PowerPlant plant = new PowerPlant();
        grid.placeConstruction(plant, 9, 10);
        plant.suspend();
        assertFalse(crime.placeCriminalActivity(20));
        assertFalse(terror.placeTG());
        plant.resume();
        assertTrue(crime.placeCriminalActivity(20));
        assertTrue(terror.placeTG());
        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof CriminalActivity || construction instanceof TerroristicGroup)
            {
                assertTrue(construction.isRoadConnected());
                assertTrue(construction.isPowered());
            }
        }
    }

    @Test
    void savedAssignmentsKeepTheSameCentralAndMilitaryCooldown()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new PowerPlant(), 5, 5);
        grid.restoreConstruction(new PowerPlant(), 5, 7);
        grid.restoreConstruction(new MilitaryBase(), 5, 6);
        grid.rebuildConnectionsAfterLoad();
        MilitaryBase base = (MilitaryBase) grid.getCell(5, 6).getConstruction();
        base.registerCriminalActivityRemoval(100);
        controller.Controller controller = new controller.Controller(grid, new StandardPolicy(), 3000, 100, 0);
        Grid restored = controller.createProgress().restoreGrid();
        MilitaryBase saved = (MilitaryBase) restored.getCell(5, 6).getConstruction();
        assertSame(restored.getCell(5, 5).getConstruction(), saved.getConnectedPowerPlant());
        assertFalse(saved.canRemoveCriminalActivity(111));
        assertTrue(saved.canRemoveCriminalActivity(112));
    }
}
