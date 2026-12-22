package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IndustrialTest {

    private Industrial industrial;
    private PowerPlant powerPlant;

    // Prepara una costruzione industriale prima di ciascun test.
    @BeforeEach
    void setUp() {
        industrial = new Industrial();
        powerPlant = mock(PowerPlant.class);
    }

    // Verifica i valori iniziali dell'industria.
    @Test
    void initialValuesAreCorrect() {
        assertEquals(0, industrial.getMoneyProduction());
        assertEquals(1.0, industrial.getEconomyGrowthRate(), 0.0001);

        assertEquals(1000, industrial.getPowerConsumption());
        assertEquals(-600, industrial.getPlacementPrice());
        assertEquals(100, industrial.getNumberOfEmployee());
        assertEquals(3.5, industrial.getMaxEconomyGrowthRate(), 0.0001);

        assertFalse(industrial.isPowered());
        assertEquals(0, industrial.getPollutionImpact());
        assertEquals(0, industrial.getHappinessImpact());
    }

    // Verifica la produzione economica e gli impatti quando l'industria è alimentata.
    @Test
    void moneyAndImpactsAreProducedWithPower() {
        connectToActivePowerPlant();

        industrial.updateOfOneTick();

        assertEquals(120, industrial.getMoneyProduction());
        assertEquals(1.03, industrial.getEconomyGrowthRate(), 0.0001);

        assertEquals(600, industrial.getPollutionImpact());
        assertEquals(-200, industrial.getHappinessImpact());
        assertTrue(industrial.isPowered());
    }

    // Verifica l'assenza di produzione e impatti senza alimentazione.
    @Test
    void noMoneyOrImpactsAreProducedWithoutPower() {
        industrial.updateOfOneTick();

        assertEquals(0, industrial.getMoneyProduction());
        assertEquals(0, industrial.getPollutionImpact());
        assertEquals(0, industrial.getHappinessImpact());

        assertEquals(1.0, industrial.getEconomyGrowthRate(), 0.0001);
    }

    // Verifica che il tasso di crescita rispetti il limite massimo.
    @Test
    void growthRateRespectsMaximum() {
        connectToActivePowerPlant();

        for (int tick = 0; tick < 90; tick++) {
            industrial.updateOfOneTick();
        }

        assertEquals(3.5, industrial.getEconomyGrowthRate(), 0.0001);

        assertEquals(420, industrial.getMoneyProduction());
    }

    // Verifica il tipo della costruzione industriale.
    @Test
    void typeIsIndustrial() {
        assertEquals(ConstructionType.INDUSTRIAL, industrial.getType());
    }

    // Verifica il ripristino dei valori salvati dell'industria.
    @Test
    void restoreStateRestoresValues() {
        industrial.restoreState(0, 0, 0, 3.2, 384);

        assertEquals(3.2, industrial.getEconomyGrowthRate(), 0.0001);

        assertEquals(384, industrial.getMoneyProduction());
    }

    // Un vecchio tasso oltre il limite non deve sovrascrivere quello valido.
    @Test
    void restoreStateRejectsGrowthAboveCurrentLimit() {
        industrial.restoreState(0, 0, 0, 4.2, 800);
        assertEquals(1.0, industrial.getEconomyGrowthRate(), 0.0001);
        assertEquals(800, industrial.getMoneyProduction());
    }

    // Collega l'industria di prova a una centrale attiva.
    private void connectToActivePowerPlant() {
        when(powerPlant.isActive()).thenReturn(true);
        industrial.connectToPowerPlant(powerPlant);
    }
}