package model;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

// Flussi aggregati per tick. Le auto animate e le ore di punta non determinano il bilancio.
public final class Traffic
{
    // Unica tabella per simulazione e guida nel gioco.
    public static final Map<ConstructionType, Integer> DEMAND = Map.ofEntries(
            Map.entry(ConstructionType.RESIDENTIAL, 30),
            Map.entry(ConstructionType.COMMERCIAL, 20),
            Map.entry(ConstructionType.INDUSTRIAL, 50),
            Map.entry(ConstructionType.PARK, 5),
            Map.entry(ConstructionType.POWER_PLANT, 15),
            Map.entry(ConstructionType.NUCLEAR_PLANT, 25),
            Map.entry(ConstructionType.BANK, 15),
            Map.entry(ConstructionType.CONSTRUCTION_COMPANY, 30),
            Map.entry(ConstructionType.POLICE_STATION, 15),
            Map.entry(ConstructionType.FIRE_STATION, 15),
            Map.entry(ConstructionType.MILITARY_BASE, 25),
            Map.entry(ConstructionType.WASTE_TREATMENT_PLANT, 40),
            Map.entry(ConstructionType.PORT, 150),
            Map.entry(ConstructionType.STADIUM, 120),
            Map.entry(ConstructionType.CASINO, 60));

    public static final int MATCH_TRIPS = 360;

    public enum Level
    {
        FREE("Scorrevole", 0, 1, 0, 0),
        MODERATE("Moderato", 0, 0.88, 0, 0),
        HEAVY("Intenso", 10, 0.70, 0, 0),
        JAM("Congestione", 25, 0.48, 10, 5),
        BLOCKED("Blocco", 50, 0.30, 25, 10);

        public final String label;
        public final int loss, pollution, spread;
        public final double speed;

        Level(String label, int loss, double speed, int pollution, int spread)
        {
            this.label = label;
            this.loss = loss;
            this.speed = speed;
            this.pollution = pollution;
            this.spread = spread;
        }
    }

    public static Level level(int load, int capacity)
    {
        long percent = 100L * load;
        if (percent > 150L * capacity) return Level.BLOCKED;
        if (percent > 100L * capacity) return Level.JAM;
        if (percent > 85L * capacity) return Level.HEAVY;
        if (percent > 60L * capacity) return Level.MODERATE;
        return Level.FREE;
    }

    static int demand(Construction building, boolean match)
    {
        if (building instanceof Commercial shop && shop.isOnStrike()) return 0;
        if (building instanceof Stadium stadium)
        {
            if (stadium.work() < Stadium.BUILD_TICKS) return 0;
            if (match) return MATCH_TRIPS;
        }
        int base = DEMAND.getOrDefault(building.getType(), 0);
        if (building instanceof EconomicBuilding business && business.isPowered())
            return business.withStaff(base);
        if (building instanceof Residential home)
            base = Math.round(base * home.getPopulation() / (float) Residential.MAX_POPULATION);
        return building.isPowered() ? base : Math.round(base * 0.25f);
    }

    // L'impatto medio tiene conto di tutti gli accessi e delle alternative di pari distanza.
    public record Impact(int loss, int unhappiness, int delay)
    {
        static final Impact NONE = new Impact(0, 0, 0);
    }

    private final Map<Construction, Impact> impacts = new IdentityHashMap<>();
    private record Demand(int trips, int residents) { }
    private final Map<Construction, Demand> demands = new IdentityHashMap<>();
    private int pollution;
    private final int width;
    private final int[] capacity;
    private final int[] representative;
    private final int[][] neighbors, headings;
    private final RoadQueues[] queues;
    private final double[] homes, services, ports, shops, load;
    private final int[] queue, distance;
    private final double[] flow;

