package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PowerPlantTest
{
    private PowerPlant powerPlant;

    // Prepara una centrale elettrica prima di ciascun test.
    @BeforeEach
    void setUp()
    {
        powerPlant = new PowerPlant();
    }

    // Verifica i valori iniziali della centrale.
    @Test
    void initialValuesAreCorrect()
    {
        assertTrue(powerPlant.isActive());
        assertTrue(powerPlant.isPowered());

        assertEquals(6000, powerPlant.getPowerGenerated());

        assertEquals(6000, powerPlant.getPowerCapacity());

        assertEquals(200, powerPlant.getPollutionImpact());

        assertEquals(-800, powerPlant.getPlacementPrice());
        assertEquals(40, powerPlant.getMaintenanceCost());

        assertEquals(0, powerPlant.getPowerConsumption());

        assertFalse(powerPlant.requiresPower());

        assertEquals(ConstructionType.POWER_PLANT, powerPlant.getType());
    }

    // Verifica che la sospensione interrompa la produzione energetica.
    @Test
    void suspensionStopsProduction()
    {
        powerPlant.suspend();

        assertFalse(powerPlant.isActive());

        assertFalse(powerPlant.isPowered());

        assertEquals(0, powerPlant.getPowerGenerated());

        assertEquals(0, powerPlant.getPollutionImpact());
    }

    // Verifica che la riattivazione ripristini la produzione.
    @Test
    void resumeRestoresProduction()
    {
        powerPlant.suspend();
        powerPlant.resume();

        assertTrue(powerPlant.isActive());

        assertTrue(powerPlant.isPowered());

        assertEquals(6000, powerPlant.getPowerGenerated());
    }
}
