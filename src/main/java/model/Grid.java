package model;

import util.PerformanceMonitor;

import java.util.*;

/* Gestisce le celle della griglia e le operazioni sulle costruzioni.
   Controlla piazzamento, rimozione, collegamenti e aggiornamento dei tick. */
public class Grid
{
    private static final int INITIAL_GRID_SIZE = 20;
    private static final int GRID_EXPANSION_STEP = 10;
    private static final int MAX_GRID_SIZE = 40;
    private static final double EXPANSION_THRESHOLD = 0.99;

    private Traffic traffic;
    private boolean congestionEnabled = true;

    void invalidateTraffic()
    {
        traffic = null;
    }

    public boolean trafficEnabled()
    {
        return congestionEnabled && numberOfRows >= 20 && numberOfColumns >= 20;
    }

    // La modalità classica conserva ogni casella stradale ma non le categorie avanzate.
    // La conversione non è una costruzione o demolizione a pagamento.
    public boolean setTrafficEnabled(boolean enabled)
    {
        if (congestionEnabled == enabled) return false;
        congestionEnabled = enabled;
        traffic = null;
        matchActive = false;
        if (!enabled)
        {
            boolean converted = false;
            for (Cell cell : new ArrayList<>(occupiedCells.values()))
            {
                if (cell.getConstruction() instanceof Port port) port.clearTrafficDelay();
                if (!(cell.getConstruction() instanceof Road road) || road.kind() == Road.Kind.CLASSIC) continue;
                cell.removeConstruction();
                Road classic = new Road();
                classic.locate(cell.getRow(), cell.getColumn());
                classic.restoreLights(road.lights());
                cell.placeConstruction(classic);
                classic.initializeAfterPlacement(this, cell.getRow(), cell.getColumn());
                energyManager.registerConstruction(classic, cell.getRow(), cell.getColumn());
                converted = true;
            }
            if (converted)
            {
                updateRoadConnections();
                energyManager.updatePowerConnections();
            }
        }
        return true;
    }

    // Il primo accesso dopo una modifica calcola i flussi di tutte le strade.
    public int trafficAt(int row, int column)
    {
        if (!trafficEnabled() || !(getCell(row, column).getConstruction() instanceof Road)) return 0;
        return traffic().at(row, column);
    }

    public RoadQueues queuesAt(int row, int column)
    {
        if (!trafficEnabled()) return RoadQueues.NONE;
        return traffic().queuesAt(row, column);
    }

    private boolean matchActive;

    public boolean setMatchTraffic(boolean active)
    {
        if (!trafficEnabled() || matchActive == active) return false;
        matchActive = active;
        traffic = null;
        return true;
    }

    private Traffic traffic()
    {
        if (traffic == null) traffic = new Traffic(this, ORTHOGONAL_DIRECTIONS, matchActive);
        return traffic;
    }

    Traffic trafficForStatistics()
    {
        if (traffic != null && !traffic.current(matchActive)) traffic = null;
        return traffic();
    }

    public Traffic.Impact trafficImpact(Construction building)
    {
        return traffic().impact(building);
    }

    public Traffic.Level routeTraffic(List<EnergyManager.Position> route)
    {
        Traffic.Level worst = Traffic.Level.FREE;
        for (int i = 0; i < route.size(); i++)
        {
            var point = route.get(i);
            int r = point.row(), c = point.column();
            if (!(getCell(r, c).getConstruction() instanceof Road road)) continue;
            int load = trafficAt(r, c);
            if (i + 1 < route.size())
            {
                var next = route.get(i + 1);
                if (getCell(next.row(), next.column()).getConstruction() instanceof Road)
                    load = Math.max(load, queuesAt(r, c).toward(next.row() - r, next.column() - c, road.section(r, c)));
            }
            Traffic.Level level = Traffic.level(load, road.kind().capacity);
            if (level.ordinal() > worst.ordinal()) worst = level;
        }
        return worst;
    }

    private void checkRoad(Construction building)
    {
        if (building instanceof Road road && road.requiresExpandedMap() && !trafficEnabled())
            throw new IllegalStateException("Le strade avanzate sono disattivate nelle impostazioni.");
    }

    void upgradeRoad(Road road, Road target, int row, int column)
    {
        checkRoad(target);
        if (target.kind().capacity <= road.kind().capacity)
            throw new IllegalStateException("Scegli una strada di capacità superiore.");
        if (road.width() > 1)
        {
            row = road.anchorRow();
            column = road.anchorColumn();
            target.chooseAxis(road.axis());
        }
        prepareRoad(target, row, column);
        validateRoad(target, road);
        road.upgrade(target.kind());
        road.chooseAxis(target.axis());
        road.locate(row, column);
        for (int i = 0; i < road.width(); i++)
        {
            Cell cell = getCell(road.rowAt(i), road.columnAt(i));
            if (cell.isEmpty()) cell.placeConstruction(road);
        }
        traffic = null;
        updateRoadConnections();
        expandIfNeeded();
    }

    private void prepareRoad(Road road, int row, int column)
    {
        if (road.kind().width() > 1 && road.axis() == null) road.chooseAxis(Road.Axis.HORIZONTAL);
        road.locate(row, column);
    }

