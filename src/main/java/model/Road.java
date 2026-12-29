package model;

// Tutte le sezioni stradali condividono collegamenti, regole di rimozione e servizi.
public class Road extends Construction
{
    public enum Kind
    {
        CLASSIC("Classica", 100, 50, 2),
        FOUR_LANES("4 corsie", 250, 150, 4),
        SIX_LANES("6 corsie", 450, 300, 7),
        EXPRESSWAY("Superstrada", 800, 600, 12),
        MOTORWAY("Autostrada", 1500, 1000, 20);

        public final String label;
        public final int capacity;
        public final int price;
        public final int maintenance;

        public int width()
        {
            return switch (this)
            {
                case SIX_LANES, EXPRESSWAY -> 2;
                case MOTORWAY -> 3;
                default -> 1;
            };
        }

        Kind(String label, int capacity, int price, int maintenance)
        {
            this.label = label;
            this.capacity = capacity;
            this.price = price;
            this.maintenance = maintenance;
        }
    }

    public enum Axis { HORIZONTAL, VERTICAL }

    // Una sezione larga è un solo tratto: le celle condividono la stessa costruzione.
    public record Section(Axis axis, int row, int column, int width, int index) { }

    private Kind kind;
    private Axis axis;
    private int anchorRow, anchorColumn;

    public Road() { this(Kind.CLASSIC); }

    public Road(Kind kind) { this(kind, null); }

    public Road(Kind kind, Axis axis)
    {
        super(0, 0, -kind.price);
        this.kind = kind;
        this.axis = kind.width() > 1 ? axis : null;
    }

    // Un asse assente nei salvataggi precedenti identifica una vecchia strada da una cella.
    public Axis axis() { return axis; }
    public int width() { return axis == null ? 1 : kind.width(); }
    int anchorRow() { return anchorRow; }
    int anchorColumn() { return anchorColumn; }
    void locate(int row, int column) { anchorRow = row; anchorColumn = column; }
    void chooseAxis(Axis value) { if (kind.width() > 1) axis = value; }
    public boolean isAnchor(int row, int column)
    {
        return width() == 1 || (row == anchorRow && column == anchorColumn);
    }
    int rowAt(int offset) { return anchorRow + (axis == Axis.HORIZONTAL ? offset : 0); }
    int columnAt(int offset) { return anchorColumn + (axis == Axis.VERTICAL ? offset : 0); }
    public Section section(int row, int column)
    {
        if (width() == 1) return null;
        return new Section(axis, anchorRow, anchorColumn, width(),
                axis == Axis.HORIZONTAL ? row - anchorRow : column - anchorColumn);
    }

    // I tratti larghi ricevono innesti dalle testate; le strade strette hanno incroci normali.
    public static boolean faces(Section section, int dr, int dc)
    {
        return section == null || (section.axis() == Axis.HORIZONTAL ? dc != 0 : dr != 0);
    }

    public static boolean sameStrip(Section a, Section b)
    {
        return a != null && b != null && a.row() == b.row() && a.column() == b.column()
                && a.axis() == b.axis();
    }

    public static boolean connects(Kind a, Section sa, Kind b, Section sb, int dr, int dc)
    {
        if (sameStrip(sa, sb)) return true;
        if (!faces(sa, dr, dc) || !faces(sb, -dr, -dc)) return false;
        // I vecchi salvataggi senza geometria mantengono la loro rete preesistente.
        if (sa == null && sb == null) return true;
        if (Math.abs(a.ordinal() - b.ordinal()) > 1) return false;
        if (sa != null && sb != null)
            return sa.axis() == sb.axis() && (sa.axis() == Axis.HORIZONTAL
                    ? sa.row() == sb.row() : sa.column() == sb.column());
        return true;
    }

    public Kind kind() { return kind; }
    boolean requiresExpandedMap() { return kind != Kind.CLASSIC; }

    // Mantiene la stessa istanza durante l'ampliamento, inclusi i collegamenti.
    void upgrade(Kind target)
    {
        if (target.capacity <= kind.capacity)
            throw new IllegalStateException("Scegli una strada di capacità superiore.");
        kind = target;
    }

    @Override public ConstructionType getType() { return ConstructionType.ROAD; }
    @Override public boolean canBeRemoved() { return false; }
    @Override public int getPlacementPrice() { return -kind.price; }
    @Override public int getMaintenanceCost() { return kind.maintenance; }
}
