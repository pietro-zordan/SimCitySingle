package model;

// Contiene le informazioni necessarie alla GUI per mostrare un'esplosione.
public class ExplosionInfo
{
    private final int row;
    private final int column;
    private final int radius;
    private final boolean nuclear;

    // Crea le informazioni di un'esplosione non nucleare.
    public ExplosionInfo(int row, int column, int radius)
    {
        this(row, column, radius, false);
    }

    // Memorizza posizione, raggio e natura dell'esplosione.
    public ExplosionInfo(int row, int column, int radius, boolean nuclear)
    {
        this.row = row;
        this.column = column;
        this.radius = radius;
        this.nuclear = nuclear;
    }

    // Restituisce la riga del centro dell'esplosione.
    public int getRow()
    {
        return row;
    }

    // Restituisce la colonna del centro dell'esplosione.
    public int getColumn()
    {
        return column;
    }

    // Restituisce il raggio dell'esplosione.
    public int getRadius()
    {
        return radius;
    }

    // Indica se l'esplosione è di origine nucleare.
    public boolean isNuclear()
    {
        return nuclear;
    }
}