    Traffic(Grid grid, int[][] directions, boolean match)
    {
        width = grid.getNumberOfColumns();
        int size = width * grid.getNumberOfRows();
        capacity = new int[size];
        representative = new int[size];
        Arrays.fill(representative, -1);
        neighbors = new int[size][];
        headings = new int[size][];
        homes = new double[size];
        services = new double[size];
        shops = new double[size];
        ports = new double[size];
        load = new double[size];
        queue = new int[size];
        distance = new int[size];
        flow = new double[size];
        if (!grid.trafficEnabled())
        {
            queues = new RoadQueues[0];
            return;
        }

        // Ogni fascia larga ha un unico nodo, capacità e carico, anche se occupa più celle.
        Map<Construction, Set<Integer>> entrances = new LinkedHashMap<>();
        Map<Integer, Map<Integer, Integer>> links = new LinkedHashMap<>();
        for (int i = 0; i < size; i++)
        {
            int row = i / width, col = i % width;
            if (!(grid.getCell(row, col).getConstruction() instanceof Road road)) continue;
            int node = road.width() == 1 ? i : road.anchorRow() * width + road.anchorColumn();
            Road.Bend bend = road.bend();
            if (bend != null) node = bend.row() * width + bend.column();
            representative[i] = node;
            capacity[node] = road.kind().capacity;
            links.computeIfAbsent(node, key -> new LinkedHashMap<>());
        }
        for (int i = 0; i < size; i++)
        {
            int node = representative[i];
            if (node < 0) continue;
            int row = i / width, col = i % width;
            for (int[] direction : directions)
            {
                int r = row + direction[0], c = col + direction[1];
                if (!grid.isInside(r, c)) continue;
                Construction building = grid.getCell(r, c).getConstruction();
                if (building instanceof Road)
                {
                    int next = representative[r * width + c];
                    if (next != node && grid.roadsConnect(row, col, r, c))
                        links.get(node).put(next, RoadQueues.heading(r - row, c - col));
                }
                else if (building != null && DEMAND.containsKey(building.getType()))
                    entrances.computeIfAbsent(building, key -> new java.util.LinkedHashSet<>()).add(node);
            }
        }
        links.forEach((node, adjacent) -> {
            neighbors[node] = adjacent.keySet().stream().mapToInt(Integer::intValue).toArray();
            headings[node] = adjacent.values().stream().mapToInt(Integer::intValue).toArray();
        });
        entrances.forEach((building, roads) -> {
            int trips = demand(building, match);
            demands.put(building, new Demand(trips, building.getPopulation()));
            double share = (double) trips / roads.size();
            for (int road : roads)
            {
                if (building instanceof Residential) homes[road] += share;
                else if (building instanceof Port) ports[road] += share;
                else services[road] += share;
                if (building instanceof Commercial && building.isPowered()) shops[road] += share;
            }
        });
        double[] workplaces = new double[size];
        for (int i = 0; i < size; i++) workplaces[i] = services[i] + ports[i];
        for (int i = 0; i < size; i++)
        {
            if (homes[i] > 0) distribute(i, homes[i], workplaces);
            if (services[i] > 0) distribute(i, services[i], homes);
            if (ports[i] > 0) distribute(i, ports[i], shops);
        }
        queues = RoadQueues.spread(capacity, load, neighbors, headings);
        boolean affected = false;
        int[] losses = new int[size];
        for (int i = 0; i < size; i++)
        {
            if (capacity[i] == 0) continue;
            Level level = level((int) Math.round(load[i]), capacity[i]);
            Level worst = level(Math.max((int) Math.round(load[i]), queues[i].peak()), capacity[i]);
            pollution += worst.pollution;
            losses[i] = level.loss;
            if (worst.loss > 0) affected = true;
        }
        if (!affected) return;

        // Seconda visita solo se esiste almeno un tratto critico. Riusa la memoria fra le origini.
        double[][] risk = new double[3][size];
        Impact[] residents = new Impact[size], business = new Impact[size], freight = new Impact[size];
        entrances.forEach((building, roads) -> {
            if (demands.get(building).trips == 0) return;
            boolean home = building instanceof Residential;
            boolean port = building instanceof Port;
            if (!home && !port && !(building instanceof EconomicBuilding)) return;
            Impact[] cache = home ? residents : port ? freight : business;
            double[] targets = home ? workplaces : port ? shops : homes;
            int loss = 0, discomfort = 0, delay = 0;
            for (int road : roads)
            {
                if (cache[road] == null) cache[road] = impactFrom(road, targets, losses, risk);
                Impact part = cache[road];
                loss += part.loss;
                discomfort += part.unhappiness;
                delay += part.delay;
            }
            float count = roads.size();
            int unhappiness = home ? Math.round(discomfort / count * building.getPopulation()
                    / Residential.MAX_POPULATION) : 0;
            impacts.put(building, new Impact(Math.round(loss / count), unhappiness, Math.round(delay / count)));
        });
    }

    int pollution() { return pollution; }
    Impact impact(Construction building) { return impacts.getOrDefault(building, Impact.NONE); }

