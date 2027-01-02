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
            super(10, 100, 1);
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
        // La produzione usa il tasso del tick precedente. Il tasso sale di 0,03 fino a 1,50.
        for (int tick = 1; tick <= 17; tick++) {
            building.updateOfOneTick();
            assertEquals(100 + (tick - 1) * 3, building.getMoneyProduction());
            assertEquals(Math.min(1.5, 1.0 + tick * 0.03), building.getEconomyGrowthRate(), 0.001);
        }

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

        assertEquals(103, building.getMoneyProduction());
    }

    @Test
    void matureShopsAndIndustriesReceiveTemporaryPercentageBonus()
    {
        Commercial shop = new Commercial(Product.CLOTHING);
        Industrial factory = new Industrial();
        PowerPlant plant = new PowerPlant();
        shop.connectToPowerPlant(plant);
        factory.connectToPowerPlant(plant);

        shop.setEconomyGrowthRate(shop.getMaxEconomyGrowthRate());
        factory.setEconomyGrowthRate(factory.getMaxEconomyGrowthRate());
        shop.updateOfOneTick();
        factory.updateOfOneTick();
        assertEquals(150, shop.getMoneyProduction());
        assertEquals(595, factory.getMoneyProduction());

        shop.applyEconomicBoost(0.5);
        factory.applyEconomicBoost(0.5);
        shop.updateOfOneTick();
        factory.updateOfOneTick();
        assertEquals(225, shop.getMoneyProduction());
        assertEquals(892, factory.getMoneyProduction());
        assertEquals(3.0, shop.getEconomyGrowthRate(), 0.0001);
        assertEquals(3.5, factory.getEconomyGrowthRate(), 0.0001);

        shop.setOnStrike(true);
        assertEquals(0, shop.getMoneyProduction());
        shop.setOnStrike(false);
        assertEquals(225, shop.getMoneyProduction());
        factory.assignWorkers(50);
        assertEquals(446, factory.getMoneyProduction());

        shop.removeEconomicBoost();
        factory.removeEconomicBoost();
        assertEquals(150, shop.getMoneyProduction());
        assertEquals(298, factory.getMoneyProduction());
        factory.assignWorkers(100);
        assertEquals(595, factory.getMoneyProduction());
    }

    // Verifica il rifiuto di un bonus economico non valido.
    @Test
    void testInvalidEconomicBoostThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> building.applyEconomicBoost(-0.5));
    }
}