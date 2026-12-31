package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import audio.SoundManager;
import controller.Controller;
import controller.Controller.CellState;
import javafx.scene.canvas.GraphicsContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Le gru continuano a lavorare tra due tick,
// senza rileggere il controller mentre il thread della simulazione è occupato.
final class RebuildSite
{
    // Rete temporaneamente nascosta. Le celle riservate servono ancora per orientare le gru.
    private static final boolean SHOW_FENCE = false;
    private static final double STEP = GridView.CELL_SIZE + 1;
    private static final double LIFT_SECONDS = 2.8;
    private static final double SETUP_SECONDS = 2.2;
    private static final double TRIP_SECONDS = 2.55;
    private record Edge(Cell cell, Direction side) { }
    private record Lift(Cell cell, CellState building, double start) { }
    private record Truck(Cell lot, List<Cell> road, Direction direction, double start) { }

    // Un'unica casella indica la piazzola laterale. Il percorso normale
    // del camion riserva invece almeno due caselle di strada libera.
    private Set<Cell> reservations(Truck truck)
    {
        return truck.road.size() == 1 ? traffic.curbs : traffic.deliveries;
    }

    private final StreetTraffic traffic;
    private final List<Edge> fence = new ArrayList<>();
    private final Set<Cell> area = new HashSet<>();
    private final List<Cell> cranes = new ArrayList<>();
    private final List<Lift> lifts = new ArrayList<>();
    private final List<Truck> trucks = new ArrayList<>();
    private List<Cell> waiting = List.of();
    private double setupStart = Double.NEGATIVE_INFINITY;
    private boolean horizontal;
    private double nextDelivery;
    private double lastFrame = Double.NEGATIVE_INFINITY;
    private int destination;

    RebuildSite(StreetTraffic traffic) { this.traffic = traffic; }

    boolean active() { return !waiting.isEmpty() || !lifts.isEmpty(); }

    void clear()
    {
        waiting = List.of();
        fence.clear();
        area.clear();
        cranes.clear();
        lifts.clear();
        for (Truck truck : trucks) reservations(truck).removeAll(truck.road);
        trucks.clear();
        lastFrame = Double.NEGATIVE_INFINITY;
        setupStart = Double.NEGATIVE_INFINITY;
        nextDelivery = 0;
        destination = 0;
    }

    // Solo dopo un'onda appena vista. Caricando un salvataggio il cantiere è già allestito.
    void afterWave(double now, boolean horizontal)
    {
        // Una seconda onda può aggiungere lotti senza smontare il cantiere esistente.
        if (active()) return;
        this.horizontal = horizontal;
        setupStart = now + 1.25;
        nextDelivery = setupStart + 0.65;
    }

    // Anima tutti i lotti usciti dalla coda. Un semplice refresh non replica le pose.
    void sync(Controller game, CellState[][] states, double now)
    {
        var pending = game.reconstructionLots();
        if (pending.isEmpty() && !active()) return;
        var next = pending.stream().map(p -> new Cell(p.row(), p.column())).toList();
        lifts.removeIf(lift -> {
            var state = states[lift.cell.row()][lift.cell.column()];
            return state.type() != lift.building.type() || state.onFire();
        });
        if (!waiting.isEmpty() && game.wasTsunamiReconstructionRestoredThisTick())
        {
            // Le gru dello stesso turno partono sfalsate. Turni ravvicinati lavorano in parallelo.
            double start = Math.max(now, setupStart + SETUP_SECONDS);
            Set<Cell> pendingLots = new HashSet<>(next);
            for (Cell lot : waiting)
            {
                if (pendingLots.contains(lot)) continue;
                CellState state = states[lot.row()][lot.column()];
                if (state.empty() || state.onFire()) continue;
                cranes.remove(lot);
                lifts.add(new Lift(lot, state, start));
                if (start == now) dispatch(lot, now);
                start += 0.24;
            }
            lifts.sort(java.util.Comparator.comparingDouble(Lift::start));
        }
        waiting = next;
        if (!active()) { clear(); return; }
        // L'ultima posa mantiene il recinto anche dopo il rilascio delle celle nel modello.
        if (waiting.isEmpty()) return;
        area.clear();
        for (int r = 0; r < states.length; r++)
        {
            for (int c = 0; c < states[r].length; c++)
            {
                if (!game.isReconstructionArea(r, c)) continue;
                area.add(new Cell(r, c));
            }
        }
        fence.clear();
        if (SHOW_FENCE)
        {
            for (Cell cell : area)
                for (Direction side : Direction.values())
                    if (!area.contains(cell.next(side))) fence.add(new Edge(cell, side));
        }

        // Distribuisce le gru su tutta la fascia. A parità di spazio preferisce la seconda
        // fila, così il braccio ha spazio per muoversi lontano dal bordo della mappa.
        cranes.clear();
        while (cranes.size() < 4)
        {
            Cell best = null;
            int bestScore = -1;
            for (Cell lot : waiting)
            {
                int gap = 100;
                for (Cell crane : cranes) gap = Math.min(gap, distance(crane, lot));
                if (gap < 6) continue;
                int score = Math.min(12, gap);
                if (lot.row() > 0 && lot.row() < states.length - 1) score += 3;
                if (lot.column() > 0 && lot.column() < states[0].length - 1) score += 2;
                if (score > bestScore)
                {
                    best = lot;
                    bestScore = score;
                }
            }
            if (best == null) break;
            cranes.add(best);
        }
    }