    // Le chiusure, la popolazione e la corrente possono cambiare anche senza modificare la mappa.
    boolean current(boolean match)
    {
        for (var entry : demands.entrySet())
        {
            Construction building = entry.getKey();
            Demand previous = entry.getValue();
            if (previous.residents != building.getPopulation() || previous.trips != demand(building, match))
                return false;
        }
        return true;
    }

    // Visita in ampiezza per accesso attivo, mai per singolo veicolo.
    private int visit(int start, double[] destinations)
    {
        Arrays.fill(distance, -1);
        distance[start] = 0;
        queue[0] = start;
        int end = 1;

        for (int index = 0; index < end; index++)
        {
            int i = queue[index];
            double length = 1 + distance[i];
            flow[i] = destinations[i] / (length * length);

            for (int next : neighbors[i])
            {
                if (distance[next] >= 0) continue;
                distance[next] = distance[i] + 1;
                queue[end++] = next;
            }
        }

        return end;
    }

    private void distribute(int start, double trips, double[] destinations)
    {
        int end = visit(start, destinations);
        double total = 0;
        for (int j = 0; j < end; j++) total += flow[queue[j]];
        // Senza una destinazione raggiungibile resta soltanto il traffico locale.
        if (total == 0)
        {
            load[start] += trips;
            return;
        }

        // Risali i percorsi minimi. A parità di distanza dividi in proporzione alla capacità.
        for (int index = end - 1; index >= 0; index--)
        {
            int i = queue[index];
            if (flow[i] == 0) continue;
            load[i] += trips * flow[i] / total;
            if (i == start) continue;
            int sum = 0;
            for (int prev : neighbors[i])
                if (distance[prev] == distance[i] - 1) sum += capacity[prev];
            for (int prev : neighbors[i])
                if (distance[prev] == distance[i] - 1) flow[prev] += flow[i] * capacity[prev] / sum;
        }
    }

    // Per ogni soglia calcola la quota di viaggi che la supera almeno una volta.
    // Sullo stesso viaggio conta solo la coda peggiore, anche su rettilinei molto lunghi.
    private Impact impactFrom(int start, double[] targets, int[] losses, double[][] risk)
    {
        int end = visit(start, targets);
        double total = 0, heavy = 0, jam = 0, blocked = 0;
        for (int j = 0; j < end; j++)
        {
            int node = queue[j];
            double a = 0, b = 0, c = 0;
            int sum = 0;
            for (int prev : neighbors[node])
            {
                if (distance[prev] != distance[node] - 1) continue;
                sum += capacity[prev];
                // La coda pesa solo sui viaggi che imboccano il ramo rallentato.
                int loss = 0;
                if (queues[prev] != RoadQueues.NONE)
                {
                    int heading = RoadQueues.directionTo(prev, node, neighbors, headings);
                    loss = level(queues[prev].toward(heading), capacity[prev]).loss;
                }
                a += capacity[prev] * (loss >= Level.HEAVY.loss ? 1 : risk[0][prev]);
                b += capacity[prev] * (loss >= Level.JAM.loss ? 1 : risk[1][prev]);
                c += capacity[prev] * (loss >= Level.BLOCKED.loss ? 1 : risk[2][prev]);
            }
            if (sum == 0) sum = 1;
            risk[0][node] = losses[node] >= Level.HEAVY.loss ? 1 : a / sum;
            risk[1][node] = losses[node] >= Level.JAM.loss ? 1 : b / sum;
            risk[2][node] = losses[node] >= Level.BLOCKED.loss ? 1 : c / sum;
            double weight = flow[node];
            total += weight;
            heavy += weight * risk[0][node];
            jam += weight * risk[1][node];
            blocked += weight * risk[2][node];
        }
        if (total == 0)
        {
            total = 1;
            heavy = risk[0][start];
            jam = risk[1][start];
            blocked = risk[2][start];
        }
        double loss = (heavy - jam) * Level.HEAVY.loss + (jam - blocked) * Level.JAM.loss
                + blocked * Level.BLOCKED.loss;
        // Per una casa piena si perdono 50 o 100 punti. Per una nave si attende 1 o 2 tick.
        double delay = (jam + blocked) / total;
        return new Impact((int) Math.round(loss / total), (int) Math.round(50 * delay), (int) Math.round(delay));
    }

    RoadQueues queuesAt(int row, int column)
    {
        int node = representative[row * width + column];
        return node < 0 ? RoadQueues.NONE : queues[node];
    }

    int at(int row, int column)
    {
        int node = representative[row * width + column];
        return node < 0 ? 0 : (int) Math.round(load[node]);
    }
}
