package model;

// Il porto incassa solo dalle consegne alle portacontainer.
public final class Port extends Construction
{
    // I due posti seguono il molo anche quando la griglia si espande.
    public record Cargo(PortTrade.Order first, PortTrade.Order waiting, boolean paid) { }
    private Cargo cargo = new Cargo(null, null, false);

    public Cargo cargo() { return cargo; }

    public void restoreCargo(Cargo saved)
    {
        if (saved != null) cargo = saved;
    }

    void enqueue(PortTrade.Order order)
    {
        if (cargo.first == null) cargo = new Cargo(order, null, false);
        else if (cargo.waiting == null) cargo = new Cargo(cargo.first, order, cargo.paid);
        else throw new IllegalStateException("Port full");
    }

    void markPaid() { cargo = new Cargo(cargo.first, cargo.waiting, true); }

    void depart(PortTrade.Order order)
    {
        if (order != null && order == cargo.first)
            cargo = new Cargo(cargo.waiting, null, false);
    }

    public Port()
    {
        super(0, 0, -75_000);
    }

    @Override public ConstructionType getType() { return ConstructionType.PORT; }
    @Override public int getUnlockTick() { return 400; }

    static boolean onCoast(int row, int column, int rows, int columns)
    {
        return row == 0 || column == 0 || row == rows - 1 || column == columns - 1;
    }
}