    // Il montante resta all'interno del recinto anche sulla costa sinistra e destra.
    private int mastSide(Cell lot)
    {
        if (!area.contains(lot.next(Direction.WEST))) return 1;
        return -1;
    }

    private static int distance(Cell a, Cell b)
    {
        return Math.abs(a.row() - b.row()) + Math.abs(a.column() - b.column());
    }

    void advance(double now)
    {
        if (!active()) return;
        lifts.removeIf(lift -> now - lift.start >= LIFT_SECONDS);
        if (!active()) { clear(); return; }
        trucks.removeIf(truck -> {
            if (now - truck.start < TRIP_SECONDS && reservations(truck).containsAll(truck.road)) return false;
            reservations(truck).removeAll(truck.road);
            return true;
        });
        if (now >= nextDelivery)
        {
            if (!waiting.isEmpty()) dispatch(waiting.get(destination++ % waiting.size()), now);
            else if (now < lifts.get(0).start) dispatch(lifts.get(0).cell, now);
        }
    }

    // Cerca un rettilineo che termini accanto ai lavori. Se manca, il dumper lavora sul lotto.
    private void dispatch(Cell lot, double now)
    {
        nextDelivery = now + 3.8;
        if (trucks.size() >= 2 || trucks.stream().anyMatch(t -> t.lot.equals(lot))) return;
        for (Direction side : Direction.values())
        {
            Cell stop = lot.next(side);
            if (!traffic.canPullIn(stop, side)) continue;
            Direction heading = Direction.values()[(side.ordinal() + 1) % 4];
            traffic.curbs.add(stop);
            trucks.add(new Truck(lot, List.of(stop), heading, now));
            return;
        }
        List<Cell> road = List.of();
        Direction heading = Direction.EAST;
        int best = 0;
        for (int dy = -3; dy <= 3; dy++)
        {
            for (int dx = -3; dx <= 3; dx++)
            {
                Cell stop = new Cell(lot.row() + dy, lot.column() + dx);
                int distance = distance(lot, stop);
                if (distance > 3 || !traffic.availableForTruck(stop)) continue;
                for (Direction from : Direction.values())
                {
                    List<Cell> path = new ArrayList<>();
                    path.add(stop);
                    Cell cell = stop.next(from);
                    while (path.size() < 4 && traffic.availableForTruck(cell))
                    {
                        path.add(cell);
                        cell = cell.next(from);
                    }
                    int score = 5 * (4 - distance) + path.size();
                    if (path.size() < 2 || score <= best) continue;
                    road = path;
                    best = score;
                    heading = from.opposite();
                }
            }
        }
        traffic.deliveries.addAll(road);
        trucks.add(new Truck(lot, road, heading, now));
    }

    private static double x(Cell cell) { return cell.column() * STEP + 15; }
    private static double y(Cell cell) { return cell.row() * STEP + 15; }

    // Gli effetti partono quando il disegno raggiunge la fase prevista, una volta sola.
    // Se la mappa è rimasta nascosta, scarta i suoni ormai fuori tempo.
    private boolean due(double cue, double now)
    {
        return lastFrame < cue && cue <= now && now - cue < 0.25;
    }

    void playSounds(SoundManager audio, double now, double width)
    {
        if (!active() || width <= 0) return;
        for (Truck truck : trucks)
            if (due(truck.start + 0.03, now))
                audio.playWorkTruck((x(truck.lot) / width - 0.5) * 1.1);
        for (Lift lift : lifts)
        {
            double balance = (x(lift.cell) / width - 0.5) * 1.1;
            if (due(lift.start + 2.12, now))
            {
                // Se due gru posano nello stesso fotogramma, evita di sommare i volumi.
                audio.playBuildingLanding(balance);
                break;
            }
        }
        lastFrame = now;
    }

    // La squadra procede da un'estremità all'altra lungo la costa colpita.
    private double progress(Cell cell, double elapsed, double span)
    {
        if (elapsed >= SETUP_SECONDS) return 1;
        double along = horizontal ? x(cell) : y(cell);
        return Math.max(0, Math.min(1, (elapsed - along / span * 1.35) / 0.35));
    }

