package model;

import Events.Tsunami;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InsuranceManagerTest
{
    @Test
    void onlyPoweredBanksGrantDiscountsAndAllowPurchases()
    {
        Grid grid = new Grid();
        PowerPlant plant = new PowerPlant();
        grid.restoreConstruction(plant, 10, 10);
        for (int c = 7; c <= 13; c++) grid.restoreConstruction(new Bank(), 9, c);
        grid.restoreConstruction(new Bank(), 5, 15);
        grid.restoreConstruction(new Port(), 0, 10);
        grid.restoreConstruction(new NuclearPlant(), 16, 16);
        grid.rebuildConnectionsAfterLoad();
        City city = new City(grid, new StandardPolicy(), 10000);
        InsuranceManager insurance = new InsuranceManager(city, grid);

        assertEquals(8, grid.getNumberOfBanks());
        assertEquals(7, grid.getNumberOfPoweredBanks());
        assertEquals(35, insurance.getBankDiscountPercentage());
        assertEquals(1138, insurance.getTsunamiInsuranceCost());
        assertEquals(1300, insurance.getNuclearFireProtectionCost());

        // Tre banche perdono il collegamento: quattro alimentate e quattro spente.
        for (int c = 7; c <= 9; c++) grid.getCell(9, c).getConstruction().disconnectFromPowerPlant();
        assertEquals(4, grid.getNumberOfPoweredBanks());
        assertEquals(20, insurance.getBankDiscountPercentage());
        assertEquals(1400, insurance.getTsunamiInsuranceCost());
        assertEquals(1600, insurance.getNuclearFireProtectionCost());
        assertTrue(insurance.buyTsunamiInsurance());

        grid.restoreConstruction(new Port(), 19, 10);
        plant.suspend();
        assertEquals(0, grid.getNumberOfPoweredBanks());
        assertEquals(0, insurance.getBankDiscountPercentage());
        assertEquals(1750, insurance.getTsunamiInsuranceCost());
        assertEquals(2000, insurance.getNuclearFireProtectionCost());
        assertFalse(insurance.canBuyTsunamiInsurance());
        assertFalse(insurance.canBuyNuclearFireProtection());
        assertFalse(insurance.buyTsunamiInsurance());
        assertFalse(insurance.buyNuclearFireProtection());
        assertTrue(grid.getCell(0, 10).getConstruction().isTsunamiInsured());
        assertTrue(insurance.isTsunamiInsuranceActive());

        plant.resume();
        assertEquals(20, insurance.getBankDiscountPercentage());
        assertTrue(insurance.canBuyTsunamiInsurance());
        assertTrue(insurance.canBuyNuclearFireProtection());
    }

    @Test
    void rebuiltPortLosesBothShipsButKeepsCompletedSalesAndArrivalLimit()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();
        Port port = new Port();
        grid.restoreConstruction(port, 0, 10);
        City city = new City(grid, new StandardPolicy(), 10000);
        InsuranceManager insurance = new InsuranceManager(city, grid);
        assertTrue(insurance.buyTsunamiInsurance());
        var trade = new PortTrade();
        trade.restore(new PortTrade.State(Map.of(Product.CLOTHING, 100L,
                Product.GROCERIES, 100L, Product.FURNITURE, 100L), List.of()));
        var first = trade.approach(port, 420);
        assertNotNull(trade.approach(port, 420));
        assertTrue(trade.deliver(port, first, city));
        var afterSale = trade.save();
        var budget = city.getBudget();

        var damage = new ArrayList<ReconstructionEntry>();
        grid.removeConstruction(0, 10, damage);
        insurance.registerTsunamiDamage(damage, "UP");
        insurance.startTsunamiReconstruction();
        insurance.updateReconstruction();

        assertSame(port, grid.getCell(0, 10).getConstruction());
        assertEquals(new Port.Cargo(null, null, false), port.cargo());
        assertFalse(trade.deliver(port, first, city));
        assertEquals(budget, city.getBudget());
        assertEquals(afterSale, trade.save());
        assertNotNull(trade.approach(port, 420));
        assertNull(trade.approach(port, 420));
    }

    @Test
    void portsAreInsuredOnceAndRebuiltOnTheSameCoast()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();
        City city = new City(grid, new StandardPolicy(), 10000);
        InsuranceManager insurance = new InsuranceManager(city, grid);
        // Un porto per lato, quindi l'onda ne raggiunge sempre esattamente uno.
        grid.restoreConstruction(new Port(), 0, 10);
        assertEquals(1663, insurance.getTsunamiInsuranceCost()); // 1750 meno il 5%, arrotondato
        grid.restoreConstruction(new Port(), 19, 10);
        grid.restoreConstruction(new Port(), 10, 0);
        grid.restoreConstruction(new Port(), 10, 19);
        assertEquals(4, insurance.getTsunamiInsuranceBuildingCount());
        assertTrue(insurance.buyTsunamiInsurance());
        assertEquals(10000 - 6650, city.getBudget());
        assertFalse(insurance.buyTsunamiInsurance());

        Tsunami wave = new Tsunami(city, grid);
        wave.start();
        assertEquals(1, wave.getDestroyedBuildings().size());
        var damage = wave.getDestroyedBuildings().get(0);
        insurance.registerTsunamiDamage(wave.getDestroyedBuildings(), wave.getDirection());
        insurance.startTsunamiReconstruction();
        assertTrue(grid.isCellReservedForReconstruction(damage.row(), damage.column()));
        insurance.updateReconstruction();
        assertSame(damage.construction(), grid.getCell(damage.row(), damage.column()).getConstruction());
        assertTrue(damage.construction().isTsunamiInsured());
        assertEquals(0, insurance.getTsunamiInsuranceCost());
    }

    @Test
    void casinoAndAllNineStadiumCellsAreInsuredOnceAndRebuiltAtTheirOriginalPosition()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();
        Stadium stadium = new Stadium();
        stadium.restoreWork(Stadium.BUILD_TICKS);
        Casino casino = new Casino();
        grid.restoreConstruction(stadium, 4, 5);
        grid.restoreConstruction(casino, 1, 10);
        City city = new City(grid, new StandardPolicy(), 20000);
        InsuranceManager insurance = new InsuranceManager(city, grid);
        assertEquals(2, insurance.getTsunamiInsuranceBuildingCount());
        assertEquals(11400, insurance.getTsunamiInsuranceCost());
        assertTrue(insurance.buyTsunamiInsurance());
        assertTrue(stadium.isTsunamiInsured());
        assertTrue(casino.isTsunamiInsured());
        var damage = new ArrayList<ReconstructionEntry>();
        grid.removeConstruction(3, 4, damage);
        grid.removeConstruction(1, 10, damage);
        assertEquals(4, damage.get(0).row());
        assertEquals(5, damage.get(0).column());
        insurance.registerTsunamiDamage(damage, "UP");
        assertTrue(grid.isStadiumReservedForReconstruction());
        assertTrue(grid.isCellReservedForReconstruction(5, 6));
        insurance.startTsunamiReconstruction();
        insurance.updateReconstruction();
        for (int row = 3; row <= 5; row++)
            for (int column = 4; column <= 6; column++)
                assertSame(stadium, grid.getCell(row, column).getConstruction());
        assertSame(casino, grid.getCell(1, 10).getConstruction());
        assertFalse(grid.isStadiumReservedForReconstruction());
        assertEquals(0, insurance.getTsunamiInsuranceCost());
    }

    // Verifica che le nuove costruzioni richiedano un'estensione manuale dell'assicurazione.
    @Test
    void newBuildingRequiresManualInsuranceExtension()
    {
        Grid grid = new Grid();

        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();

        Residential firstResidential = new Residential();

        grid.restoreConstruction(firstResidential, 0, 10);

        City city = new City(grid, new StandardPolicy());

        InsuranceManager insuranceManager = new InsuranceManager(city, grid);

        // 80 euro meno il 5% dato dalla banca.
        assertEquals(76, insuranceManager.getTsunamiInsuranceCost());

        assertTrue(insuranceManager.buyTsunamiInsurance());

        assertTrue(firstResidential.isTsunamiInsured());

        // Appena applicata non c'è nulla di nuovo da assicurare.
        assertFalse(insuranceManager.canBuyTsunamiInsurance());

        Residential newResidential = new Residential();

        grid.restoreConstruction(newResidential, 1, 10);

        // La nuova costruzione NON viene coperta automaticamente.
        assertFalse(newResidential.isTsunamiInsured());

        // L'estensione diventa subito disponibile: nessun cooldown.
        assertTrue(insuranceManager.canBuyTsunamiInsurance());

        assertEquals(1, insuranceManager.getTsunamiInsuranceBuildingCount());

        assertEquals(76, insuranceManager.getTsunamiInsuranceCost());

        assertTrue(insuranceManager.buyTsunamiInsurance());

        assertTrue(newResidential.isTsunamiInsured());

        assertFalse(insuranceManager.canBuyTsunamiInsurance());
    }

    // Verifica la ricostruzione degli edifici assicurati e il blocco temporaneo dell'area.
    @Test
    void insuredDamageIsRebuiltAndAreaStaysBlocked()
    {
        Grid grid = new Grid();

        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();

        Residential residential = new Residential();

        grid.restoreConstruction(residential, 1, 10);

        City city = new City(grid, new StandardPolicy());

        InsuranceManager insuranceManager = new InsuranceManager(city, grid);

        assertTrue(insuranceManager.buyTsunamiInsurance());

        grid.removeConstruction(1, 10);

        insuranceManager.registerTsunamiDamage(List.of(new ReconstructionEntry(residential, 1, 10)), "UP");

        assertThrows(IllegalStateException.class, () -> grid.placeConstruction(new Road(), 2, 5));

        insuranceManager.startTsunamiReconstruction();

        assertFalse(insuranceManager.wasReconstructionRestoredThisTick());

        insuranceManager.updateReconstruction();

        assertTrue(insuranceManager.wasReconstructionRestoredThisTick());

        assertTrue(insuranceManager.wasReconstructionCompletedThisTick());

        assertSame(residential, grid.getCell(1, 10).getConstruction());

        assertDoesNotThrow(() -> grid.placeConstruction(new Road(), 2, 5));
    }

    // Verifica che un nuovo edificio non assicurato non venga ricostruito.
    @Test
    void uninsuredNewBuildingIsNotRebuilt()
    {
        Grid grid = new Grid();

        grid.restoreConstruction(new Bank(), 10, 10);
        grid.restoreConstruction(new PowerPlant(), 10, 11);
        grid.rebuildConnectionsAfterLoad();

        Residential insuredResidential = new Residential();

        grid.restoreConstruction(insuredResidential, 0, 10);

        City city = new City(grid, new StandardPolicy());

        InsuranceManager insuranceManager = new InsuranceManager(city, grid);

        assertTrue(insuranceManager.buyTsunamiInsurance());

        Residential uninsuredResidential = new Residential();

        grid.restoreConstruction(uninsuredResidential, 1, 10);

        grid.removeConstruction(1, 10);

        insuranceManager.registerTsunamiDamage(List.of(new ReconstructionEntry(uninsuredResidential, 1, 10)), "UP");

        insuranceManager.startTsunamiReconstruction();

        insuranceManager.updateReconstruction();

        assertNull(grid.getCell(1, 10).getConstruction());
    }
    // Verifica il costo scontato della protezione nucleare e la sua applicazione alle centrali.
    @Test
    void nuclearFireProtectionUsesBankDiscountAndProtectsPlants()
    {
        Grid grid = new Grid();

        for (int i = 0; i < 12; i++)
        {
            grid.restoreConstruction(new Bank(), 5 + i / 6, i % 6);
        }

        PowerPlant bankPlant = new PowerPlant();
        grid.restoreConstruction(bankPlant, 7, 3);
        grid.rebuildConnectionsAfterLoad();
        NuclearPlant firstPlant = new NuclearPlant();
        NuclearPlant secondPlant = new NuclearPlant();

        grid.restoreConstruction(firstPlant, 10, 10);
        grid.restoreConstruction(secondPlant, 10, 11);

        City city = new City(grid, new StandardPolicy(), 5000);
        InsuranceManager insuranceManager = new InsuranceManager(city, grid);

        assertEquals(2, insuranceManager.getNuclearPlantsNeedingFireProtectionCount());
        assertEquals(12, grid.getNumberOfPoweredBanks());
        assertEquals(50, insuranceManager.getBankDiscountPercentage());
        assertEquals(2000, insuranceManager.getNuclearFireProtectionCost());

        // Dieci banche raggiungono il tetto, nove danno ancora il 45%.
        for (int c = 0; c < 2; c++) grid.getCell(5, c).getConstruction().disconnectFromPowerPlant();
        assertEquals(10, grid.getNumberOfPoweredBanks());
        assertEquals(50, insuranceManager.getBankDiscountPercentage());
        assertEquals(2000, insuranceManager.getNuclearFireProtectionCost());
        grid.getCell(5, 2).getConstruction().disconnectFromPowerPlant();
        assertEquals(9, grid.getNumberOfPoweredBanks());
        assertEquals(45, insuranceManager.getBankDiscountPercentage());
        assertEquals(2200, insuranceManager.getNuclearFireProtectionCost());
        grid.getCell(5, 2).getConstruction().connectToPowerPlant(bankPlant);
        assertEquals(50, insuranceManager.getBankDiscountPercentage());

        assertTrue(insuranceManager.buyNuclearFireProtection());
        assertTrue(firstPlant.isFireProtected());
        assertTrue(secondPlant.isFireProtected());
        assertEquals(3000, city.getBudget());
        assertFalse(insuranceManager.canBuyNuclearFireProtection());
    }

}