    // Controlla tutta la fascia prima di modificare una sola cella o il budget.
    private void validateRoad(Road road, Road existing)
    {
        for (int i = 0; i < road.width(); i++)
        {
            int row = road.rowAt(i), column = road.columnAt(i);
            if (!isInside(row, column) || isCellReservedForReconstruction(row, column))
                throw new IllegalStateException("Non c'è spazio per tutta la larghezza della strada.");
            Construction occupant = getCell(row, column).getConstruction();
            if (occupant != null && occupant != existing)
                throw new IllegalStateException("Libera tutte le caselle della fascia stradale.");
            Road.Section section = road.section(row, column);
            for (int[] direction : ORTHOGONAL_DIRECTIONS)
            {
                int dr = direction[0], dc = direction[1], r = row + dr, c = column + dc;
                if (!isInside(r, c) || !(getCell(r, c).getConstruction() instanceof Road neighbor)
                        || neighbor == existing) continue;
                Road.Section other = neighbor.section(r, c);
                if (!Road.faces(section, dr, dc) || !Road.faces(other, -dr, -dc))
                {
                    // Una strada larga non ha accessi laterali. Conserva gli innesti già in uso.
                    if (existing != null && occupant == existing && roadsConnect(row, column, r, c))
                        throw new IllegalStateException("L'ampliamento interromperebbe un incrocio. Allarga il rettilineo accanto.");
                    continue;
                }
                if (Math.abs(road.kind().ordinal() - neighbor.kind().ordinal()) > 1
                        || !Road.connects(road.kind(), section, neighbor.kind(), other, dr, dc))
                    throw new IllegalStateException("Innesto non valido: usa strade di categoria consecutiva e allinea le carreggiate.");
            }
        }
        // Un tratto può iniziare una rete indipendente: gli innesti esistono solo
        // dove geometria e categorie sono compatibili.
    }

    private void occupyRoad(Road road, int row, int column)
    {
        road.locate(row, column);
        for (int i = 0; i < road.width(); i++)
        {
            int r = road.rowAt(i), c = road.columnAt(i);
            if (!isInside(r, c) || !getCell(r, c).isEmpty())
                throw new IllegalStateException("Fascia stradale fuori mappa o occupata.");
        }
        for (int i = 0; i < road.width(); i++)
            getCell(road.rowAt(i), road.columnAt(i)).placeConstruction(road);
    }

    boolean roadsConnect(int row, int column, int r, int c)
    {
        if (!isInside(r, c) || !(getCell(row, column).getConstruction() instanceof Road a)
                || !(getCell(r, c).getConstruction() instanceof Road b)) return false;
        return Road.connects(a.kind(), a.section(row, column), b.kind(), b.section(r, c), r-row, c-column);
    }

    // Contano solo gli ingressi percorribili. Le corsie di una stessa
    // fascia e le celle di una curva non sono strade laterali.
    public List<TrafficLights.Side> junctionSides(int row, int column)
    {
        if (!isInside(row, column)) return List.of();
        Cell center = getCell(row, column);
        if (!(center.getConstruction() instanceof Road road) || road.width() != 1) return List.of();
        List<TrafficLights.Side> sides = new ArrayList<>(4);
        for (var side : TrafficLights.Side.values())
        {
            int r = row + side.dr, c = column + side.dc;
            if (isInside(r, c) && canDrive(center, getCell(r, c))) sides.add(side);
        }
        return sides.size() >= 3 ? List.copyOf(sides) : List.of();
    }

    public TrafficLights lightsAt(int row, int column)
    {
        if (!(getCell(row, column).getConstruction() instanceof Road road)) return TrafficLights.NONE;
        TrafficLights lights = road.lights();
        if (lights.installed().isEmpty()) return TrafficLights.NONE;
        var sides = junctionSides(row, column);
        if (sides.containsAll(lights.installed())) return lights;
        return new TrafficLights(lights.installed().stream().filter(sides::contains).toList());
    }

    public TrafficLights toggleLight(int row, int column, TrafficLights.Side side)
    {
        if (side == null || !junctionSides(row, column).contains(side))
            throw new IllegalArgumentException("Scegli un ingresso collegato a un incrocio a T o a quattro vie.");
        Road road = (Road) getCell(row, column).getConstruction();
        TrafficLights lights = lightsAt(row, column).toggle(side);
        road.restoreLights(lights);
        return lights;
    }

    boolean canDrive(Cell a, Cell b)
    {
        if (!(a.getConstruction() instanceof Road first) || !(b.getConstruction() instanceof Road second)) return false;
        return Road.drivable(first.kind(), first.section(a.getRow(), a.getColumn()),
                second.kind(), second.section(b.getRow(), b.getColumn()),
                b.getRow() - a.getRow(), b.getColumn() - a.getColumn());
    }

    private List<Cell> adjacentCells(Cell cell)
    {
        var result = new ArrayList<Cell>(4);
        for (int[] direction : ORTHOGONAL_DIRECTIONS)
        {
            int row = cell.getRow() + direction[0], column = cell.getColumn() + direction[1];
            if (isInside(row, column)) result.add(getCell(row, column));
        }
        return result;
    }

    // Una sezione larga è una sola carreggiata. Il camion non può tagliare
    // lo spartitraffico per passare tra due celle della stessa sezione.
    Set<Product> freightProducts(int row, int column, java.util.function.Predicate<Cell> onFire)
    {
        var routes = FreightRoutes.find(getCell(row, column), this::adjacentCells,
                cell -> cell.getConstruction() instanceof Road && !onFire.test(cell),
                this::canDrive,
                cell -> cell.getConstruction() instanceof Commercial shop && shop.canProduce() && !onFire.test(cell)
                        ? shop.getProduct() : null,
                street -> true);
        return Set.copyOf(routes.keySet());
    }

    private int numberOfRows;
    private int numberOfColumns;

    // Spostamenti per raggiungere le quattro celle adiacenti.
    private static final int[][] ORTHOGONAL_DIRECTIONS =
            {
                    {-1, 0}, // Sopra
                    {1, 0},  // Sotto
                    {0, -1}, // Sinistra
                    {0, 1}   // Destra
            };

    private Cell[][] cells;

    // Indici ordinati per riga e colonna: evitano di visitare le celle vuote.
    // Sono aggiornati dalla cella stessa anche durante caricamento, demolizioni ed esplosioni.
    private final NavigableMap<Integer, Cell> occupiedCells = new TreeMap<>();
    private final NavigableMap<Integer, PowerPlant> powerPlants = new TreeMap<>();
    private boolean[][] reconstructionReserved;
    private boolean stadiumReservedForReconstruction;
    private final EnergyManager energyManager;
    private final GrassGenerator grassGenerator;
    private final List<ExplosionInfo> explosions = new ArrayList<>();
    // Per ora la generazione automatica dell'erba è disattivata, ma il sistema resta disponibile.
    private boolean grassGenerationSuspended = true;
    

