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

        Kind(String label, int capacity, int price, int maintenance)
        {
            this.label = label;
            this.capacity = capacity;
            this.price = price;
            this.maintenance = maintenance;
        }
    }

    private Kind kind;

    public Road() { this(Kind.CLASSIC); }

    public Road(Kind kind)
    {
        super(0, 0, -kind.price);
        this.kind = kind;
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
