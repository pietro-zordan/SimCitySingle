package Events;

import model.Cell;
import model.City;
import model.Grid;
import model.FireStation;
import model.EnergyManager.Position;
import model.NuclearPlant;
import model.Park;
import model.Road;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/* Gestisce l'evento incendio.
   Distrugge le costruzioni (tranne le strade) e può propagarsi alle celle vicine. */
public class Fire extends Event{

    private final Grid grid;
    private static final int UNPROTECTED_PARK_WEIGHT = 4;
    private static final int UNPROTECTED_PARK_SPREAD = 90;
    private final Random random;
    private int generation;
    // Le fiamme vicine si vedranno solo al prossimo tick, anche se il mezzo è già arrivato.
    private final Set<Cell> queued = new LinkedHashSet<>();

    // Celle che verranno bruciate durante il tick successivo
    private final Set<Cell> cellsToBurnNextTick = new LinkedHashSet<>();

    // Include anche le celle che hanno resistito, per non ripetere il tiro da più lati.
    private final Set<Cell> involvedCells = new HashSet<>();

    // Conserva l'abbinamento fra edificio e caserma quando un'altra squadra finisce prima.
    private final Map<Cell, Position> assigned = new LinkedHashMap<>();
    // Ogni caserma può salvare un solo edificio nella stessa ondata dell'incendio.
    private final Set<Position> usedStations = new LinkedHashSet<>();

    // Inizializza l'incendio e il valore necessario per il suo avvio casuale.
    public Fire(City city, Grid grid) {
        this(city, grid, new Random());
    }

    Fire(City city, Grid grid, Random random) {
        super(city);
        this.grid = grid;
        this.random = random;
        launchNumber = 25;
    }