    // Crea la griglia iniziale 20x20.
    public Grid()
    {
        this(INITIAL_GRID_SIZE, INITIAL_GRID_SIZE);
    }

    // Crea una griglia con una dimensione specifica.
// Verrà usato anche quando caricheremo una partita salvata.
    public Grid(int numberOfRows, int numberOfColumns)
    {
        if (numberOfRows < INITIAL_GRID_SIZE || numberOfColumns < INITIAL_GRID_SIZE
                || numberOfRows > MAX_GRID_SIZE || numberOfColumns > MAX_GRID_SIZE)
        {
            throw new IllegalArgumentException("Grid dimensions must each be between " + INITIAL_GRID_SIZE + " and " + MAX_GRID_SIZE + "; "
                    + "larger saves cannot be loaded without losing cells");
        }

        this.numberOfRows = numberOfRows;

        this.numberOfColumns = numberOfColumns;

        cells = new Cell[numberOfRows][numberOfColumns];

        reconstructionReserved = new boolean[numberOfRows][numberOfColumns];

        energyManager = new EnergyManager(this);

        for (int row = 0; row < numberOfRows; row++)
        {
            for (int column = 0; column < numberOfColumns; column++)
            {
                cells[row][column] = new Cell(row, column, this::updateCellIndexes);
            }
        }

        grassGenerator = new GrassGenerator(this);
    }

    // Aggiorna gli indici usando una chiave che resta stabile anche quando la griglia si espande.
    private void updateCellIndexes(Cell cell)
    {
        traffic = null;
        int position = cell.getRow() * MAX_GRID_SIZE + cell.getColumn();
        Construction construction = cell.getConstruction();

        if (construction == null)
        {
            occupiedCells.remove(position);
        }
        else
        {
            occupiedCells.put(position, cell);
        }

        if (construction instanceof PowerPlant powerPlant)
        {
            powerPlants.put(position, powerPlant);
        }
        else
        {
            powerPlants.remove(position);
        }
    }

    // Verifica se la posizione indicata si trova nella griglia.
    public boolean isInside(int row, int column)
    {
        return row >= 0 && row < numberOfRows && column >= 0 && column < numberOfColumns;
    }

    // Restituisce la cella presente nella posizione indicata.
    public Cell getCell(int row, int column)
    {
        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid: row=" + row + ", column=" + column);
        }

