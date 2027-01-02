package model;

import java.util.ArrayList;
import java.util.List;

// Il lato identifica la strada da cui si arriva all'incrocio.
// L'ordine di posa stabilisce quale semaforo resta spento se sono dispari.
public record TrafficLights(List<Side> installed)
{
    public enum Side
    {
        NORTH(-1, 0), EAST(0, 1), SOUTH(1, 0), WEST(0, -1);

        public final int dr, dc;

        Side(int dr, int dc)
        {
            this.dr = dr;
            this.dc = dc;
        }
    }

    public enum Lamp { OFF, GREEN, YELLOW, RED }

    public static final TrafficLights NONE = new TrafficLights(List.of());
    private static final double GREEN_SECONDS = 6;
    private static final double YELLOW_SECONDS = 1.5;
    private static final double ALL_RED_SECONDS = 1;
    private static final double PHASE = GREEN_SECONDS + YELLOW_SECONDS + ALL_RED_SECONDS;

    public TrafficLights
    {
        installed = List.copyOf(installed);
        if (installed.stream().distinct().count() != installed.size())
            throw new IllegalArgumentException("Un solo semaforo per ingresso");
    }

    TrafficLights toggle(Side side)
    {
        var next = new ArrayList<>(installed);
        if (!next.remove(side)) next.add(side);
        return new TrafficLights(next);
    }

    public int activeCount() { return installed.size() / 2 * 2; }

    public boolean active(Side side)
    {
        int index = installed.indexOf(side);
        return index >= 0 && index < activeCount();
    }

    // I due sensi dello stesso asse hanno sempre lo stesso colore.
    public Lamp lamp(Side side, double seconds)
    {
        if (!active(side)) return Lamp.OFF;
        double phase = (seconds + (side.dc == 0 ? PHASE : 0)) % (2 * PHASE);
        if (phase < GREEN_SECONDS) return Lamp.GREEN;
        if (phase < GREEN_SECONDS + YELLOW_SECONDS) return Lamp.YELLOW;
        return Lamp.RED;
    }
}
