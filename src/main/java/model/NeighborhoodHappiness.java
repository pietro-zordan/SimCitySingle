package model;

import java.util.ArrayList;
import java.util.List;

// Punti di felicità derivati dalla rete stradale attuale. Non si accumulano tra i tick.
public record NeighborhoodHappiness(int workAccess, int shortCommute, int police, int fire, int boom)
{
    private static final int MAX_COMMUTE = 12;
    private static final int SHORT_COMMUTE = 5;
    private static final int SERVICE_RANGE = 8;
    private static final int BOOM_LIMIT = 500;
    private static final int[][] DIRECTIONS = {{-1, 0}, {0, 1}, {1, 0}, {0, -1}};
    static final NeighborhoodHappiness NONE = new NeighborhoodHappiness(0, 0, 0, 0, 0);

    public int total()
    {
        return workAccess + shortCommute + police + fire + boom;
    }

    static NeighborhoodHappiness calculate(Grid grid)
    {
        return new Routes(grid).calculate();
    }

    private record Commute(int home, int workplace) { }

    // Una sola copia dei posti disponibili e una coda riutilizzata per tutte le case.
    private static final class Routes
    {
        private final Grid grid;
        private final int columns;
        private final int[] remaining;
        private final int[] visited;
        private final Cell[] queue;
        private final List<List<Commute>> byDistance = new ArrayList<>();
        private int police;
        private int fire;

        Routes(Grid grid)
        {
            this.grid = grid;
            columns = grid.getNumberOfColumns();
            int size = grid.getNumberOfRows() * columns;
            remaining = new int[size];
            visited = new int[size];
            queue = new Cell[size];
            for (int i = 0; i <= MAX_COMMUTE; i++) byDistance.add(new ArrayList<>());
        }

        NeighborhoodHappiness calculate()
        {
            for (int row = 0; row < grid.getNumberOfRows(); row++)
            {
                for (int col = 0; col < columns; col++)
                {
                    Cell cell = grid.getCell(row, col);
                    Construction building = cell.getConstruction();
                    if (building == null || !building.isPowered()) continue;
                    int index = row * columns + col;
                    if (building instanceof Residential && building.getPopulation() > 0)
                    {
                        remaining[index] = building.getPopulation();
                        findDestinations(cell, index);
                    }
                    else if (building instanceof EconomicBuilding)
                        remaining[index] = building.getNumberOfEmployee();
                }
            }
            return assignJobs();
        }

        // La distanza conta le caselle di strada percorse, anche nelle curve.
        // Il primo incontro di ogni edificio è il più vicino, anche con più ingressi.
        private void findDestinations(Cell home, int index)
        {
            int mark = index + 1;
            queue[0] = home;
            int head = 0;
            int tail = 1;
            boolean hasPolice = false;
            boolean hasFire = false;
            for (int distance = 0; distance <= MAX_COMMUTE && head < tail; distance++)
            {
                int end = tail;
                while (head < end)
                {
                    Cell current = queue[head++];
                    for (int[] direction : DIRECTIONS)
                    {
                        int row = current.getRow() + direction[0];
                        int col = current.getColumn() + direction[1];
                        if (!grid.isInside(row, col)) continue;
                        int next = row * columns + col;
                        if (visited[next] == mark) continue;
                        Cell cell = grid.getCell(row, col);
                        Construction building = cell.getConstruction();
                        if (building instanceof Road)
                        {
                            visited[next] = mark;
                            if (distance < MAX_COMMUTE) queue[tail++] = cell;
                        }
                        else if (distance > 0 && building != null && building.isPowered())
                        {
                            visited[next] = mark;
                            if (building instanceof EconomicBuilding)
                                byDistance.get(distance).add(new Commute(index, next));
                            if (distance <= SERVICE_RANGE)
                            {
                                if (building instanceof PoliceStation) hasPolice = true;
                                if (building instanceof FireStation) hasFire = true;
                            }
                        }
                    }
                }
            }
            if (hasPolice) police += remaining[index];
            if (hasFire) fire += remaining[index];
        }

        // Prima i tragitti più brevi. Ogni residente e ogni posto contano al massimo una volta.
        // Questa stima riguarda solo la felicità, non cambia l'occupazione della simulazione.
        private NeighborhoodHappiness assignJobs()
        {
            int workers = 0;
            int nearby = 0;
            int boom = 0;
            for (int distance = 1; distance <= MAX_COMMUTE; distance++)
            {
                for (Commute route : byDistance.get(distance))
                {
                    int job = route.workplace();
                    int count = Math.min(remaining[route.home()], remaining[job]);
                    if (count == 0) continue;
                    remaining[route.home()] -= count;
                    remaining[job] -= count;
                    workers += count;
                    if (distance <= SHORT_COMMUTE) nearby += count;
                    var workplace = (EconomicBuilding) grid.getCell(job / columns, job % columns).getConstruction();
                    if (workplace.hasEconomicBoost()) boom += count;
                }
            }
            return new NeighborhoodHappiness(workers, 2 * nearby, police, fire, Math.min(boom, BOOM_LIMIT));
        }
    }
}
