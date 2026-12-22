package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResidentialTest {

    private Residential residential;

    // Prepara una residenza prima di ciascun test.
    @BeforeEach
    void setUp() {
        residential = new Residential();
    }

    // Verifica i valori iniziali della residenza.
    @Test
    void initialValuesAreCorrect() {
        assertEquals(10, residential.getPopulation());
        assertEquals(1, residential.getPopulationGrowthRate());
        assertEquals(1, residential.getPopulationDecreaseRate());
        assertEquals(100, residential.getPowerConsumption());
        assertEquals(-200, residential.getPlacementPrice());
        assertEquals(0, residential.getMoneyProduction());

        assertTrue(residential.requiresPower());
        assertFalse(residential.isPowerPlantConnected());
        assertFalse(residential.hasNoPopulation());
        assertFalse(residential.mustBeRemoved());
    }

    // Verifica che la popolazione diminuisca in assenza di energia.
    @Test
    void populationDecreasesWithoutPower() {
        residential.updateOfOneTick();

        assertEquals(9, residential.getPopulation());
        assertEquals(2, residential.getPopulationDecreaseRate());
        assertEquals(1, residential.getPopulationGrowthRate());
    }

    // Verifica che la popolazione cresca quando la residenza è alimentata.
    @Test
    void populationIncreasesWithPower() {
        PowerPlant powerPlant = mock(PowerPlant.class);
        when(powerPlant.isActive()).thenReturn(true);

        residential.connectToPowerPlant(powerPlant);
        residential.updateOfOneTick();

        assertEquals(11, residential.getPopulation());
        assertEquals(2, residential.getPopulationGrowthRate());
        assertEquals(1, residential.getPopulationDecreaseRate());

        assertTrue(residential.isPowerPlantConnected());
        assertSame(powerPlant, residential.getConnectedPowerPlant());
    }

    // Verifica che la popolazione diminuisca se la centrale collegata è inattiva.
    @Test
    void populationDecreasesWithInactivePowerPlant() {
        PowerPlant powerPlant = mock(PowerPlant.class);
        when(powerPlant.isActive()).thenReturn(false);

        residential.connectToPowerPlant(powerPlant);
        residential.updateOfOneTick();

        assertEquals(9, residential.getPopulation());
        assertTrue(residential.isPowerPlantConnected());
        assertFalse(residential.isPowered());
    }

    // Verifica che la popolazione rispetti i limiti massimi previsti.
    @Test
    void populationRespectsMaximumValues() {
        PowerPlant powerPlant = mock(PowerPlant.class);
        when(powerPlant.isActive()).thenReturn(true);

        residential.connectToPowerPlant(powerPlant);

        for (int tick = 0; tick < 20; tick++) {
            residential.updateOfOneTick();
        }

        assertEquals(50, residential.getPopulation());
        assertEquals(5, residential.getPopulationGrowthRate());
    }

    // Verifica che una residenza senza abitanti debba essere rimossa.
    @Test
    void zeroPopulationRequiresRemoval() {
        for (int tick = 0; tick < 20; tick++) {
            residential.updateOfOneTick();
        }

        assertEquals(0, residential.getPopulation());
        assertEquals(5, residential.getPopulationDecreaseRate());

        assertTrue(residential.hasNoPopulation());
        assertTrue(residential.mustBeRemoved());
    }

    // Verifica il tipo della costruzione residenziale.
    @Test
    void typeIsResidential() {
        assertEquals(ConstructionType.RESIDENTIAL, residential.getType());
    }

    // Verifica il ripristino dei valori salvati della residenza.
    @Test
    void restoreStateRestoresValues() {
        residential.restoreState(37, 4, 3, 0, 0);

        assertEquals(37, residential.getPopulation());
        assertEquals(4, residential.getPopulationGrowthRate());
        assertEquals(3, residential.getPopulationDecreaseRate());
    }
}