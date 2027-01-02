package model;

import java.util.Arrays;

// Carico equivalente in avvicinamento a un collo di bottiglia. I viaggi
// effettivi restano separati e non vengono mai creati dal rallentamento.
public record RoadQueues(int north, int east, int south, int west)
{
    public static final RoadQueues NONE = new RoadQueues(0, 0, 0, 0);

    public int peak()
    {
        return Math.max(Math.max(north, south), Math.max(east, west));
    }

    static int heading(int dr, int dc)
    {
        if (dr < 0) return 0;
        if (dc > 0) return 1;
        if (dr > 0) return 2;
        return 3;
    }

    int toward(int heading)
    {
        return switch (heading)
        {
            case 0 -> north;
            case 1 -> east;
            case 2 -> south;
            default -> west;
        };
    }

    // Una curva larga occupa più celle ma ha solo due uscite fisiche.
    public int toward(int dr, int dc, Road.Section section)
    {
        if (dr == 0 && dc == 0) return 0;
        if (section != null && section.bend() != null)
        {
            var bend = section.bend();
            if (dc == -bend.dx() || dr == bend.dy()) return toward(heading(bend.dy(), 0));
            return toward(heading(0, bend.dx()));
        }
        return toward(heading(dr, dc));
    }

    static int reach(int load, int capacity)
    {
        long percent = 100L * load;
        if (percent > 200L * capacity) return 8;
        if (percent > 150L * capacity) return 6;
        if (percent > 100L * capacity) return 4;
        if (percent > 85L * capacity) return 2;
        if (percent > 60L * capacity) return 1;
        return 0;
    }

    // Risale la rete solo dalle sorgenti reali. Su un anello si seguono
    // le distanze minime e tra code sovrapposte prevale la più intensa.
    static RoadQueues[] spread(int[] capacity, double[] load, int[][] neighbors, int[][] headings)
    {
        int size = capacity.length;
        RoadQueues[] result = new RoadQueues[size];
        Arrays.fill(result, NONE);
        int[][] pressure = new int[size][];
        int[] queue = new int[size], distance = new int[size];
        double[] strength = new double[size];
        Arrays.fill(distance, -1);

        for (int source = 0; source < size; source++)
        {
            if (capacity[source] == 0) continue;
            int local = (int) Math.round(load[source]);
            int range = reach(local, capacity[source]);
            if (range == 0) continue;
            queue[0] = source;
            distance[source] = 0;
            strength[source] = Math.min(2.4, (double) local / capacity[source]) - 0.60;
            int end = 1;
            for (int j = 0; j < end; j++)
            {
                int node = queue[j];
                int steps = distance[node] + 1;
                if (steps > range) break;
                double upstream = strength[node];
                if (neighbors[node].length >= 3) upstream *= 0.5;
                for (int prev : neighbors[node])
                {
                    if (distance[prev] < 0)
                    {
                        distance[prev] = steps;
                        strength[prev] = 0;
                        queue[end++] = prev;
                    }
                    if (distance[prev] != steps) continue;
                    // Una strada più capiente assorbe la fila se il carico
                    // in arrivo non raggiunge nemmeno la sua soglia del 60%.
                    double factor = upstream;
                    if (capacity[prev] > capacity[node])
                        factor = Math.max(0, (0.60 + upstream) * capacity[node] / capacity[prev] - 0.60);
                    strength[prev] = Math.max(strength[prev], factor);
                    double ratio = 0.60 + factor * (range + 1 - steps) / (range + 1);
                    int equivalent = (int) Math.round(ratio * capacity[prev]);
                    if (equivalent <= Math.round(load[prev]) || equivalent * 100 <= 60 * capacity[prev]) continue;
                    if (pressure[prev] == null) pressure[prev] = new int[4];
                    int direction = directionTo(prev, node, neighbors, headings);
                    pressure[prev][direction] = Math.max(pressure[prev][direction], equivalent);
                }
            }
            for (int j = 0; j < end; j++) distance[queue[j]] = -1;
        }
        for (int i = 0; i < size; i++)
        {
            int[] p = pressure[i];
            if (p != null) result[i] = new RoadQueues(p[0], p[1], p[2], p[3]);
        }
        return result;
    }

    static int directionTo(int from, int to, int[][] neighbors, int[][] headings)
    {
        for (int i = 0; i < neighbors[from].length; i++)
            if (neighbors[from][i] == to) return headings[from][i];
        throw new IllegalArgumentException("Tratti non collegati");
    }
}
