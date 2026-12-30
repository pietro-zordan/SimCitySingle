package model;

// Contiene le informazioni necessarie alla GUI per mostrare un'esplosione.
public class ExplosionInfo
{
    private final int row;
    private final int column;
    private final int radius;
    private final boolean nuclear;
    private StadiumHit stadiumHit;

    public record StadiumHit(int row, int column, int work, int ring) { }

    // Prima di liberare le nove celle salva il centro e il primo anello che tocca il perimetro.
    void recordStadium(int r, int c, Stadium stadium)
    {
        var section = stadium.section(r,c);
        int centerRow = r + 1 - section.row();
        int centerColumn = c + 1 - section.column();
        int distance = Math.max(Math.abs(centerRow-row), Math.abs(centerColumn-column));
        stadiumHit = new StadiumHit(centerRow, centerColumn, section.work(), distance-1);
    }

    public StadiumHit stadiumHit() { return stadiumHit; }

    // La prima onda visibile può arrivare da una centrale diversa da quella visitata per prima.
    public ExplosionInfo withStadiumHit(StadiumHit target, int ring)
    {
        var copy = new ExplosionInfo(row, column, radius, nuclear);
        copy.stadiumHit = new StadiumHit(target.row(), target.column(), target.work(), ring);
        return copy;
    }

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
