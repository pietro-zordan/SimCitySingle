package model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WasteTreatmentPlantTest
{
    // Verifica che l'impianto consumi energia senza modificare i costi.
    @Test
    void requiresPowerAndKeepsOriginalCosts()
    {
        WasteTreatmentPlant plant = new WasteTreatmentPlant();

        assertTrue(plant.requiresPower());
        assertEquals(400, plant.getPowerConsumption());
        assertEquals(160, plant.getMaintenanceCost());
        assertEquals(-1600, plant.getPlacementPrice());
        assertEquals(70, plant.getUnlockTick());
    }

    // Verifica lo smaltimento prima, durante e dopo un blackout.
    @Test
    void pollutionReductionRequiresActivePowerPlant()
    {
        WasteTreatmentPlant plant = new WasteTreatmentPlant();
        PowerPlant powerPlant = new PowerPlant();

        assertFalse(plant.isPowered());
        assertEquals(0, plant.getPollutionImpact());

        plant.connectToPowerPlant(powerPlant);
        assertEquals(-1200, plant.getPollutionImpact());

        powerPlant.suspend();
        assertEquals(0, plant.getPollutionImpact());
        assertEquals(160, plant.getMaintenanceCost());

        powerPlant.resume();
        assertEquals(-1200, plant.getPollutionImpact());

        plant.disconnectFromPowerPlant();
        assertEquals(0, plant.getPollutionImpact());
    }

    // Verifica che l'impianto venga conteggiato nella rete anche dopo il caricamento.
    @Test
    void wasteTreatmentPlantUsesGridCapacity()
    {
        Grid grid = new Grid();
        PowerPlant powerPlant = new PowerPlant();
        WasteTreatmentPlant plant = new WasteTreatmentPlant();

        grid.restoreConstruction(powerPlant, 10, 10);
        grid.restoreConstruction(plant, 10, 11);
        grid.rebuildConnectionsAfterLoad();

        assertTrue(plant.isPowered());
        assertEquals(400, grid.getEnergyConsumed());
        assertEquals(400, grid.getTotalEnergyDemand());

        for (int i = 0; i < 10; i++)
        {
            grid.restoreConstruction(new Industrial(), 0, i);
        }

        assertFalse(grid.canSupportConstruction(new WasteTreatmentPlant()));
    }
}
