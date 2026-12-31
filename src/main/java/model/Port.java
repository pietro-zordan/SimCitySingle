package model;

import java.util.ArrayList;
import java.util.List;

// Il porto incassa solo dalle consegne alle portacontainer.
public final class Port extends Construction
{
    public static final int MAINTENANCE_COST = 250;

    // I due posti seguono il molo anche quando la griglia si espande.
    // Zero nei vecchi salvataggi e prima che il camion parta per la nave in testa.
    public record Cargo(PortTrade.Order first, PortTrade.Order waiting, boolean paid, int readyTick)
    {
        public Cargo(PortTrade.Order first, PortTrade.Order waiting, boolean paid)
        {
            this(first, waiting, paid, 0);
        }
    }

    boolean readyForDelivery(PortTrade.Order order, int tick, int delay)
    {
        if (order == null || order != cargo.first || cargo.paid) return false;
        if (cargo.readyTick == 0 && delay > 0)
            cargo = new Cargo(order, cargo.waiting, false, tick + delay);
        return tick >= cargo.readyTick;
    }
    void clearTrafficDelay()
    {
        if (cargo.readyTick != 0) cargo = new Cargo(cargo.first, cargo.waiting, cargo.paid);
    }

    private Cargo cargo = new Cargo(null, null, false);
    private final List<Integer> arrivals = new ArrayList<>();

    // Una nave in coda, partita o divorata conta comunque nella finestra mobile del porto.
    boolean canAcceptArrival(int tick, int window, int limit)
    {
        arrivals.removeIf(arrival -> arrival <= tick - window);
        return arrivals.size() < limit;
    }

    void registerArrival(int tick) { arrivals.add(tick); }

    public List<Integer> saveArrivalTicks() { return List.copyOf(arrivals); }

    public void restoreArrivalTicks(List<Integer> saved)
    {
        arrivals.clear();
        if (saved != null) arrivals.addAll(saved);
    }

    public Cargo cargo() { return cargo; }

    public void restoreCargo(Cargo saved)
    {
        if (saved != null) cargo = saved;
    }

    void enqueue(PortTrade.Order order)
    {
        if (cargo.first == null) cargo = new Cargo(order, null, false);
        else if (cargo.waiting == null) cargo = new Cargo(cargo.first, order, cargo.paid, cargo.readyTick);
        else throw new IllegalStateException("Port full");
    }

    void markPaid() { cargo = new Cargo(cargo.first, cargo.waiting, true); }

    void depart(PortTrade.Order order)
    {
        if (order != null && order == cargo.first)
            cargo = new Cargo(cargo.waiting, null, false);
    }

    // Una nave divorata prima della vendita libera il proprio posto senza incassare.
    boolean cancelUnpaid(PortTrade.Order order)
    {
        if (order == null) return false;
        if (order == cargo.first && !cargo.paid)
        {
            cargo = new Cargo(cargo.waiting, null, false);
            return true;
        }
        if (order == cargo.waiting)
        {
            cargo = new Cargo(cargo.first, null, cargo.paid, cargo.readyTick);
            return true;
        }
        return false;
    }

    // L'assicurazione ricostruisce il porto, senza ripristinare navi e consegne perdute.
    @Override public int prepareForRemoval()
    {
        cargo = new Cargo(null, null, false);
        return super.prepareForRemoval();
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

    @Override public int getMaintenanceCost() { return MAINTENANCE_COST; }
}
