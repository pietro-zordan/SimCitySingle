package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CommercialTest {

    private Commercial commercial;
    private PowerPlant powerPlant;

    // Prepara una costruzione commerciale prima di ciascun test.
    @BeforeEach
    void setUp() {
        commercial = new Commercial();
        powerPlant = mock(PowerPlant.class);
    }

    // Verifica i valori iniziali della costruzione commerciale.
    @Test
    void initialValuesAreCorrect() {
        assertEquals(0, commercial.getMoneyProduction());
        assertEquals(1.0, commercial.getEconomyGrowthRate(), 0.0001);

        assertEquals(200, commercial.getPowerConsumption());
        assertEquals(-300, commercial.getPlacementPrice());
        assertEquals(30, commercial.getNumberOfEmployee());
        assertEquals(3.0, commercial.getMaxEconomyGrowthRate(), 0.0001);

        assertFalse(commercial.isPowered());
        assertEquals(0, commercial.getPollutionImpact());
        assertEquals(0, commercial.getHappinessImpact());
    }

    // Verifica la produzione economica e gli impatti quando l'edificio è alimentato.
    @Test
    void moneyAndImpactsAreProducedWithPower() {
        connectToActivePowerPlant();

        commercial.updateOfOneTick();

        assertEquals(50, commercial.getMoneyProduction());
        assertEquals(1.03, commercial.getEconomyGrowthRate(), 0.0001);

        assertEquals(150, commercial.getPollutionImpact());
        assertEquals(150, commercial.getHappinessImpact());
        assertTrue(commercial.isPowered());
    }

    @Test
    void strikeSuspendsHappinessAndReopeningRestoresStaffAdjustedImpact() {
        connectToActivePowerPlant();
        commercial.assignWorkers(15);
        assertEquals(75, commercial.getHappinessImpact());

        commercial.setOnStrike(true);
        assertTrue(commercial.isPowered());
        assertEquals(15, commercial.getWorkers());
        assertEquals(0, commercial.getHappinessImpact());

        commercial.setOnStrike(false);
        assertEquals(75, commercial.getHappinessImpact());
        commercial.assignWorkers(0);
        assertEquals(0, commercial.getHappinessImpact());
    }

    // Verifica l'assenza di produzione e impatti senza alimentazione.
    @Test
    void noMoneyOrImpactsAreProducedWithoutPower() {
        commercial.updateOfOneTick();

        assertEquals(0, commercial.getMoneyProduction());
        assertEquals(0, commercial.getPollutionImpact());
        assertEquals(0, commercial.getHappinessImpact());

        assertEquals(1.0, commercial.getEconomyGrowthRate(), 0.0001);
    }

    // Verifica che il tasso di crescita non superi il limite massimo.
    @Test
    void growthRateRespectsMaximum() {
        connectToActivePowerPlant();

        for (int tick = 0; tick < 70; tick++) {
            commercial.updateOfOneTick();
        }

        assertEquals(3.0, commercial.getEconomyGrowthRate(), 0.0001);

        assertEquals(150, commercial.getMoneyProduction());
    }

    // Verifica l'aumento della produzione dovuto al bonus economico.
    @Test
    void economicBoostIncreasesProduction() {
        connectToActivePowerPlant();
        commercial.applyEconomicBoost(1.0);

        commercial.updateOfOneTick();

        assertEquals(100, commercial.getMoneyProduction());

        commercial.removeEconomicBoost();
        commercial.updateOfOneTick();

        assertEquals(51, commercial.getMoneyProduction());
    }

    // Verifica il rifiuto di un bonus economico negativo.
    @Test
    void negativeEconomicBoostThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> commercial.applyEconomicBoost(-1.0));
    }

    // Verifica il tipo della costruzione commerciale.
    @Test
    void typeIsCommercial() {
        assertEquals(ConstructionType.COMMERCIAL, commercial.getType());
    }

    // Verifica il ripristino dei valori salvati della costruzione.
    @Test
    void restoreStateRestoresValues() {
        commercial.restoreState(0, 0, 0, 2.4, 120);

        assertEquals(2.4, commercial.getEconomyGrowthRate(), 0.0001);

        assertEquals(120, commercial.getMoneyProduction());
    }

    // Collega la costruzione di prova a una centrale attiva.
    private void connectToActivePowerPlant() {
        when(powerPlant.isActive()).thenReturn(true);
        commercial.connectToPowerPlant(powerPlant);
    }
}