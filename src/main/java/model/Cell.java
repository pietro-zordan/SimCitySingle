package model;

import java.util.function.Consumer;

/* Rappresenta una singola posizione della griglia.
   Memorizza le proprie coordinate e l'eventuale costruzione presente. */
public class Cell {

    private final int row;
    private final int column;
    private Construction construction;
    private final Consumer<Cell> onChange;

    // Crea una cella vuota nelle coordinate indicate.
    public Cell(int row, int column) {
        this(row, column, null);
    }

    // Le celle appartenenti a una griglia notificano ogni modifica dell'occupazione.
    Cell(int row, int column, Consumer<Cell> onChange) {
        this.row = row;
        this.column = column;
        this.onChange = onChange;
        this.construction = null;
    }

    // Aggiorna gli indici della griglia dopo una modifica, anche se la cella viene usata direttamente.
    private void notifyChange() {
        if (onChange != null) {
            onChange.accept(this);
        }
    }

    // Restituisce la riga della cella.
    public int getRow() {
        return row;
    }

    // Restituisce la colonna della cella.
    public int getColumn() {
        return column;
    }

    // Restituisce la costruzione presente nella cella.
    public Construction getConstruction() {
        return construction;
    }

    // Controlla se la cella non contiene costruzioni.
    public boolean isEmpty() {
        return construction == null;
    }

    // Inserisce una costruzione soltanto se la cella è vuota.
    public void placeConstruction(Construction construction)
    {
        if (construction == null)
        {
            throw new IllegalArgumentException("The construction cannot be null");
        }

        if (!isEmpty())
        {
            throw new IllegalStateException("The cell is already occupied");
        }

        this.construction = construction;
        notifyChange();
    }

    // Rimuove e restituisce la costruzione presente nella cella.
    public Construction removeConstruction()
    {
        Construction removedConstruction = construction;
        construction = null;
        notifyChange();

        return removedConstruction;
    }

    /* Aggiorna la costruzione presente e comunica alla griglia
       se deve essere rimossa al termine del tick. */
    public boolean updateOfOneTick()
    {
        boolean mustRemove = false;
        if(!isEmpty())
        {
            construction.updateOfOneTick();
            mustRemove= construction.mustBeRemoved();
        }
        return mustRemove;
    }
}