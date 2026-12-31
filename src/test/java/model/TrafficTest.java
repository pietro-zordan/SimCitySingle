package model;

import controller.Controller;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import policies.StandardPolicy;
import progress.ProgressManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static model.Road.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class TrafficTest
{
    @Test
    void classicModeDisablesCongestionAndPreservesRoadFootprintsAndSave()
    {
        Grid grid = new Grid();
        Controller game = new Controller(grid, new StandardPolicy(), 10000, 0, 0);
        game.placeRoad(FOUR_LANES, 4, 3);
        game.placeRoad(SIX_LANES, 4, 4, Road.Axis.HORIZONTAL);
        game.placeRoad(EXPRESSWAY, 4, 5, Road.Axis.HORIZONTAL);
        game.placeRoad(MOTORWAY, 4, 6, Road.Axis.HORIZONTAL);
        int budget = game.getBudget();
        int occupied = grid.getOccupiedCellCount();
        game.setTrafficEnabled(false);
        assertFalse(game.trafficEnabled());
        assertEquals(budget, game.getBudget());
        assertEquals(occupied, grid.getOccupiedCellCount());
        assertEquals(occupied * CLASSIC.maintenance, game.getMaintenance());
        assertEquals(occupied, grid.getConstructions().size());
        for (int row = 0; row < 20; row++)
            for (int col = 0; col < 20; col++)
                if (grid.getCell(row, col).getConstruction() instanceof Road road)
                {
                    assertEquals(CLASSIC, road.kind());
                    assertEquals(0, grid.trafficAt(row, col));
                }
        assertThrows(IllegalStateException.class, () -> game.placeRoad(FOUR_LANES, 10, 10));
        assertThrows(IllegalStateException.class, () -> game.placeRoad(FOUR_LANES, 4, 3));
        assertEquals(budget, game.getBudget());
        assertEquals(0, grid.trafficForStatistics().pollution());
        assertFalse(grid.setMatchTraffic(true));
        assertEquals(Traffic.Level.FREE, grid.routeTraffic(java.util.List.of(new EnergyManager.Position(4, 3))));
        Controller restored = game.createProgress().restoreController();
        assertFalse(restored.trafficEnabled());
        assertEquals(CLASSIC, restored.getCellState(6, 6).roadKind());
        restored.placeRoad(CLASSIC, 10, 10);
        restored.setTrafficEnabled(true);
        assertTrue(restored.trafficEnabled());
        restored.placeRoad(FOUR_LANES, 10, 10);
        assertEquals(FOUR_LANES, restored.getCellState(10, 10).roadKind());
    }

    @Test
    void classicModeClearsExistingTrafficAndPortDelay()
    {
        Grid grid = new Grid();
        for (int col = 1; col <= 5; col++) grid.restoreConstruction(new Road(), 1, col);
        grid.restoreConstruction(fullHome(), 0, 1);
        grid.restoreConstruction(poweredIndustry(), 0, 5);
        Port port = new Port();
        grid.restoreConstruction(port, 0, 3);
        var order = new PortTrade.Order(java.util.Map.of(Product.CLOTHING, 30));
        port.enqueue(order);
        assertFalse(port.readyForDelivery(order, 10, 2));
        assertTrue(grid.trafficAt(1, 3) > 0);
        grid.setTrafficEnabled(false);
        assertEquals(0, grid.trafficAt(1, 3));
        assertEquals(Traffic.Impact.NONE, grid.trafficImpact(port));
        assertEquals(0, grid.trafficForStatistics().pollution());
        assertTrue(port.readyForDelivery(order, 10, 0));
    }

    @Test
    void allRoadTypesAndTrafficAreAvailableFromTwenty()
    {
        for (Grid grid : new Grid[]{new Grid(), new Grid(20, 30), new Grid(30, 20)})
        {
            Controller game = new Controller(grid, new StandardPolicy(), 10000, 0, 0);
            assertTrue(game.trafficEnabled());
            game.placeRoad(CLASSIC, 4, 2);
            game.placeRoad(FOUR_LANES, 4, 3);
            game.placeRoad(SIX_LANES, 4, 4, Road.Axis.HORIZONTAL);
            game.placeRoad(EXPRESSWAY, 4, 5, Road.Axis.HORIZONTAL);
            game.placeRoad(MOTORWAY, 4, 6, Road.Axis.HORIZONTAL);
            grid.restoreConstruction(new Residential(), 3, 2);
            assertEquals(2, game.getCellState(4, 2).traffic()); // 10 abitanti senza corrente
            for (Road.Kind kind : Road.Kind.values())
                assertEquals(kind, game.getCellState(4, 2 + kind.ordinal()).roadKind());
        }
    }

    @Test
    void existingRoadsKeepTrafficOnAutomaticExpansion()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Residential(), 0, 0);
        for (int i = 1; i < 395; i++) grid.restoreConstruction(new Road(), i / 20, i % 20);
        assertEquals(1, grid.trafficAt(0, 1));
        grid.placeConstruction(new Road(), 19, 15);
        assertTrue(grid.trafficEnabled());
        assertEquals(1, grid.trafficAt(0, 1));
        assertEquals(1, grid.trafficAt(1, 0));
    }

    @Test
    void upgradeChargesOnlyDifferenceAndKeepsConnections()
    {
        Grid grid = new Grid(30, 30);
        Controller game = new Controller(grid, new StandardPolicy(), 300, 0, 0);
        game.placeRoad(CLASSIC, 2, 2);
        game.placeRoad(FOUR_LANES, 2, 3);
        assertEquals(100, game.getBudget());
        Road original = (Road) grid.getCell(2, 2).getConstruction();
        assertThrows(IllegalStateException.class, () -> game.placeRoad(SIX_LANES, 2, 2));
        assertEquals(CLASSIC, original.kind());
        assertEquals(100, game.getBudget());
        game.placeRoad(FOUR_LANES, 2, 2);
        assertSame(original, grid.getCell(2, 2).getConstruction());
        assertTrue(original.isRoadConnected());
        assertEquals(0, game.getBudget());
        assertEquals(8, game.getMaintenance());
        assertThrows(IllegalStateException.class, () -> game.placeRoad(CLASSIC, 2, 2));
        assertEquals(0, game.getBudget());
    }

    private Residential fullHome()
    {
        var home = new Residential();
        home.restoreState(50, 1, 1, 1, 0);
        home.connectToPowerPlant(new PowerPlant());
        return home;
    }

    private Industrial poweredIndustry()
    {
        var factory = new Industrial();
        factory.connectToPowerPlant(new PowerPlant());
        return factory;
    }

    @Test
    void tripsCrossEachSegmentAndStopAtBrokenRoad()
    {
        Grid grid = new Grid(30, 30);
        for (int col = 1; col <= 5; col++) grid.restoreConstruction(new Road(), 1, col);
        grid.restoreConstruction(fullHome(), 0, 1);
        grid.restoreConstruction(poweredIndustry(), 0, 5);
        for (int col = 1; col <= 5; col++) assertEquals(80, grid.trafficAt(1, col));
        grid.restoreConstruction(fullHome(), 2, 1);
        assertEquals(110, grid.trafficAt(1, 3));
        grid.updateOfOneTick();
        assertEquals(110, grid.trafficAt(1, 3));
        grid.destroyRoad(1, 3);
        assertEquals(0, grid.trafficAt(1, 2));
        assertEquals(60, grid.trafficAt(1, 1));
        assertEquals(50, grid.trafficAt(1, 5));
    }

    @Test
    void equalLengthRoutesPreferHigherCapacityAfterUpgrade()
    {
        Grid grid = new Grid(30, 30);
        for (int i = 0; i < 4; i++) grid.restoreConstruction(new Road(), 1 + i / 2, 1 + i % 2);
        grid.restoreConstruction(fullHome(), 0, 1);
        grid.restoreConstruction(poweredIndustry(), 3, 2);
        grid.restoreConstruction(fullHome(), 12, 12); // Completa il personale senza caricare la strada.
        assertEquals(40, grid.trafficAt(1, 2));
        Controller game = new Controller(grid, new StandardPolicy());
        game.placeRoad(FOUR_LANES, 1, 2);
        assertEquals(57, grid.trafficAt(1, 2));
        assertEquals(23, grid.trafficAt(2, 1));
        assertEquals(80, grid.trafficAt(2, 2));
    }

    @Test
    void wideningAnIntersectionCannotCutOffTheSideStreet()
    {
        Grid grid = new Grid();
        Controller game = new Controller(grid, new StandardPolicy(), 10000, 0, 0);
        game.placeRoad(FOUR_LANES, 4, 3);
        game.placeRoad(FOUR_LANES, 4, 4);
        game.placeRoad(FOUR_LANES, 3, 4);
        grid.restoreConstruction(fullHome(), 2, 4);
        grid.restoreConstruction(poweredIndustry(), 4, 2);
        grid.restoreConstruction(fullHome(), 12, 12); // Completa il personale senza caricare la strada.
        int budget = game.getBudget();
        assertEquals(80, grid.trafficAt(4, 4));
        assertThrows(IllegalStateException.class, () -> game.placeRoad(SIX_LANES, 4, 4, Road.Axis.HORIZONTAL));
        assertEquals(budget, game.getBudget());
        assertTrue(grid.getCell(5, 4).isEmpty());
        assertEquals(FOUR_LANES, game.getCellState(4, 4).roadKind());
        assertEquals(80, grid.trafficAt(4, 4));
        // Il rettilineo accanto all'incrocio si può ancora allargare.
        game.placeRoad(SIX_LANES, 4, 3, Road.Axis.HORIZONTAL);
        assertEquals(80, grid.trafficAt(5, 3));
    }

    @Test
    void wideRoadsOccupyFullStripsAndChargeOnce()
    {
        Grid grid = new Grid(30, 30);
        Controller game = new Controller(grid, new StandardPolicy(), 10000, 0, 0);
        game.placeRoad(FOUR_LANES, 4, 3);
        game.placeRoad(SIX_LANES, 4, 4, Road.Axis.HORIZONTAL);
        game.placeRoad(EXPRESSWAY, 4, 5, Road.Axis.HORIZONTAL);
        game.placeRoad(MOTORWAY, 4, 6, Road.Axis.HORIZONTAL);
        assertSame(grid.getCell(4,4).getConstruction(), grid.getCell(5,4).getConstruction());
        assertSame(grid.getCell(4,6).getConstruction(), grid.getCell(6,6).getConstruction());
        assertEquals(8, grid.getOccupiedCellCount());
        assertEquals(4, grid.getConstructions().size());
        assertEquals(7950, game.getBudget());
        assertEquals(43, game.getMaintenance());
        assertThrows(IllegalStateException.class, () -> game.placeRoad(CLASSIC, 4, 7));
        assertThrows(IllegalStateException.class, () -> game.placeRoad(MOTORWAY, 3, 5, Road.Axis.HORIZONTAL));
        assertTrue(grid.getCell(4,7).isEmpty());
        assertTrue(grid.destroyRoad(6,6));
        for (int row = 4; row <= 6; row++) assertTrue(grid.getCell(row,6).isEmpty());
    }

    @Test
    void everyRoadCategoryCanStartAnIndependentNetwork()
    {
        Grid grid = new Grid(30, 30);
        Controller game = new Controller(grid, new StandardPolicy(), 10000, 0, 0);
        int cost = 0;
        for (Road.Kind kind : Road.Kind.values())
        {
            int column = 2 + kind.ordinal() * 5;
            game.placeRoad(kind, 4, column, Road.Axis.HORIZONTAL);
            Road road = (Road) grid.getCell(4, column).getConstruction();
            assertEquals(kind, road.kind());
            assertFalse(road.isRoadConnected());
            assertEquals(0, grid.trafficAt(4, column));
            for (int i = 0; i < kind.width(); i++)
                assertSame(road, grid.getCell(4 + i, column).getConstruction());
            cost += kind.price;
        }
        assertEquals(10000 - cost, game.getBudget());

        // Prolunga la rete autostradale senza collegarla alla rete classica.
        game.placeRoad(MOTORWAY, 4, 23, Road.Axis.HORIZONTAL);
        assertTrue(grid.roadsConnect(4, 22, 4, 23));
        assertTrue(grid.getCell(4, 22).getConstruction().isRoadConnected());
        assertFalse(grid.getCell(4, 2).getConstruction().isRoadConnected());

        // Testata incompatibile: il divieto di innesto resta valido.
        assertThrows(IllegalStateException.class, () -> game.placeRoad(CLASSIC, 4, 24));
        assertTrue(grid.getCell(4, 24).isEmpty());

        // Una carreggiata orientata diversamente può essere vicina, senza creare un innesto.
        game.placeRoad(MOTORWAY, 6, 24, Road.Axis.VERTICAL);
        assertFalse(grid.roadsConnect(6, 23, 6, 24));
        assertFalse(grid.getCell(6, 24).getConstruction().isRoadConnected());

        Controller loaded = game.createProgress().restoreController();
        assertEquals(MOTORWAY, loaded.getCellState(6, 24).roadKind());
        assertEquals(Road.Axis.VERTICAL, loaded.getCellState(6, 24).roadSection().axis());
    }

    @Test
    void wideRoadTrafficUsesOneCapacityAndSurvivesSaving()
    {
        Grid grid = new Grid();
        Controller game = new Controller(grid, new StandardPolicy());
        game.placeRoad(SIX_LANES, 4,4,Road.Axis.VERTICAL);
        game.placeRoad(SIX_LANES, 5,4,Road.Axis.VERTICAL);
        grid.restoreConstruction(new Residential(), 4,3);
        grid.restoreConstruction(new Industrial(), 5,6);
        assertEquals(15, grid.trafficAt(4,4));
        assertEquals(15, grid.trafficAt(4,5));
        assertEquals(15, grid.trafficAt(5,4));
        Controller loaded = game.createProgress().restoreController();
        assertEquals(SIX_LANES, loaded.getCellState(4,5).roadKind());
        assertEquals(Road.Axis.VERTICAL, loaded.getCellState(4,5).roadSection().axis());
        assertEquals(15, loaded.getCellState(4,5).traffic());
    }

    @Test
    void stadiumGeneratesOneDemandOnlyAfterOpening()
    {
        Grid grid = new Grid(30, 30);
        Stadium stadium = new Stadium();
        grid.restoreConstruction(stadium, 4, 4);
        for (int col = 3; col <= 5; col++) grid.restoreConstruction(new Road(), 2, col);
        stadium.restoreWork(Stadium.BUILD_TICKS - 1);
        assertEquals(0, grid.trafficAt(2, 4));
        grid.updateOfOneTick();
        for (int col = 3; col <= 5; col++) assertEquals(40, grid.trafficAt(2, col));
    }

    @Test
    void roadKindsSurviveSaveAndLegacyRoadsDefaultToClassic(@TempDir Path temp) throws IOException
    {
        Grid grid = new Grid(30, 30);
        for (Road.Kind kind : Road.Kind.values()) grid.restoreConstruction(new Road(kind), 0, kind.ordinal());
        grid.restoreConstruction(new Park(), 1, 0);
        ProgressManager saves = new ProgressManager();
        Path file = temp.resolve("roads.json");
        saves.saveGame(new Controller(grid, new StandardPolicy()), file.toString());
        Controller loaded = saves.loadGame(file.toString());
        for (Road.Kind kind : Road.Kind.values()) assertEquals(kind, loaded.getCellState(0, kind.ordinal()).roadKind());
        assertEquals(5, loaded.getCellState(0, 0).traffic());
        String oldSave = Files.readString(file).replaceAll(",\\s*\"roadKind\"\\s*:\\s*\"[A-Z_]+\"", "");
        assertFalse(oldSave.contains("roadKind"));
        Files.writeString(file, oldSave);
        assertEquals(CLASSIC, saves.loadGame(file.toString()).getCellState(0, 4).roadKind());
    }
}
