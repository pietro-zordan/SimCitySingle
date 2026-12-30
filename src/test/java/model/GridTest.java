package model;

import model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GridTest {

    private Grid grid;

    //Creazione di oggetti finti per testare la classe
    @Spy
    private Road road = new Road();

    @Spy
    private Road anotherRoad = new Road();

    @Mock
    private PowerPlant powerPlant;

    @Mock
    private Construction building; // costruzione generica non-model.Road, non-model.PowerPlant

    // Inizializza la griglia e gli oggetti di prova prima di ciascun test.
    @BeforeEach
    void setUp() {
        grid = new Grid();
    }

    // Controllo che il metodo isInside ritorni valori corretti
    //prendendo a campione celle fuori e dentro la griglia

    @Test
    void isInsideReturnsTrueForCellsInsideTheGrid() {
        assertTrue(grid.isInside(0, 0));
        assertTrue(grid.isInside(19, 19));
        assertTrue(grid.isInside(10, 5));
    }

    // Verifica che le coordinate esterne alla griglia siano rifiutate.
    @Test
    void isInsideReturnsFalseForCellsOutsideTheGrid() {
        assertFalse(grid.isInside(-1, 0));
        assertFalse(grid.isInside(0, -1));
        assertFalse(grid.isInside(20, 0));
        assertFalse(grid.isInside(0, 20));
    }

    // ---------- getCell ----------

    // Verifica che la cella restituita abbia le coordinate richieste.
    @Test
    void getCellReturnsCellWithCorrectCoordinates() {
        // prende una cella si assicura che colonna e riga di piazzamento siano corretti
        Cell cell = grid.getCell(3, 4);

        assertNotNull(cell);
        assertEquals(3, cell.getRow());
        assertEquals(4, cell.getColumn());
    }

    // ---------- placeConstruction ----------

    // Verifica che il piazzamento fuori dalla griglia generi un'eccezione.
    @Test
    void placeConstructionOutsideGridThrowsException() {
        //controlla presenza eccezione per piazzamento fuori dalla griglia
        assertThrows(IllegalArgumentException.class, () -> grid.placeConstruction(road, -1, 0));
    }

    // Verifica che il piazzamento su una cella occupata generi un'eccezione.
    @Test
    void placeConstructionOnOccupiedCellThrowsException() {
        //controlla eccezione se piazzamento su celle già occupate
        grid.placeConstruction(road, 0, 0);

        assertThrows(IllegalStateException.class, () -> grid.placeConstruction(anotherRoad, 0, 0));
    }

    // Verifica che la prima strada possa essere piazzata senza strade adiacenti.
    @Test
    void placeFirstRoadSucceedsWithoutAdjacentRoad() {
        //controlla che la prima strada sia piazzabile
        grid.placeConstruction(road, 5, 5);

        Cell cell = grid.getCell(5, 5);
        assertFalse(cell.isEmpty());
        assertEquals(road, cell.getConstruction());
        verify(road).initializeAfterPlacement(grid, 5, 5);
    }

    // Una seconda strada può iniziare una rete indipendente.
    @Test
    void placeSecondRoadNotAdjacentToExistingRoadSucceeds() {
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(anotherRoad, 15, 15);

        assertSame(road, grid.getCell(5, 5).getConstruction());
        assertSame(anotherRoad, grid.getCell(15, 15).getConstruction());
        assertFalse(road.isRoadConnected());
        assertFalse(anotherRoad.isRoadConnected());
    }

    // Verifica che una seconda strada adiacente venga accettata.
    @Test
    void placeSecondRoadAdjacentToExistingRoadSucceeds() {
        //controlla che il piazzamento di una strada vicino ad un altra strada abbia successo
        grid.placeConstruction(road, 5, 5);

        grid.placeConstruction(anotherRoad, 5, 6);

        Cell cell = grid.getCell(5, 6);
        assertFalse(cell.isEmpty());
        assertEquals(anotherRoad, cell.getConstruction());
    }

    // Verifica che un edificio non possa essere piazzato senza una strada adiacente.
    @Test
    void placeNonRoadConstructionWithoutAdjacentRoadThrowsException() {
        //costruzioni non adiacenti alla strada non possono essere costruite
        assertThrows(IllegalStateException.class, () -> grid.placeConstruction(building, 5, 5));
    }

    // Verifica il piazzamento e il collegamento stradale di un edificio adiacente a una strada.
    @Test
    void placeNonRoadConstructionAdjacentToRoadSucceedsAndConnectsToRoad() {
        //costruzioni adiacenti alla strada devono avere successo
        grid.placeConstruction(road, 5, 5);

        grid.placeConstruction(building, 5, 6);

        Cell cell = grid.getCell(5, 6);
        assertFalse(cell.isEmpty());
        assertEquals(building, cell.getConstruction());
        verify(building).initializeAfterPlacement(grid, 5, 6);
        verify(building).setRoadConnected(true);
    }

    // ---------- removeConstruction ----------

    // Verifica che la rimozione fuori dalla griglia generi un'eccezione.
    @Test
    void removeConstructionOutsideGridThrowsException() {
        //deve lanciare eccezione se provi a rimuovere qualcosa fuori dalla griglia
        assertThrows(IllegalArgumentException.class, () -> grid.removeConstruction(-1, 0));
    }

    // Verifica che rimuovere da una cella vuota non produca effetti.
    @Test
    void removeConstructionOnEmptyCellDoesNothing() {
        assertDoesNotThrow(() -> grid.removeConstruction(0, 0));
    }

    // Verifica che la rimozione di una strada generi un'eccezione.
    @Test
    void removeRoadThrowsException() {
        grid.placeConstruction(road, 5, 5);

        assertThrows(IllegalStateException.class, () -> grid.removeConstruction(5, 5));
    }

    // Verifica il rifiuto della rimozione di una costruzione non rimovibile.
    @Test
    void removeConstructionThatCannotBeRemovedThrowsException() {
        grid.placeConstruction(road, 5, 5);
        when(road.canBeRemoved()).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> grid.removeConstruction(5, 5));
    }

    // Verifica la preparazione alla rimozione di una centrale e lo svuotamento della cella.
    @Test
    void removePowerPlantPreparesRemovalAndEmptiesCell() {
        //Rimuovere le centrali deve chiamare il metodo disconnecAll
        lenient().when(building.canBeRemoved()).thenReturn(true);
        lenient().when(powerPlant.canBeRemoved()).thenReturn(true);
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(powerPlant, 5, 6);

        grid.removeConstruction(5, 6);

        verify(powerPlant).prepareForRemoval();
        assertTrue(grid.getCell(5, 6).isEmpty());
    }

    // Verifica la preparazione alla rimozione di un edificio e lo svuotamento della cella.
    @Test
    void removeConstructionPreparesBuildingAndEmptiesCell() {
        when(building.canBeRemoved()).thenReturn(true);

        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(building, 5, 6);

        grid.removeConstruction(5, 6);

        verify(building).prepareForRemoval();
        assertTrue(grid.getCell(5, 6).isEmpty());
    }

    // ---------- hasAdjacentRoad ----------

    // Verifica il riconoscimento di una strada adiacente.
    @Test
    void hasAdjacentRoadReturnsTrueWhenNeighborIsRoad() {
        grid.placeConstruction(road, 5, 5);

        Cell neighbor = grid.getCell(5, 6);
        assertTrue(grid.hasAdjacentRoad(neighbor));
    }

    // Verifica che l'assenza di strade adiacenti restituisca false.
    @Test
    void hasAdjacentRoadReturnsFalseWhenNoNeighborIsRoad() {
        Cell cell = grid.getCell(10, 10);
        assertFalse(grid.hasAdjacentRoad(cell));
    }

    // ---------- hasAnyRoad ----------

    // Verifica che una griglia vuota non contenga strade.
    @Test
    void hasAnyRoadReturnsFalseWhenGridIsEmpty() {
        assertFalse(grid.hasAnyRoad());
    }

    // Verifica che la presenza di una strada venga riconosciuta.
    @Test
    void hasAnyRoadReturnsTrueAfterPlacingARoad() {
        grid.placeConstruction(road, 5, 5);
        assertTrue(grid.hasAnyRoad());
    }

    // ---------- updateRoadConnections ----------

    // Verifica l'aggiornamento dei collegamenti delle costruzioni adiacenti alle strade.
    @Test
    void updateRoadConnectionsSetsTrueForConstructionsAdjacentToRoad() {
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(building, 5, 6);

        //verifica che aggiornando updateRoadConnection sia vero per costruzioni adiacenti alla strada
        grid.updateRoadConnections();
        verify(building, atLeastOnce()).setRoadConnected(true);
    }

    // ---------- updateOfOneTick ----------

    // Verifica l'aggiornamento delle centrali e la loro eventuale rimozione durante il tick.
    @Test
    void updateOfOneTickUpdatesPowerPlantAndRemovesItIfNecessary() {
        when(powerPlant.canBeRemoved()).thenReturn(true);
        when(powerPlant.mustBeRemoved()).thenReturn(true);

        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(powerPlant, 5, 6);

        assertTrue(grid.getCell(5, 6).getConstruction() == powerPlant);

        grid.updateOfOneTick();

        verify(powerPlant).updateOfOneTick();
        verify(powerPlant).prepareForRemoval();
        assertTrue(grid.getCell(5, 6).isEmpty());
    }

    // Verifica l'aggiornamento e l'eventuale rimozione delle altre costruzioni durante il tick.
    @Test
    void updateOfOneTickUpdatesOtherConstructionAndRemovesItIfNecessary() {
        lenient().when(building.canBeRemoved()).thenReturn(true);
        lenient().when(powerPlant.canBeRemoved()).thenReturn(true);
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(building, 5, 6);

        when(building.mustBeRemoved()).thenReturn(true);

        grid.updateOfOneTick();

        verify(building).updateOfOneTick();
        assertTrue(grid.getCell(5, 6).isEmpty());
    }

    // Verifica che un edificio da mantenere non venga rimosso durante il tick.
    @Test
    void updateOfOneTickDoesNotRemoveConstructionThatMustNotBeRemoved() {
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(building, 5, 6);

        when(building.mustBeRemoved()).thenReturn(false);

        grid.updateOfOneTick();

        assertFalse(grid.getCell(5, 6).isEmpty());
    }

    // ---------- getAllPowerPlants ----------

    // Verifica che la lista delle centrali sia vuota se non ne sono presenti.
    @Test
    void getAllPowerPlantsReturnsEmptyListWhenNoneArePlaced() {
        //metodo deve ritornare vuoto se non ci sono centrali elettriche sulla griglia
        List<PowerPlant> powerPlants = grid.getAllPowerPlants();
        assertTrue(powerPlants.isEmpty());
    }

    // Verifica che la lista delle centrali contenga solo quelle piazzate.
    @Test
    void getAllPowerPlantsReturnsOnlyPlacedPowerPlants() {
        grid.placeConstruction(road, 5, 5);
        grid.placeConstruction(powerPlant, 5, 6);
        grid.placeConstruction(building, 5, 4);

        List<PowerPlant> powerPlants = grid.getAllPowerPlants();
//si assicuri che ritorni 1 se vi è una sola centrale piazzata
        assertEquals(1, powerPlants.size());
        assertTrue(powerPlants.contains(powerPlant));
    }

    // ---------- getNumberOfRows / getNumberOfColumns ----------

    // Verifica il numero iniziale di righe della griglia.
    @Test
    void getNumberOfRowsReturns20() {
        assertEquals(20, grid.getNumberOfRows());
    }

    // Verifica il numero iniziale di colonne della griglia.
    @Test
    void getNumberOfColumnsReturns20() {
        assertEquals(20, grid.getNumberOfColumns());
    }

    @Test
    void placementExpandsAtExactlyNinetyNinePercent()
    {
        for (int i = 0; i < 394; i++) grid.restoreConstruction(new Road(), i / 20, i % 20);
        grid.placeConstruction(new Road(), 19, 14);
        assertEquals(20, grid.getNumberOfRows());
        assertEquals(20, grid.getNumberOfColumns());
        grid.placeConstruction(new Road(), 19, 15);
        assertEquals(30, grid.getNumberOfRows());
        assertEquals(30, grid.getNumberOfColumns());
        assertEquals(396, grid.getOccupiedCellCount());
        grid.placeConstruction(new Road(), 20, 15);
        assertEquals(397, grid.getOccupiedCellCount());
    }

    @Test
    void allNineStadiumTilesCountTowardsAutomaticExpansion()
    {
        for (int r = 0; r < 20; r++)
            for (int c = 0; c < 20; c++)
                if (r < 17 || c < 17) grid.restoreConstruction(new Road(), r, c);
        grid.placeConstruction(new Stadium(), 18, 18);
        assertEquals(30, grid.getNumberOfRows());
        assertEquals(400, grid.getOccupiedCellCount());
        assertSame(grid.getCell(18,18).getConstruction(), grid.getCell(19,19).getConstruction());
    }

    // Verifica entrambe le espansioni e il limite massimo di quaranta righe e colonne.
    @Test
    void gridStopsAtFortyByForty()
    {
        Grid expandedGrid = new Grid();
        for (int index = 0; index < 396; index++)
        {
            expandedGrid.restoreConstruction(new Road(), index / 20, index % 20);
        }

        assertTrue(expandedGrid.expandIfNeeded());
        assertEquals(30, expandedGrid.getNumberOfRows());
        assertEquals(30, expandedGrid.getNumberOfColumns());
        assertFalse(expandedGrid.expandIfNeeded());
        assertTrue(expandedGrid.trafficEnabled());
        Construction originalRoad = expandedGrid.getCell(0, 0).getConstruction();

        // Porta la mappa 30x30 a 890 celle occupate, appena sotto il 99%.
        for (int index = 0; index < 890; index++)
        {
            int row = index / 30;
            int column = index % 30;
            if (expandedGrid.getCell(row, column).isEmpty())
                expandedGrid.restoreConstruction(new Road(), row, column);
        }
        assertFalse(expandedGrid.expandIfNeeded());
        expandedGrid.placeConstruction(new Road(), 29, 20);
        assertEquals(40, expandedGrid.getNumberOfRows());
        assertEquals(40, expandedGrid.getNumberOfColumns());
        assertEquals(891, expandedGrid.getOccupiedCellCount());
        assertSame(originalRoad, expandedGrid.getCell(0, 0).getConstruction());
        assertTrue(expandedGrid.trafficEnabled());
        expandedGrid.placeConstruction(new Road(), 28, 30);
        assertEquals(0, expandedGrid.trafficAt(28, 30));

        // Anche una mappa completamente piena non deve superare il limite.
        for (int row = 0; row < 40; row++)
            for (int column = 0; column < 40; column++)
                if (expandedGrid.getCell(row, column).isEmpty())
                    expandedGrid.restoreConstruction(new Road(), row, column);
        assertEquals(1600, expandedGrid.getOccupiedCellCount());
        assertFalse(expandedGrid.expandIfNeeded());
        assertEquals(40, new Grid(40, 40).getNumberOfRows());
        assertThrows(IllegalArgumentException.class, () -> new Grid(41, 40));
        assertThrows(IllegalArgumentException.class, () -> new Grid(40, 41));
    }

    // ---------- countBuildableCells ----------

    // Verifica che senza strade non ci siano celle edificabili.
    @Test
    void countBuildableCellsIsZeroWhenNoRoadIsPlaced() {
        assertEquals(0, grid.countBuildableCells());
    }

    // Verifica il conteggio delle celle vuote adiacenti alle strade.
    @Test
    void countBuildableCellsCountsEmptyCellsAdjacentToRoads() {
        // Una singola strada in mezzo alla griglia ha 4 celle vuote adiacenti
        grid.placeConstruction(road, 10, 10);

        assertEquals(4, grid.countBuildableCells());
    }

    // Verifica che la generazione automatica dell'erba sia disattivata.
    @Test
    void automaticGrassGenerationIsDisabled()
    {
        Grid localGrid = new Grid();

        localGrid.restoreConstruction(new Park(), 9, 10);
        localGrid.restoreConstruction(new Park(), 10, 9);
        localGrid.restoreConstruction(new Park(), 10, 11);

        localGrid.placeConstruction(new Road(), 0, 0);

        assertTrue(localGrid.getCell(10, 10).isEmpty());
    }

    // Verifica che la generazione dell'erba funzioni solo se abilitata esplicitamente.
    @Test
    void grassGeneratorWorksOnlyWhenExplicitlyEnabled()
    {
        Grid localGrid = new Grid();

        localGrid.restoreConstruction(new Park(), 9, 10);
        localGrid.restoreConstruction(new Park(), 10, 9);
        localGrid.restoreConstruction(new Park(), 10, 11);
        localGrid.setGrassGenerationSuspended(false);

        localGrid.placeConstruction(new Road(), 0, 0);

        assertInstanceOf(Grass.class, localGrid.getCell(10, 10).getConstruction());
    }

    // Verifica che la criminalità non trasformi in erba un'area ancora raggiungibile.
    @Test
    void criminalActivityDoesNotTurnReachableAreaIntoGrass()
    {
        Grid localGrid = new Grid();

        localGrid.restoreConstruction(new Road(), 10, 8);

        int[][] wallCells =
                {
                        {9, 10},
                        {9, 11},
                        {11, 9},
                        {12, 10},
                        {12, 11},
                        {10, 12},
                        {11, 12}
                };

        for (int[] position : wallCells)
        {
            localGrid.restoreConstruction(new Park(), position[0], position[1]);
        }

        localGrid.placeConstruction(new CriminalActivity(), 10, 9);

        assertTrue(localGrid.getCell(10, 10).isEmpty());

        assertTrue(localGrid.getCell(10, 11).isEmpty());

        assertTrue(localGrid.getCell(11, 10).isEmpty());

        assertTrue(localGrid.getCell(11, 11).isEmpty());
    }

    // ---------- restoreConstruction ----------

    // Verifica che non sia possibile ripristinare una costruzione nulla.
    @Test
    void restoreConstructionWithNullThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> grid.restoreConstruction(null, 0, 0));
    }

    // Verifica che il ripristino fuori dalla griglia generi un'eccezione.
    @Test
    void restoreConstructionOutsideGridThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> grid.restoreConstruction(road, -1, 0));
    }

    // Verifica che due costruzioni salvate non possano occupare la stessa cella.
    @Test
    void restoreConstructionOnOccupiedCellThrowsException() {
        grid.placeConstruction(road, 5, 5);

        assertThrows(IllegalStateException.class, () -> grid.restoreConstruction(anotherRoad, 5, 5));
    }

    // Verifica il piazzamento e l'inizializzazione della costruzione ripristinata.
    @Test
    void restoreConstructionPlacesConstructionAndInitializesIt() {
        grid.restoreConstruction(building, 8, 8);

        Cell cell = grid.getCell(8, 8);
        assertFalse(cell.isEmpty());
        assertEquals(building, cell.getConstruction());
        verify(building).initializeAfterPlacement(grid, 8, 8);
    }

    // ---------- rebuildConnectionsAfterLoad ----------

    // Verifica il ripristino dei collegamenti stradali ed energetici dopo il caricamento.
    @Test
    void rebuildConnectionsAfterLoadUpdatesRoadsAndEnergyConnections()
    {
        Grid localGrid = new Grid();

        Road localRoad = new Road();

        PowerPlant localPowerPlant = new PowerPlant();

        Residential residential = new Residential();

        localGrid.restoreConstruction(localRoad, 5, 5);

        localGrid.restoreConstruction(localPowerPlant, 5, 6);

        localGrid.restoreConstruction(residential, 5, 4);

        localGrid.rebuildConnectionsAfterLoad();

        assertTrue(residential.isRoadConnected());

        assertTrue(residential.isPowerPlantConnected());

        assertSame(localPowerPlant, residential.getConnectedPowerPlant());
    }
}
