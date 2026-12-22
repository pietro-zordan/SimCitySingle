package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EconomicBuildingTest {

    // Sottoclasse concreta di supporto per testare EconomicBuilding
    private static class TestEconomicBuilding extends EconomicBuilding {
        private boolean powered = true;

        // Crea un edificio economico di prova con parametri controllabili.
        public TestEconomicBuilding() {
            super(10, 100);
        }

        // Imposta lo stato di alimentazione simulato dell'edificio di prova.
        public void setPowered(boolean powered) {
            this.powered = powered;
        }

        // Restituisce lo stato di alimentazione simulato.
        @Override
        public boolean isPowered() {
            return powered;
        }

        // Restituisce il tipo dell'edificio economico di prova.
        @Override
        public ConstructionType getType() {
            return ConstructionType.COMMERCIAL;
        }

        // Restituisce il tasso di crescita economica massimo per il test.
        @Override
        public double getMaxEconomyGrowthRate() {
            return 1.5;
        }

        // Restituisce la produzione iniziale prevista dall'edificio di prova.
        @Override
        protected double getBaseMoneyProduction() {
            return 100.0;
        }

        // Restituisce la produzione massima prevista dall'edificio di prova.
        @Override
        protected int getMaxMoneyProduction() {
            return 150;
        }
    }

    private TestEconomicBuilding building;

    // Inizializza l'edificio economico prima di ciascun test.
    @BeforeEach
    void setUp() {
        building = new TestEconomicBuilding();
    }

    // Verifica i valori iniziali dell'edificio economico.
    @Test
    void testInitialValues() {
        assertEquals(1.0, building.getEconomyGrowthRate());
        assertEquals(0, building.getMoneyProduction());
    }

    // Verifica la crescita della produzione a ogni tick fino al limite.
    @Test
    void testProgressiveGrowthTickByTickUntilCap() {
        building.updateOfOneTick();
        assertEquals(100, building.getMoneyProduction());
        assertEquals(1.1, building.getEconomyGrowthRate(), 0.001);

        building.updateOfOneTick();
        assertEquals(110, building.getMoneyProduction());
        assertEquals(1.2, building.getEconomyGrowthRate(), 0.001);

        building.updateOfOneTick();
        assertEquals(120, building.getMoneyProduction());
        assertEquals(1.3, building.getEconomyGrowthRate(), 0.001);

        building.updateOfOneTick();
        assertEquals(130, building.getMoneyProduction());
        assertEquals(1.4, building.getEconomyGrowthRate(), 0.001);

        building.updateOfOneTick();
        assertEquals(140, building.getMoneyProduction());
        assertEquals(1.5, building.getEconomyGrowthRate(), 0.001);

        building.updateOfOneTick();
        assertEquals(150, building.getMoneyProduction());
        assertEquals(1.5, building.getEconomyGrowthRate(), 0.001);
    }

    // Verifica che l'edificio non produca denaro senza alimentazione.
    @Test
    void testNoProductionWhenNotPowered() {
        building.updateOfOneTick();
        assertTrue(building.getMoneyProduction() > 0);

        building.setPowered(false);
        building.updateOfOneTick();

        assertEquals(0, building.getMoneyProduction());
    }

    // Verifica l'applicazione e la rimozione del bonus economico.
    @Test
    void testEconomicBoostApplyAndRemove() {
        building.applyEconomicBoost(0.3);

        building.updateOfOneTick();
        assertEquals(130, building.getMoneyProduction());

        building.removeEconomicBoost();
        building.updateOfOneTick();

        assertEquals(110, building.getMoneyProduction());
    }

    // Verifica il rifiuto di un bonus economico non valido.
    @Test
    void testInvalidEconomicBoostThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> building.applyEconomicBoost(-0.5));
    }
}