        return cells[row][column];
    }

    /* Posiziona una costruzione dopo aver controllato la posizione,
       la disponibilità della cella e il collegamento stradale. */
    public void placeConstruction(Construction construction, int row, int column)
    {
        placeConstruction(construction, row, column, null);
    }

    // Le minacce richiedono una strada e una centrale con potenza residua.
    public List<Cell> getPoweredThreatCells(Construction threat)
    {
        List<Cell> available = getBuildableCells();
        if (available.size() <= 1 || !canSupportConstruction(threat))
        {
            return new ArrayList<>();
        }
        Set<Cell> powered = energyManager.getAvailablePoweredCells(threat);
        available.removeIf(cell -> !powered.contains(cell));
        return available;
    }

    public boolean placePoweredThreat(Construction threat, Cell cell)
    {
        if (cell == null || !getPoweredThreatCells(threat).contains(cell))
        {
            return false;
        }
        PowerPlant plant = energyManager.findAvailablePlant(cell, threat);
        if (plant == null)
        {
            return false;
        }
        placeConstruction(threat, cell.getRow(), cell.getColumn(), plant);
        return true;
    }

    private void placeConstruction(Construction construction, int row, int column, PowerPlant assignedPlant)
    {
        if (construction == null)
        {
            throw new IllegalArgumentException("model.Construction cannot be null");
        }

        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid");
        }

        checkRoad(construction);
        if (isCellReservedForReconstruction(row, column))
        {
            throw new IllegalStateException("Impossibile piazzare un nuovo edificio: ricostruzione in corso");
        }

        Cell cell = getCell(row, column);

        if (!cell.isEmpty())
        {
            throw new IllegalStateException("The cell is already occupied");
        }

        if (construction instanceof Road road)
        {
            prepareRoad(road, row, column);
            validateRoad(road, null);
            occupyRoad(road, row, column);
            road.initializeAfterPlacement(this, row, column);
            energyManager.registerConstruction(road, row, column);
            updateRoadConnections();
            energyManager.updatePowerConnections();
            fillTrappedCellsWithGrass();
            expandIfNeeded();
            return;
        }

        if (construction instanceof Stadium stadium)
        {
            if (stadiumCenter() != null || stadiumReservedForReconstruction)
                throw new IllegalStateException("Puoi avere un solo stadio, anche in costruzione o ricostruzione.");
            if (!Stadium.hasRoad(this, row, column))
                throw new IllegalStateException("Serve una strada lungo un lato dello stadio.");
            stadium.occupy(this, row, column);
            expandIfNeeded();
            return;
        }

        if (construction instanceof Port && !Port.onCoast(row, column, numberOfRows, numberOfColumns))
        {
            throw new IllegalStateException("Il porto va costruito sul bordo della mappa, accanto a una strada.");
        }

        boolean placingRoad = construction.getType() == ConstructionType.ROAD;

        if (!placingRoad && countBuildableCells() == 1)
        {
            throw new IllegalStateException("Only a Road can be placed when just one buildable cell remains");
        }

        if (!placingRoad && !hasAdjacentRoad(cell))
        {
            throw new IllegalStateException("The construction must be adjacent to a Road");
        }

        cell.placeConstruction(construction);

        construction.initializeAfterPlacement(this, row, column);

        energyManager.registerConstruction(construction, row, column);

        if (placingRoad)
        {
            updateRoadConnections();
        }
        else
        {
            construction.setRoadConnected(true);
        }

        if (assignedPlant != null)
        {
            energyManager.connectReservedConstruction(assignedPlant, construction);
        }
        else
        {
            energyManager.updatePowerConnections();
        }
        fillTrappedCellsWithGrass();

        expandIfNeeded();
    }

    // La scorciatoia di sviluppo ignora la protezione delle sole strade.
    public boolean destroyRoad(int row, int column)
    {
        if (!isInside(row, column) || !(cells[row][column].getConstruction() instanceof Road)) return false;
        removeConstructionInternal(row, column, true, null);
        updateRoadConnections();
        return true;
    }

    // Rimuove la costruzione e applica l'eventuale effetto di distruzione preparato dalla costruzione stessa.
    public void removeConstruction(int row, int column)
    {
        removeConstructionInternal(row, column, false, null);
    }

    // Registra anche le distruzioni a catena causate dalla stessa rimozione.
    public void removeConstruction(int row, int column, List<ReconstructionEntry> damage)
    {
        removeConstructionInternal(row, column, false, damage);
    }

    // Rimuove una costruzione, rispettando i vincoli salvo rimozione forzata e gestendo eventuali esplosioni.
    private void removeConstructionInternal(int row, int column, boolean forced, List<ReconstructionEntry> damage)
    {
        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid");
        }

        Cell cell = getCell(row, column);

        if (cell.isEmpty())
        {
            return;
        }

        Construction construction = cell.getConstruction();

        if (!forced && !construction.canBeRemoved())
        {
            throw new IllegalStateException("This construction cannot be removed");
        }

        energyManager.removeConstruction(construction);

        int destructionRadius = construction.prepareForRemoval();

        int damageRow = row;
        int damageColumn = column;
        if (construction instanceof Stadium stadium)
        {
            Stadium.Section section = stadium.section(row, column);
            damageRow = row + 1 - section.row();
            damageColumn = column + 1 - section.column();
            stadium.vacate(this);
        }
        else if (construction instanceof Road road)
        {
            if (road.width() == 1) cell.removeConstruction();
            else for (int i = 0; i < road.width(); i++)
                getCell(road.rowAt(i), road.columnAt(i)).removeConstruction();
        }
        else cell.removeConstruction();

        // Registra lo stadio una sola volta, usando il centro anche se è colpito un settore.
        if (damage != null && !(construction instanceof Grass))
        {
            damage.add(new ReconstructionEntry(construction, damageRow, damageColumn));
        }

        if (destructionRadius > 0)
        {
            ExplosionInfo blast = new ExplosionInfo(row, column, destructionRadius,
                    construction.getType() == ConstructionType.NUCLEAR_PLANT);
            explosions.add(blast);
            makeExplosion(blast, damage);
        }
    }


    // Conta le celle occupate da strade o costruzioni reali.
    public int getOccupiedCellCount()
    {
        int count = 0;

        for (Cell cell : occupiedCells.values())
        {
            ConstructionType type = cell.getConstruction().getType();

            if (type != ConstructionType.GRASS && type != ConstructionType.CRIMINAL_ACTIVITY
                    && type != ConstructionType.TERRORISTIC_GROUP)
            {
                count++;
            }
        }

        return count;
    }


    // Restituisce la percentuale di griglia realmente occupata.
    public double getOccupiedPercentage()
    {
        int totalCells = numberOfRows * numberOfColumns;

        return (double) getOccupiedCellCount() / totalCells;
    }

    // Espande la griglia quando almeno il 99% delle celle è occupato.
    public boolean expandIfNeeded()
    {
        if (numberOfRows >= MAX_GRID_SIZE && numberOfColumns >= MAX_GRID_SIZE)
        {
            return false;
        }

        if (occupiedCells.size() < EXPANSION_THRESHOLD * numberOfRows * numberOfColumns
                || getOccupiedPercentage() < EXPANSION_THRESHOLD)
        {
            return false;
        }

        // Se un porto è ancora in cantiere, aspetta che sia tornato sulla vecchia costa.
        // L'assicurazione ripete il controllo appena libera i lotti.
        for (boolean[] row : reconstructionReserved)
            for (boolean reserved : row)
                if (reserved) return false;

        expandGrid();
        return true;
    }


    // La città rimane ancorata a nord-ovest. I porti sugli angoli seguono entrambi i bordi.
    private void expandGrid()
    {
        int oldRows = numberOfRows;
        int oldColumns = numberOfColumns;
        numberOfRows = Math.min(oldRows + GRID_EXPANSION_STEP, MAX_GRID_SIZE);
        numberOfColumns = Math.min(oldColumns + GRID_EXPANSION_STEP, MAX_GRID_SIZE);

        Cell[][] expanded = new Cell[numberOfRows][numberOfColumns];
        for (int row = 0; row < numberOfRows; row++)
        {
            for (int column = 0; column < numberOfColumns; column++)
            {
                if (row < oldRows && column < oldColumns) expanded[row][column] = cells[row][column];
                else expanded[row][column] = new Cell(row, column, this::updateCellIndexes);
            }
        }
        cells = expanded;
        traffic = null;
        reconstructionReserved = new boolean[numberOfRows][numberOfColumns];

        // Trasferisce lo stesso oggetto, incluse assicurazione, navi e quota degli arrivi.
        for (Cell cell : new ArrayList<>(occupiedCells.values()))
        {
            int row = cell.getRow();
            int col = cell.getColumn();
            if (cell.getConstruction() instanceof Port)
            {
                int newRow = row == oldRows - 1 ? numberOfRows - 1 : row;
                int newCol = col == oldColumns - 1 ? numberOfColumns - 1 : col;
                if (newRow != row || newCol != col)
                    cells[newRow][newCol].placeConstruction(cell.removeConstruction());
            }
            else if (cell.getConstruction() instanceof PowerPlant plant)
            {
                // Estende l'area servita senza azzerare le code delle centrali.
                energyManager.registerConstruction(plant, row, col);
            }
        }
        updateRoadConnections();
    }

    // Trova le celle occupate nell'area quadrata dell'esplosione, escludendo centro e strade.
    private List<Cell> getExplosionCells(int centerRow, int centerColumn, int radius)
    {
        List<Cell> explosionCells = new ArrayList<>();

        for (int row = centerRow - radius; row <= centerRow + radius; row++)
        {
            for (int column = centerColumn - radius; column <= centerColumn + radius; column++)
            {
                boolean isCenter = row == centerRow && column == centerColumn;
                if (isInside(row, column) && !isCenter)
                {
                    Cell cell = getCell(row, column);

                    if (!cell.isEmpty() && !(cell.getConstruction() instanceof Road))
                    {
                        explosionCells.add(cell);
                    }
                }
            }
        }

        return explosionCells;
    }

    // Distrugge tutte le costruzioni presenti nell'area dell'esplosione.
    private void makeExplosion(ExplosionInfo blast, List<ReconstructionEntry> damage)
    {
        List<Cell> explosionCells = getExplosionCells(blast.getRow(), blast.getColumn(), blast.getRadius());

        for (Cell cell : explosionCells)
        {
            if (!cell.isEmpty() && !(cell.getConstruction() instanceof Road))
            {
                // Una reazione a catena può aver già distrutto lo stadio in un altro anello.
                if (blast.isNuclear() && cell.getConstruction() instanceof Stadium stadium)
                    blast.recordStadium(cell.getRow(), cell.getColumn(), stadium);
                removeConstruction(cell.getRow(), cell.getColumn(), damage);
            }
        }
    }

    // Restituisce le esplosioni avvenute nella griglia.
    public List<ExplosionInfo> getExplosions()
    {
        return new ArrayList<>(explosions);
    }

    // Restituisce le esplosioni non ancora mostrate dalla GUI e poi svuota la lista.
    public List<ExplosionInfo> consumeExplosions()
    {
        List<ExplosionInfo> pendingExplosions = new ArrayList<>(explosions);

        explosions.clear();

        return pendingExplosions;
    }

    // Verifica se una delle quattro celle adiacenti contiene una strada.
    public boolean hasAdjacentRoad(Cell cell)
    {
        int row = cell.getRow();
        int column = cell.getColumn();

        for (int[] direction : ORTHOGONAL_DIRECTIONS)
        {
            int newRow = row + direction[0];
            int newColumn = column + direction[1];

            if (isInside(newRow, newColumn))
            {
                Cell neighbor = getCell(newRow, newColumn);

                if (!neighbor.isEmpty() && neighbor.getConstruction().getType() == ConstructionType.ROAD)
                {
                    return true;
                }
            }
        }

        return false;
    }

    // Verifica se nella griglia è già presente una strada.
    public boolean hasAnyRoad()
    {
        for (Cell cell : occupiedCells.values())
        {
            if (cell.getConstruction().getType() == ConstructionType.ROAD)
            {
                return true;
            }
        }

        return false;
    }

    // Conta le imprese di costruzione alimentate.
    public int getNumberOfPoweredCC()
    {
        return countConstructions(ConstructionType.CONSTRUCTION_COMPANY, true);
    }

    // Conta tutte le banche, anche quelle non alimentate.
    public int getNumberOfBanks()
    {
        return countConstructions(ConstructionType.BANK, false);
    }

    // Verifica se nella griglia è presente almeno una base militare.
    public boolean hasMilitaryBase()
    {
        for (Construction construction : getConstructions())
        {
            if (construction instanceof MilitaryBase)
            {
                return true;
            }
        }

        return false;
    }

    // Conta le basi militari presenti nella griglia.
    public int getNumberOfMilitaryBases()
    {
        int count = 0;

        for (Construction construction : getConstructions())
        {
            if (construction instanceof MilitaryBase)
            {
                count++;
            }
        }

        return count;
    }

    // Conta soltanto le banche alimentate.
    public int getNumberOfPoweredBanks()
    {
        return countConstructions(ConstructionType.BANK, true);
    }

    // Conta le centrali nucleari alimentate.
    public int getNumOfNuclearPlants()
    {
        return countConstructions(ConstructionType.NUCLEAR_PLANT, true);
    }

    public int getFireStationCount()
    {
        return countConstructions(ConstructionType.FIRE_STATION, false);
    }

    // Conta anche il cantiere, mentre hasStadium richiede un impianto aperto.
    public Cell stadiumCenter()
    {
        for (Cell cell : occupiedCells.values())
            if (cell.getConstruction() instanceof Stadium stadium && stadium.isCenter(cell.getRow(), cell.getColumn()))
                return cell;
        return null;
    }

    public boolean hasStadium()
    {
        return hasStadium((row, column) -> false);
    }

    // Un impianto è utilizzabile solo quando tutte le nove sezioni sono disponibili.
    public boolean hasStadium(java.util.function.BiPredicate<Integer, Integer> unavailable)
    {
        for (Cell cell : occupiedCells.values())
        {
            if (!(cell.getConstruction() instanceof Stadium stadium)
                    || !stadium.isCenter(cell.getRow(), cell.getColumn())
                    || stadium.work() != Stadium.BUILD_TICKS) continue;
            boolean open = true;
            for (int row = cell.getRow() - 1; row <= cell.getRow() + 1; row++)
                for (int column = cell.getColumn() - 1; column <= cell.getColumn() + 1; column++)
                    if (unavailable.test(row, column)) open = false;
            if (open) return true;
        }
        return false;
    }

    // Distribuisce le vittime fra le case più abitate, evitando di svuotarne una se possibile.
    public int removeResidents(int amount)
    {
        var homes = new PriorityQueue<Cell>(Comparator.comparingInt(
                (Cell cell) -> cell.getConstruction().getPopulation()).reversed());
        for (Cell cell : occupiedCells.values())
        {
            if (cell.getConstruction() instanceof Residential house && !house.hasNoPopulation())
                homes.add(cell);
        }

        int lost = 0;
        while (lost < amount && !homes.isEmpty())
        {
            Cell cell = homes.remove();
            Residential house = (Residential) cell.getConstruction();
            house.decreasePopulationBy(1);
            lost++;
            if (house.hasNoPopulation()) removeConstruction(cell.getRow(), cell.getColumn());
            else homes.add(cell);
        }
        return lost;
    }

    public int activeCasinos()
    {
        return countConstructions(ConstructionType.CASINO, true);
    }

    // Conta le costruzioni del tipo indicato, considerando solo quelle alimentate se richiesto.
    private int countConstructions(ConstructionType type, boolean onlyPowered)
    {
        int count = 0;

        for (Cell cell : occupiedCells.values())
        {
            Construction construction = cell.getConstruction();

            if (construction.getType() == type && (!onlyPowered || construction.isPowered()))
            {
                count++;
            }
        }

        return count;
    }

    private Road strip(int row, int column, Road.Axis axis)
    {
        if (!isInside(row, column) || !(cells[row][column].getConstruction() instanceof Road road)
                || road.axis() != axis || !road.isAnchor(row, column)) return null;
        return road;
    }

    // Cerca l'angolo solo in fondo a un rettilineo. Il quadrato deve essere
    // completo e il ramo perpendicolare deve combaciare per tutta la larghezza.
    private void findBend(Road end, int step)
    {
        boolean horizontal = end.axis() == Road.Axis.HORIZONTAL;
        int dr = horizontal ? 0 : step, dc = horizontal ? step : 0;
        int row = end.anchorRow(), col = end.anchorColumn(), w = end.width();
        if (strip(row - dr, col - dc, end.axis()) != null) return;
        for (int i = 1; i <= w; i++)
        {
            Road part = strip(row + dr * i, col + dc * i, end.axis());
            if (part == null || part.kind() != end.kind() || part.bend() != null) return;
        }
        int top = row + Math.min(0, dr) * (w - 1);
        int left = col + Math.min(0, dc) * (w - 1);
        Road before = horizontal ? strip(top - 1, left, Road.Axis.VERTICAL)
                : strip(top, left - 1, Road.Axis.HORIZONTAL);
        Road after = horizontal ? strip(top + w, left, Road.Axis.VERTICAL)
                : strip(top, left + w, Road.Axis.HORIZONTAL);
        if ((before == null) == (after == null)) return; // Nessun ramo oppure incrocio a T.
        Road branch = before != null ? before : after;
        if (branch.kind() != end.kind() || branch.bend() != null) return;
        int side = before != null ? -1 : 1;
        var bend = new Road.Bend(top, left, w, horizontal ? step : side, horizontal ? side : step);
        for (int i = 0; i < w; i++)
            strip(row + dr * i, col + dc * i, end.axis()).setBend(bend);
    }

    private void updateBends()
    {
        for (Cell cell : occupiedCells.values())
            if (cell.getConstruction() instanceof Road road) road.setBend(null);
        for (Cell cell : occupiedCells.values())
        {
            if (!(cell.getConstruction() instanceof Road road) || road.width() == 1
                    || !road.isAnchor(cell.getRow(), cell.getColumn())) continue;
            findBend(road, 1);
            if (road.bend() == null) findBend(road, -1);
        }
    }

    // Ricalcola il collegamento stradale di tutte le costruzioni.
    public void updateRoadConnections()
    {
        updateBends();
        for (Cell cell : occupiedCells.values())
        {
            if (cell.getConstruction() instanceof Stadium stadium)
            {
                if (stadium.isCenter(cell.getRow(), cell.getColumn()))
                    stadium.setRoadConnected(Stadium.hasRoad(this, cell.getRow(), cell.getColumn()));
            }
            else if (cell.getConstruction() instanceof Road road)
            {
                if (!road.isAnchor(cell.getRow(), cell.getColumn())) continue;
                boolean linked = false;
                for (int i = 0; i < road.width(); i++)
                {
                    int r = road.width() == 1 ? cell.getRow() : road.rowAt(i);
                    int c = road.width() == 1 ? cell.getColumn() : road.columnAt(i);
                    for (int[] d : ORTHOGONAL_DIRECTIONS)
                        if (roadsConnect(r, c, r+d[0], c+d[1])
                                && getCell(r+d[0], c+d[1]).getConstruction() != road) linked = true;
                }
                road.setRoadConnected(linked);
            }
            else cell.getConstruction().setRoadConnected(hasAdjacentRoad(cell));
        }
    }

    record Workforce(int population, int unemployed, int vacantJobs, List<Construction> buildings) { }

    // Ordine stabile per posizione. Arrotondando il totale progressivo, ogni abitante
    // viene assegnato una sola volta e non si perdono addetti fra un edificio e il successivo.
    Workforce assignWorkforce()
    {
        List<Construction> buildings = getConstructions();
        int population = 0;
        int jobs = 0;
        for (Construction building : buildings)
        {
            population += building.getPopulation();
            if (building instanceof EconomicBuilding business && business.isPowered())
                jobs += business.getNumberOfEmployee();
        }

        int employed = Math.min(population, jobs);
        int slots = 0;
        int assigned = 0;
        for (Construction building : buildings)
        {
            if (!(building instanceof EconomicBuilding business)) continue;
            // Durante lo sciopero il posto resta occupato. Un blackout libera gli addetti.
            if (business.isPowered()) slots += business.getNumberOfEmployee();
            int target = jobs == 0 ? 0 : (int) Math.round((double) employed * slots / jobs);
            business.assignWorkers(target - assigned);
            assigned = target;
        }
        return new Workforce(population, population - employed, jobs - employed, buildings);
    }

    // La produzione usa gli abitanti rimasti dopo la crescita e le rimozioni del tick.
    public void updateOfOneTick()
    {
        updateAndAssignWorkforce();
    }

    Workforce updateAndAssignWorkforce()
    {
        long started = PerformanceMonitor.start();
        energyManager.updatePowerConnections();
        PerformanceMonitor.end("Griglia: rete elettrica", started);
        started = PerformanceMonitor.start();

        // Prima fase: aggiorna tutte le centrali elettriche.
        for (int row = 0; row < numberOfRows; row++)
        {
            for (int column = 0; column < numberOfColumns; column++)
            {
                Cell cell = cells[row][column];

                if (!cell.isEmpty() && cell.getConstruction() instanceof PowerPlant)
                {
                    boolean mustRemove = cell.updateOfOneTick();

                    if (mustRemove)
                    {
                        removeConstruction(row, column);
                    }
                }
            }
        }

        // Seconda fase: aggiorna residenze e servizi prima di assegnare i lavoratori.
        for (int row = 0; row < numberOfRows; row++)
        {
            for (int column = 0; column < numberOfColumns; column++)
            {
                Cell cell = cells[row][column];

                if (cell.getConstruction() instanceof Stadium stadium && !stadium.isCenter(row, column)) continue;
                if (cell.getConstruction() instanceof Road road && !road.isAnchor(row, column)) continue;
                if (!cell.isEmpty() && !(cell.getConstruction() instanceof PowerPlant)
                        && !(cell.getConstruction() instanceof EconomicBuilding))
                {
                    boolean mustRemove = cell.updateOfOneTick();

                    if (mustRemove)
                    {
                        removeConstruction(row, column);
                    }
                }
            }
        }

        fillTrappedCellsWithGrass();
        Workforce workforce = assignWorkforce();
        for (Construction building : workforce.buildings())
            if (building instanceof EconomicBuilding) building.updateOfOneTick();

        // Se domanda e rete sono stabili, conserva i percorsi anche nella città 40×40.
        if (traffic != null && !traffic.current(matchActive)) traffic = null;
        PerformanceMonitor.end("Griglia: aggiornamento costruzioni", started);
        return workforce;
    }

    // Restituisce tutte le centrali presenti nella griglia.
    public List<PowerPlant> getAllPowerPlants()
    {
        return new ArrayList<>(powerPlants.values());
    }

    // Restituisce l'energia realmente utilizzata dalla centrale indicata.
    public int getPowerPlantUsedPower(PowerPlant powerPlant)
    {
        return energyManager.getUsedPower(powerPlant);
    }

    // Restituisce l'energia realmente consumata dalle costruzioni alimentate.
    public int getEnergyConsumed()
    {
        return energyManager.getEnergyConsumed();
    }

    // Restituisce il consumo richiesto da tutte le costruzioni.
    public int getTotalEnergyDemand()
    {
        return energyManager.getTotalEnergyDemand();
    }

    // Restituisce la potenza complessivamente disponibile dalle centrali attive.
    public int getEnergyAvailable()
    {
        return energyManager.getEnergyAvailable();
    }

    // Restituisce il limite massimo di energia servibile dalla città.
    public int getMaxEnergyServed()
    {
        return energyManager.getMaxEnergyServed();
    }

    // Verifica se la rete ha abbastanza capacità globale per sostenere anche la nuova costruzione.
    public boolean canSupportConstruction(Construction construction)
    {
        return energyManager.canSupportConstruction(construction);
    }

    // Registra una richiesta di ampliamento dopo un acquisto bloccato per mancanza di capacità.
    public void requestEnergyExpansion(Construction construction)
    {
        energyManager.requestExpansionFor(construction);
    }

    // Indica se è il momento di rendere disponibile la centrale nucleare nella toolbar.
    public boolean shouldShowNuclearPlant()
    {
        return energyManager.shouldShowNuclearPlant();
    }

    // Restituisce il numero di righe della griglia.
    public int getNumberOfRows()
    {
        return numberOfRows;
    }

    // Restituisce il numero di colonne della griglia.
    public int getNumberOfColumns()
    {
        return numberOfColumns;
    }

    // Conta le celle edificabili, senza creare una lista aggiuntiva.
    public int countBuildableCells()
    {
        return findBuildableCells().size();
    }

    /* Inserisce una costruzione salvata senza applicare nuovamente
       i normali vincoli di piazzamento. */
    public void restoreConstruction(Construction construction, int row, int column)
    {
        restoreConstruction(construction, row, column, false);
    }

    private void restoreConstruction(Construction construction, int row, int column, boolean reconstruction)
    {
        if (construction == null)
        {
            throw new IllegalArgumentException("The construction cannot be null");
        }

        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Saved position outside the grid");
        }

        Cell cell = getCell(row, column);

        if (!cell.isEmpty())
        {
            throw new IllegalStateException("Two saved constructions occupy the same cell");
        }

        checkRoad(construction);
        if (construction instanceof Stadium stadium) stadium.occupy(this, row, column, reconstruction);
        else if (construction instanceof Road road) occupyRoad(road, row, column);
        else cell.placeConstruction(construction);

        construction.initializeAfterPlacement(this, row, column);

        energyManager.registerConstruction(construction, row, column);
    }

    /* Dopo il caricamento ricalcola i collegamenti stradali
       e ricollega le costruzioni alle centrali. */
    public void rebuildConnectionsAfterLoad()
    {
        updateRoadConnections();
        energyManager.rebuildConnections();
    }

    // Ripristina soltanto l'edificio ricostruito senza azzerare le code delle centrali.
    public void restoreReconstructedBuilding(Construction construction, int row, int column)
    {
        restoreConstruction(construction, row, column, true);
        if (construction instanceof Stadium)
        {
            construction.setRoadConnected(Stadium.hasRoad(this, row, column));
            stadiumReservedForReconstruction = false;
        }
        else construction.setRoadConnected(hasAdjacentRoad(getCell(row, column)));
        energyManager.updatePowerConnections();
    }

    public EnergyManager.ExpansionRequest saveExpansionRequest()
    {
        return energyManager.saveExpansionRequest();
    }

    public void restoreExpansionRequest(EnergyManager.ExpansionRequest request)
    {
        energyManager.restoreExpansionRequest(request);
    }

    public List<EnergyManager.PlantState> saveEnergyState()
    {
        return energyManager.saveState();
    }

    public void restoreEnergyState(List<EnergyManager.PlantState> state)
    {
        if (state != null)
        {
            energyManager.restoreState(state);
        }
    }

    // Restituisce tutte le costruzioni presenti nella griglia.
    public List<Construction> getConstructions()
    {
        List<Construction> constructions = new ArrayList<>(occupiedCells.size());

        for (Cell cell : occupiedCells.values())
        {
            if (cell.getConstruction() instanceof Stadium stadium
                    && !stadium.isCenter(cell.getRow(), cell.getColumn())) continue;
            if (cell.getConstruction() instanceof Road road && !road.isAnchor(cell.getRow(), cell.getColumn())) continue;
            constructions.add(cell.getConstruction());
        }

        return constructions;
    }

    // Distrugge le costruzioni nell'area quadrata indicata, preserva le strade e aggiorna i collegamenti.
    public void destroyArea(int centerRow, int centerColumn, int radius)
    {
        if (!isInside(centerRow, centerColumn))
        {
            throw new IllegalArgumentException("Explosion center outside the grid");
        }

        if (radius < 0)
        {
            throw new IllegalArgumentException("Explosion radius cannot be negative");
        }

        for (int row = centerRow - radius; row <= centerRow + radius; row++)
        {
            for (int column = centerColumn - radius; column <= centerColumn + radius; column++)
            {
                if (isInside(row, column))
                {
                    Cell cell = getCell(row, column);

                    if (!cell.isEmpty() && !(cell.getConstruction() instanceof Road))
                    {
                        removeConstructionInternal(row, column, true, null);
                    }
                }
            }
        }

        updateRoadConnections();
        energyManager.updatePowerConnections();
    }

    // Distrugge una linea di celle senza ricalcolare i collegamenti stradali per ogni posizione.
    // Le strade restano intatte; l'energia viene invece aggiornata nello stesso ordine di prima
    // per non modificare le priorità di riconnessione delle centrali sovrapposte.
    public void destroyCells(Cell[] affectedCells)
    {
        boolean roadsUpdated = false;

        for (Cell affectedCell : affectedCells)
        {
            if (affectedCell == null)
            {
                continue;
            }

            int row = affectedCell.getRow();
            int column = affectedCell.getColumn();
            Cell cell = getCell(row, column);

            // La scossa non danneggia lo stadio. Eventuali esplosioni restano indipendenti.
            if (!cell.isEmpty() && !(cell.getConstruction() instanceof Road)
                    && !(cell.getConstruction() instanceof Stadium))
            {
                removeConstructionInternal(row, column, true, null);
            }

            if (!roadsUpdated)
            {
                updateRoadConnections();
                roadsUpdated = true;
            }

            energyManager.updatePowerConnections();
        }
    }

    // Restituisce la lista delle celle edificabili.
    public List<Cell> getBuildableCells()
    {
        return new ArrayList<>(findBuildableCells());
    }

    // Raccoglie le celle vuote adiacenti alle strade, escludendo quelle riservate alla ricostruzione.
    // L'insieme evita di contare più volte una cella adiacente a diverse strade.
    private Set<Cell> findBuildableCells()
    {
        Set<Cell> buildable = new HashSet<>();

        for (Cell cell : occupiedCells.values())
        {
            if (cell.getConstruction().getType() == ConstructionType.ROAD)
            {
                for (int[] direction : ORTHOGONAL_DIRECTIONS)
                {
                    int newRow = cell.getRow() + direction[0];
                    int newColumn = cell.getColumn() + direction[1];

                    if (isInside(newRow, newColumn))
                    {
                        Cell neighbor = getCell(newRow, newColumn);

                        if (neighbor.isEmpty() && !isCellReservedForReconstruction(newRow, newColumn))
                        {
                            buildable.add(neighbor);
                        }
                    }
                }
            }
        }

        return buildable;
    }


    // La generazione rimane disabilitata finché non viene attivata esplicitamente.
    private void fillTrappedCellsWithGrass()
    {
        if (!grassGenerationSuspended)
        {
            grassGenerator.fillTrappedCellsWithGrass();
        }
    }

    // Riserva una cella per la ricostruzione, impedendo nuovi piazzamenti.
    public void reserveCellForReconstruction(int row, int column)
    {
        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid");
        }

        reconstructionReserved[row][column] = true;
    }

    // Rende nuovamente disponibile una cella riservata alla ricostruzione.
    public void releaseCellFromReconstruction(int row, int column)
    {
        if (!isInside(row, column))
        {
            throw new IllegalArgumentException("Position outside the grid");
        }

        reconstructionReserved[row][column] = false;
    }

    // Verifica se la cella è riservata alla ricostruzione.
    public boolean isCellReservedForReconstruction(int row, int column)
    {
        if (!isInside(row, column))
        {
            return false;
        }

        return reconstructionReserved[row][column];
    }


    void reserveStadiumForReconstruction() { stadiumReservedForReconstruction = true; }

    public boolean isStadiumReservedForReconstruction() { return stadiumReservedForReconstruction; }

    // Rimuove tutte le riserve delle celle per la ricostruzione.
    public void releaseAllReconstructionReservations()
    {
        stadiumReservedForReconstruction = false;
        for (int row = 0; row < numberOfRows; row++)
        {
            for (int column = 0; column < numberOfColumns; column++)
            {
                reconstructionReserved[row][column] = false;
            }
        }
    }


    // Abilita o sospende la generazione automatica dell'erba.
    public void setGrassGenerationSuspended(boolean suspended)
    {
        grassGenerationSuspended = suspended;
    }

}
