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
    // dx e dy indicano i due lati aperti del quadrato, verso i rettilinei.
    public record Bend(int row, int column, int width, int dx, int dy)
    {
        public int x(int col) { return dx > 0 ? column + width - 1 - col : col - column; }
        public int y(int r) { return dy > 0 ? row + width - 1 - r : r - row; }

        // I percorsi nella griglia sono L concentriche. Ogni ingresso ha una sola uscita.
        public int ring(int r, int col) { return Math.max(x(col), y(r)); }

        boolean opens(int dr, int dc) { return dr == dy || dc == dx; }
    }

    public record Section(Axis axis, int row, int column, int width, int index, Bend bend)
    {
        public Section(Axis axis, int row, int column, int width, int index)
        {
            this(axis, row, column, width, index, null);
        }

        public int cellRow() { return row + (axis == Axis.HORIZONTAL ? index : 0); }
        public int cellColumn() { return column + (axis == Axis.VERTICAL ? index : 0); }
    }

    // Geometria derivata dalle fasce, ricostruita anche dopo un caricamento.
    private transient Bend bend;
    Bend bend() { return bend; }
    void setBend(Bend value) { bend = value; }

    private TrafficLights lights = TrafficLights.NONE;

    public TrafficLights lights() { return lights; }

    public void restoreLights(TrafficLights value)
    {
        lights = value == null ? TrafficLights.NONE : value;
    }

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
                axis == Axis.HORIZONTAL ? row - anchorRow : column - anchorColumn, bend);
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

    public static boolean sameBend(Section a, Section b)
    {
        return a != null && b != null && a.bend() != null && a.bend().equals(b.bend());
    }

    // I veicoli non possono attraversare lo spartitraffico. In curva mantengono
    // lo stesso percorso anche quando cambia l'asse delle fasce sottostanti.
    public static boolean drivable(Kind a, Section sa, Kind b, Section sb, int dr, int dc)
    {
        if (sameBend(sa, sb))
        {
            Bend turn = sa.bend();
            return turn.ring(sa.cellRow(), sa.cellColumn()) == turn.ring(sb.cellRow(), sb.cellColumn());
        }
        return !sameStrip(sa, sb) && connects(a, sa, b, sb, dr, dc);
    }

    private static boolean joins(Bend bend, Section straight, int dr, int dc)
    {
        if (straight == null || straight.bend() != null || !bend.opens(dr, dc)) return false;
        if (dc != 0) return straight.axis() == Axis.HORIZONTAL && straight.row() == bend.row();
        return straight.axis() == Axis.VERTICAL && straight.column() == bend.column();
    }

    public static boolean connects(Kind a, Section sa, Kind b, Section sb, int dr, int dc)
    {
        if (sameStrip(sa, sb) || sameBend(sa, sb)) return true;
        if (sa != null && sa.bend() != null) return a == b && joins(sa.bend(), sb, dr, dc);
        if (sb != null && sb.bend() != null) return a == b && joins(sb.bend(), sa, -dr, -dc);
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