    void draw(GraphicsContext g, double now, double night)
    {
        g.save();
        double fade = 1;
        if (waiting.isEmpty())
            fade = Math.min(1, (LIFT_SECONDS - now + lifts.get(lifts.size() - 1).start) * 3);
        double light = fade * (1 - 0.32 * night);
        double elapsed = now - setupStart;
        double span = horizontal ? g.getCanvas().getWidth() : g.getCanvas().getHeight();

        // Un tick può aver già ripristinato l'edificio nel modello. Mantieni il terreno
        // libero sullo schermo fino all'arrivo della squadra e alla posa della gru.
        for (Lift lift : lifts)
        {
            if (now - lift.start >= 2.12) continue;
            double level = progress(lift.cell, elapsed - 0.25, span);
            if (level < 1)
            {
                g.setGlobalAlpha(1);
                g.setFill(CityTiles.LAND);
                g.fillRect(x(lift.cell) - 15, y(lift.cell) - 15, 30, 30);
            }
            if (level > 0)
            {
                g.setGlobalAlpha(light * level);
                RebuildArt.foundation(g, x(lift.cell), y(lift.cell));
            }
        }
        if (elapsed < 0)
        {
            g.restore();
            return;
        }
        for (Cell lot : waiting)
        {
            double level = progress(lot, elapsed - 0.25, span);
            if (level <= 0) continue;
            g.setGlobalAlpha(light * level);
            RebuildArt.foundation(g, x(lot), y(lot));
        }
        for (Edge edge : fence)
        {
            double level = progress(edge.cell, elapsed, span);
            if (level <= 0) continue;
            g.setGlobalAlpha(light * level);
            RebuildArt.fence(g, x(edge.cell), y(edge.cell), edge.side);
        }
        g.setGlobalAlpha(light);
        for (Lift lift : lifts)
        {
            double age = now - lift.start;
            if (age >= 0) RebuildArt.place(g, x(lift.cell), y(lift.cell), age, lift.building, mastSide(lift.cell));
            else if (age > -0.5) raiseCrane(g, lift.cell, now, light, 1 + age * 2);
        }
        for (Cell lot : cranes)
        {
            if (awayFromLifts(lot))
                raiseCrane(g, lot, now, light, progress(lot, elapsed - 0.5, span));
        }
        g.setGlobalAlpha(fade);
        for (Truck truck : trucks) drive(g, truck, now - truck.start);
        g.restore();
    }

    private void raiseCrane(GraphicsContext g, Cell cell, double now, double light, double level)
    {
        if (level <= 0) return;
        g.save();
        g.setGlobalAlpha(light * level);
        double base = y(cell) + 10;
        g.translate(0, base * (1 - level));
        g.scale(1, level);
        RebuildArt.idle(g, x(cell), y(cell), now, mastSide(cell));
        g.restore();
    }

    private boolean awayFromLifts(Cell lot)
    {
        for (Lift lift : lifts) if (distance(lift.cell, lot) < 2) return false;
        return true;
    }

    private record Pose(double x, double y, double angle, double scale, double opacity) { }

    // Disegno e collisione usano lo stesso percorso, anche in retromarcia sul lotto.
    private Pose pose(Truck truck, double age)
    {
        double approach = Math.min(1, age / 0.96);
        double depart = Math.max(0, (age - 1.62) / (TRIP_SECONDS - 1.62));
        double remaining = (1 - approach) * (1 - approach) + depart * depart;
        double opacity = Math.min(1, Math.min(age, TRIP_SECONDS - age) * 6);
        if (truck.road.isEmpty())
            return new Pose(x(truck.lot) + 6 - remaining * 12, y(truck.lot) + 8, 0, 0.78, opacity);
        Cell stop = truck.road.get(0);
        Direction d = truck.direction;
        if (truck.road.size() == 1)
            return new Pose(x(stop) - d.dx * remaining * 6 - d.dy * 12.5,
                    y(stop) - d.dy * remaining * 6 + d.dx * 12.5, 90 * d.ordinal(), 0.66, opacity);
        double distance = remaining * (truck.road.size() - 1) * STEP;
        return new Pose(x(stop) - d.dx * distance - d.dy * 5, y(stop) - d.dy * distance + d.dx * 5,
                90 * d.ordinal(), 1, opacity);
    }

    void sweep(TsunamiWave wave, double now)
    {
        if (trucks.isEmpty()) return;
        trucks.removeIf(truck -> {
            double age = now - truck.start;
            Pose p = pose(truck, age);
            if (p.opacity <= 0 || !wave.touches(p.x, p.y, p.angle, 11 * p.scale, 5 * p.scale)) return false;
            wave.carry(p.x, p.y, p.angle, p.opacity, g -> {
                g.scale(p.scale, p.scale);
                RebuildArt.truck(g, 0, age);
            });
            reservations(truck).removeAll(truck.road);
            return true;
        });
    }

    private void drive(GraphicsContext g, Truck truck, double age)
    {
        Pose p = pose(truck, age);
        double tip = Math.sin(Math.PI * Math.max(0, Math.min(1, (age - 0.96) / 0.66)));
        g.save();
        g.setGlobalAlpha(g.getGlobalAlpha() * p.opacity);
        g.translate(p.x, p.y);
        g.rotate(p.angle);
        g.scale(p.scale, p.scale);
        RebuildArt.truck(g, tip, age);
        g.restore();
    }
}