    // Senza caserme ogni parco ha quattro possibilità di estrazione, gli altri edifici una.
    private List<Cell> ignitionChoices()
    {
        List<Cell> choices = new ArrayList<>();
        boolean noStations = grid.getFireStationCount() == 0;

        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                Cell cell = grid.getCell(row, column);

                if (!isBurnable(cell)) continue;
                int weight = 1;
                if (noStations && cell.getConstruction() instanceof Park) weight = UNPROTECTED_PARK_WEIGHT;
                for (int i = 0; i < weight; i++) choices.add(cell);
            }
        }

        return choices;
    }

    /* Distrugge la costruzione presente nella cella
       e prova a propagare l'incendio alle celle vicine. */
    public void burn(Cell cell) {

        if (!isBurnable(cell))
        {
            return;
        }

        grid.removeConstruction(cell.getRow(), cell.getColumn());
        spread(cell, 0);
    }

    private void spread(Cell cell, int delayRisk)
    {
        int row = cell.getRow();
        int col = cell.getColumn();

        int[][] directions = {
                {-1, 0}, // up
                {1, 0},  // down
                {0, -1}, // left
                {0, 1}   // right
        };

        for (int[] dir : directions) {
            int newRow = row + dir[0];
            int newColumn = col + dir[1];

            if (grid.isInside(newRow, newColumn)) {
                Cell neighbor = grid.getCell(newRow, newColumn);
                if (isBurnable(neighbor)) {
                    willItBurn(neighbor, delayRisk);
                }
            }
        }
    }

    // Probabilità di base per gli edifici della stessa ondata.
    public int spreadPercent()
    {
        return spreadPercent(false);
    }

    private int spreadPercent(boolean park)
    {
        int stations = grid.getFireStationCount();
        if (park && stations == 0) return UNPROTECTED_PARK_SPREAD;
        return Math.max(0, 50 - 10 * generation * stations);
    }

    public void willItBurn(Cell cell)
    {
        willItBurn(cell, 0);
    }

    private void willItBurn(Cell cell, int delayRisk)
    {
        if (!isBurnable(cell) || !involvedCells.add(cell)) return;
        int chance = Math.min(100, spreadPercent(cell.getConstruction() instanceof Park) + delayRisk);
        if (random.nextInt(100) < chance)
        {
            queued.add(cell);
        }
    }

    // I fulmini non possono incendiare acqua, asfalto, prati o parchi.
    public static boolean isLightningTarget(Cell cell)
    {
        if (!isBurnable(cell)) return false;
        return switch (cell.getConstruction().getType())
        {
            case GRASS, PARK -> false;
            default -> true;
        };
    }

    public boolean igniteBuilding(Cell cell)
    {
        if (!isLightningTarget(cell)) return false;
        cellsToBurnNextTick.add(cell);
        involvedCells.add(cell);
        return true;
    }

    public List<List<Position>> routes()
    {
        var choices = new LinkedHashMap<Cell, List<List<Position>>>();
        var orders = new LinkedHashMap<Position, List<Position>>();
        for (Cell target : cellsToBurnNextTick)
        {
            if (!isBurnable(target)) continue;
            var routes = FireStation.routes(grid, target, cellsToBurnNextTick, grid.getFireStationCount())
                    .stream().filter(route -> !usedStations.contains(route.get(0))).toList();
            choices.put(target, routes);
            for (var route : routes)
            {
                if (route.get(0).equals(assigned.get(target))) orders.put(route.get(0), route);
            }
        }

        var waiting = new LinkedHashSet<>(choices.keySet());
        for (var route : orders.values()) waiting.remove(destination(route));
        for (Cell target : waiting)
        {
            if (orders.size() == grid.getFireStationCount()) break;
            dispatch(target, choices, orders, new HashSet<>());
        }
        assigned.clear();
        for (var route : orders.values()) assigned.put(destination(route), route.get(0));
        return List.copyOf(orders.values());
    }

    // Prima cerca un mezzo libero. Se tutte le caserme sono occupate, verifica se una
    // delle fiamme già servite può essere raggiunta anche da un'altra caserma.
    private boolean dispatch(Cell target, Map<Cell, List<List<Position>>> choices,
                             Map<Position, List<Position>> orders, Set<Position> visited)
    {
        for (var route : choices.get(target))
        {
            Position station = route.get(0);
            if (!orders.containsKey(station))
            {
                orders.put(station, route);
                return true;
            }
        }
        for (var route : choices.get(target))
        {
            Position station = route.get(0);
            if (!visited.add(station)) continue;
            Cell previous = destination(orders.get(station));
            if (dispatch(previous, choices, orders, visited))
            {
                orders.put(station, route);
                return true;
            }
        }
        return false;
    }

    private Cell destination(List<Position> route)
    {
        Position end = route.get(route.size() - 1);
        return grid.getCell(end.row(), end.column());
    }

    // true indica che l'intervento si è concluso, anche se il mezzo è arrivato troppo tardi.
    public boolean extinguish(Cell target)
    {
        return extinguish(target, null);
    }

    // Se l'intervento arriva dalla GUI deve corrispondere al mezzo realmente assegnato.
    public boolean extinguish(Cell target, Position station)
    {
        for (var route : routes())
            if (destination(route) == target && (station == null || station.equals(route.get(0))))
                return completeIntervention(route);
        return false;
    }

    private static int rescuePercent(int roadCells)
    {
        if (roadCells <= 5) return 100;
        if (roadCells <= 10) return 90;
        if (roadCells <= 15) return 75;
        if (roadCells <= 20) return 60;
        if (roadCells <= 30) return 40;
        return 20;
    }

    // L'arrivo del camion e Next Tick risolvono lo stesso intervento una sola volta.
    private boolean completeIntervention(List<Position> route)
    {
        Cell target = destination(route);
        Position station = route.get(0);
        if (!cellsToBurnNextTick.contains(target) || !isBurnable(target)
                || !usedStations.add(station)) return false;
        cellsToBurnNextTick.remove(target);
        assigned.remove(target);
        // Il primo punto è la caserma, l'ultimo è l'edificio in fiamme.
        int chance = rescuePercent(route.size() - 2);
        int delayRisk = grid.routeTraffic(route).spread;
        if (chance < 100 && random.nextInt(100) >= chance)
        {
            grid.removeConstruction(target.getRow(), target.getColumn());
            city.refreshStatistics();
        }
        spread(target, delayRisk);
        return true;
    }

    @Override
    public void updateOfOneTick()
    {
        // Completa solo gli interventi assegnati ai mezzi ancora disponibili.
        // Si fissano i percorsi prima di distruggere gli edifici rimasti.
        for (var route : routes())
            completeIntervention(route);

        for (Cell cell : new ArrayList<>(cellsToBurnNextTick))
            burn(cell);
        cellsToBurnNextTick.clear();
        for (Cell cell : queued)
        {
            if (isBurnable(cell)) cellsToBurnNextTick.add(cell);
        }
        queued.clear();
        assigned.clear();
        usedStations.clear();
        generation++;
        city.refreshStatistics();
    }

    public void forget(Cell cell)
    {
        cellsToBurnNextTick.remove(cell);
        queued.remove(cell);
    }

    public List<Cell> getQueuedCells() { return new ArrayList<>(queued); }

    public List<Position> getUsedStations() { return new ArrayList<>(usedStations); }

    public void restoreUsedStations(List<Position> stations)
    {
        usedStations.clear();
        if (stations != null)
            for (Position station : stations)
                if (station != null && grid.isInside(station.row(), station.column()))
                    usedStations.add(station);
    }

    public void restoreSpread(int elapsed, List<Cell> saved)
    {
        generation = Math.max(0, elapsed);
        queued.clear();
        for (Cell cell : saved) if (isBurnable(cell)) queued.add(cell);
    }

    // Una centrale nucleare con protezione avanzata non può essere coinvolta dall'incendio.
    private static boolean isBurnable(Cell cell) {
        if (cell == null || cell.isEmpty() || cell.getConstruction() instanceof Road
                || cell.getConstruction() instanceof model.Stadium) {
            return false;
        }

        if (cell.getConstruction() instanceof NuclearPlant) {
            NuclearPlant nuclearPlant = (NuclearPlant) cell.getConstruction();
            return !nuclearPlant.isFireProtected();
        }

        return true;
    }

    public List<Cell> getPendingCells()
    {
        return new ArrayList<>(cellsToBurnNextTick);
    }

    public List<Cell> getInvolvedCells()
    {
        return new ArrayList<>(involvedCells);
    }

    // Le celle già distrutte non vengono bruciate una seconda volta.
    public void restoreFire(List<Cell> pending, List<Cell> involved)
    {
        cellsToBurnNextTick.clear();
        assigned.clear();
        usedStations.clear();
        involvedCells.clear();
        queued.clear();
        generation = 0;
        for (Cell cell : pending) if (isBurnable(cell)) cellsToBurnNextTick.add(cell);
        involvedCells.addAll(involved);
    }

    // Verifica se la cella indicata è coinvolta nell'incendio.
    public boolean isCellOnFire(int row, int column) {
        if (!grid.isInside(row, column))
        {
            return false;
        }

        return cellsToBurnNextTick.contains(grid.getCell(row, column));
    }
    //l'evento finisce quando la lista che contiene le celle che bruceranno il prossimo turno è vuota
    @Override
    public boolean isFinished(int tickPassed){
        return cellsToBurnNextTick.isEmpty() && queued.isEmpty();
    }

    //aggiunge un controllo se non ci sono edifici bruciabili l'evento non parte
    @Override
    public boolean canStart()
    {
        return super.canStart() && !ignitionChoices().isEmpty();
    }

    // Si sceglie sempre un solo focolaio e la frequenza degli incendi resta invariata.
    @Override
    public void start()
    {
        List<Cell> candidates = ignitionChoices();
        if (candidates.isEmpty()) return;
        Cell startCell = candidates.get(random.nextInt(candidates.size()));
        cellsToBurnNextTick.add(startCell);
        involvedCells.add(startCell);
    }

    // Restituisce il tipo corrispondente all'incendio.
    @Override
    public EventType getType()
    {
        return EventType.FIRE;
    }
}
