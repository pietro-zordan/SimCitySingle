package model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

// Flussi aggregati per tick. La simulazione non dipende dalle auto animate né dal tempo reale.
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

    private final int width;
    private final int[] capacity;
    private final int[] representative;
    private final int[][] neighbors;
    private final double[] homes, services, load;
    private final int[] queue, distance;
    private final double[] flow;

    Traffic(Grid grid, int[][] directions)
    {
        width = grid.getNumberOfColumns();
        int size = width * grid.getNumberOfRows();
        capacity = new int[size];
        representative = new int[size];
        Arrays.fill(representative, -1);
        neighbors = new int[size][];
        homes = new double[size];
        services = new double[size];
        load = new double[size];
        queue = new int[size];
        distance = new int[size];
        flow = new double[size];

        // Ogni fascia larga ha un unico nodo, capacità e carico, anche se occupa più celle.
        Map<Construction, java.util.Set<Integer>> entrances = new LinkedHashMap<>();
        Map<Integer, java.util.Set<Integer>> links = new LinkedHashMap<>();
        for (int i = 0; i < size; i++)
        {
            int row = i / width, col = i % width;
            if (!(grid.getCell(row, col).getConstruction() instanceof Road road)) continue;
            int node = road.width() == 1 ? i : road.anchorRow() * width + road.anchorColumn();
            representative[i] = node;
            capacity[node] = road.kind().capacity;
            links.computeIfAbsent(node, key -> new java.util.LinkedHashSet<>());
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
                    if (next != node && grid.roadsConnect(row, col, r, c)) links.get(node).add(next);
                }
                else if (building != null && DEMAND.containsKey(building.getType()))
                    entrances.computeIfAbsent(building, key -> new java.util.LinkedHashSet<>()).add(node);
            }
        }
        links.forEach((node, adjacent) -> neighbors[node] = adjacent.stream().mapToInt(Integer::intValue).toArray());
        entrances.forEach((building, roads) -> {
            if (building instanceof Stadium stadium && stadium.work() < Stadium.BUILD_TICKS) return;
            double[] group = building instanceof Residential ? homes : services;
            double share = (double) DEMAND.get(building.getType()) / roads.size();
            for (int road : roads) group[road] += share;
        });
        for (int i = 0; i < size; i++)
        {
            if (homes[i] > 0) distribute(i, homes[i], services);
            if (services[i] > 0) distribute(i, services[i], homes);
        }
    }

    // Una visita in ampiezza per accesso attivo, mai una per singolo veicolo.
    // Le destinazioni più vicine e con più attività attraggono più spostamenti.
    private void distribute(int start, double trips, double[] destinations)
    {
        Arrays.fill(distance, -1);
        distance[start] = 0;
        queue[0] = start;
        int end = 1;
        double total = 0;
        for (int index = 0; index < end; index++)
        {
            int i = queue[index];
            double length = 1 + distance[i];
            flow[i] = destinations[i] / (length * length);
            total += flow[i];
            for (int next : neighbors[i])
            {
                if (distance[next] >= 0) continue;
                distance[next] = distance[i] + 1;
                queue[end++] = next;
            }
        }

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

    int at(int row, int column)
    {
        int node = representative[row * width + column];
        return node < 0 ? 0 : (int) Math.round(load[node]);
    }
}
