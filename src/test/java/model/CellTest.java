package model;

import model.Cell;
import model.Construction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CellTest {

    @Mock
    private Construction construction;

    private Cell cell;

    // Prepara una cella di prova per ciascun test.
    @BeforeEach
    void setUp() {
        cell = new Cell(2, 3);
    }

    // Verifica le coordinate iniziali della cella.
    @Test
    void newCellHasCorrectRowAndColumn() {
        assertEquals(2, cell.getRow());
        assertEquals(3, cell.getColumn());
    }

    // Verifica che una nuova cella sia vuota.
    @Test
    void newCellIsEmpty() {
        assertTrue(cell.isEmpty());
        assertNull(cell.getConstruction());
    }

    // Verifica che il piazzamento occupi la cella.
    @Test
    void placeConstructionFillsCell() {
        cell.placeConstruction(construction);
        //si assicura del corretto output di isEmpty
        assertFalse(cell.isEmpty());
        assertEquals(construction, cell.getConstruction());
    }

    // Verifica che non sia possibile piazzare una costruzione nulla.
    @Test
    void placeConstructionWithNullThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> cell.placeConstruction(null));
    }

    // Verifica che non sia possibile piazzare una costruzione su una cella occupata.
    @Test
    void placeConstructionOnOccupiedCellThrowsException() {
        cell.placeConstruction(construction);

        Construction anotherConstruction = mock(Construction.class);

        assertThrows(IllegalStateException.class, () -> cell.placeConstruction(anotherConstruction));
    }

    // Verifica che la rimozione svuoti la cella e restituisca la costruzione rimossa.
    @Test
    void removeConstructionReturnsRemovedConstructionAndEmptiesCell() {
        cell.placeConstruction(construction);

        Construction removed = cell.removeConstruction();

        assertEquals(construction, removed);
        assertTrue(cell.isEmpty());
    }

    // Verifica che la rimozione da una cella vuota restituisca null.
    @Test
    void removeConstructionOnEmptyCellReturnsNull() {
        Construction removed = cell.removeConstruction();

        assertNull(removed);
    }

    // Verifica che il tick di una cella vuota restituisca false.
    @Test
    void updateOfOneTickOnEmptyCellReturnsFalse() {
        assertFalse(cell.updateOfOneTick());
    }

    // Verifica che il tick della cella aggiorni la costruzione presente.
    @Test
    void updateOfOneTickCallsUpdateOnConstruction() {
        cell.placeConstruction(construction);

        cell.updateOfOneTick();

        verify(construction).updateOfOneTick();
    }

    //controlla updateOfOneTick rispetto al valore di MustBeRemuved
    @Test
    void updateOfOneTickReturnsTrueWhenConstructionMustBeRemoved() {
        when(construction.mustBeRemoved()).thenReturn(true);
        cell.placeConstruction(construction);

        boolean result = cell.updateOfOneTick();

        assertTrue(result);
    }

    // Verifica che il tick restituisca false se la costruzione non deve essere rimossa.
    @Test
    void updateOfOneTickReturnsFalseWhenConstructionMustNotBeRemoved() {
        when(construction.mustBeRemoved()).thenReturn(false);
        cell.placeConstruction(construction);

        boolean result = cell.updateOfOneTick();

        assertFalse(result);
    }
}