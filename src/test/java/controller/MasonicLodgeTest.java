package controller;

import model.ConstructionType;
import model.ConstructionCompany;
import model.City;
import model.FreemasonryChoice;
import model.Grid;
import model.InsuranceManager;
import model.MasonicLodge;
import model.PowerPlant;
import model.ReconstructionEntry;
import model.Residential;
import model.Road;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MasonicLodgeTest
{
    // Verifica che l'accettazione dell'invito crei una sola loggia e che il caricamento non la duplichi.
    @Test
    void acceptedInvitationPlacesOneLodgeAndRestoresItWithoutDuplicates()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        Controller controller = new Controller(grid, new StandardPolicy(), 2000, 500, 0);
        int originalBudget = controller.getBudget();

        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        assertEquals(1, countLodges(grid));
        assertEquals(originalBudget, controller.getBudget());
        assertThrows(IllegalStateException.class,
                () -> controller.placeConstruction(ConstructionType.MASONIC_LODGE, 9, 10));

        Controller loaded = controller.createProgress().restoreController();
        assertEquals(FreemasonryChoice.ACCEPTED, loaded.getFreemasonryChoice());
        assertEquals(1, countLodges(loaded.createProgress().restoreGrid()));

        loaded.placeConstruction(ConstructionType.ROAD, 10, 11);
        assertEquals(1, countLodges(loaded.createProgress().restoreGrid()));
    }

    // Verifica che la loggia attenda una cella edificabile senza occupare l'ultima riservata alle strade.
    @Test
    void waitsForBuildableSpaceAndKeepsLastRoadSpaceFree()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 0, 0);
        grid.placeConstruction(new Residential(), 0, 1);
        Controller controller = new Controller(grid, new StandardPolicy(), 2000, 500, 0);

        assertEquals(1, grid.countBuildableCells());
        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        assertEquals(0, countLodges(grid));

        controller.placeConstruction(ConstructionType.ROAD, 1, 0);
        assertEquals(1, countLodges(grid));
        assertTrue(grid.countBuildableCells() >= 1);
    }

    // Verifica che il rifiuto dell'invito impedisca il piazzamento della loggia.
    @Test
    void decliningTheInvitationNeverSpawnsTheLodge()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        Controller controller = new Controller(grid, new StandardPolicy(), 2000, 500, 0);

        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.DECLINED));
        controller.placeConstruction(ConstructionType.ROAD, 10, 11);
        assertEquals(0, countLodges(grid));
        assertFalse(controller.isFreemasonryInvitationPending());
    }

    // Verifica che la loggia possa ricomparire dopo demolizioni ed eventi.
    @Test
    void demolitionAndEventRemovalAllowTheLodgeToReappear()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 10, 10);
        grid.placeConstruction(new PowerPlant(), 10, 11);
        grid.placeConstruction(new ConstructionCompany(), 11, 10);
        Controller controller = new Controller(grid, new StandardPolicy(), 10000, 507, 0);
        // Evita calamità casuali durante la prova di rimozione.
        controller.restoreEventState(new Events.EventState(Events.EventType.ECONOMIC_BOOM, 0, null,
                -1, -1, false, 0.3, List.of(), List.of()));
        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        assertEquals(1, grid.getNumberOfPoweredCC());

        MasonicLodge first = (MasonicLodge) grid.getCell(9, 10).getConstruction();
        controller.removeConstructionByPlayer(9, 10);
        assertEquals(0, countLodges(grid));
        controller.updateOfOneTick();
        assertEquals(1, countLodges(grid));
        MasonicLodge afterDemolition = (MasonicLodge) grid.getCell(9, 10).getConstruction();
        assertNotSame(first, afterDemolition);

        controller.removeConstruction(9, 10);
        assertEquals(0, countLodges(grid));
        controller.updateOfOneTick();
        assertEquals(1, countLodges(grid));
        assertNotSame(afterDemolition, grid.getCell(9, 10).getConstruction());
    }

    // Verifica che l'assicurazione contro lo tsunami non copra la loggia.
    @Test
    void tsunamiInsuranceDoesNotCoverTheLodge()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 0, 0);
        Controller controller = new Controller(grid, new StandardPolicy(), 2000, 500, 0);
        assertTrue(controller.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        MasonicLodge lodge = (MasonicLodge) grid.getCell(0, 1).getConstruction();
        assertEquals(0, controller.getTsunamiInsuranceBuildingCount());

        // Anche un vecchio salvataggio con il flag impostato non la ricostruisce.
        lodge.setTsunamiInsured(true);
        InsuranceManager insurance = new InsuranceManager(new City(grid, new StandardPolicy()), grid, true);
        insurance.registerTsunamiDamage(List.of(new ReconstructionEntry(lodge, 0, 1)), "UP");
        assertTrue(insurance.getPendingReconstructions().isEmpty());
    }

    // Conta le logge presenti nella griglia per le verifiche del test.
    private static long countLodges(Grid grid)
    {
        return grid.getConstructions().stream().filter(MasonicLodge.class::isInstance).count();
    }
}
