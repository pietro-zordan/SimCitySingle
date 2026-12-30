package GUI;

import controller.Controller;
import model.EnergyManager.Position;
import model.Traffic;

import java.util.ArrayList;
import java.util.List;

// Una sola autopompa per caserma, anche se il fuoco si propaga per più turni.
final class FireEngine
{
    final Position station;
    final double departure;
    List<Position> path;
    Position target;
    boolean spraying;
    boolean returning;
    private double start;
    private double duration;
    private double offset;
    private double[] arrival;

    FireEngine(List<Position> route, double time)
    {
        this(route, time, null);
    }

    FireEngine(List<Position> route, double time, Controller controller)
    {
        station = route.get(0);
        departure = time;
        // L'ultima cella è l'edificio. Il mezzo si ferma sulla strada precedente.
        travel(route.subList(0, route.size() - 1), 0, time, controller);
        target = route.get(route.size() - 1);
        spraying = true;
    }

    private void travel(List<Position> path, double offset, double time, Controller controller)
    {
        this.path = path;
        this.offset = offset;
        start = time;
        double length = path.size() - 1 - offset;
        duration = length > 0 ? Math.min(9, 0.65 + 0.28 * length) : 0;
        arrival = null;
        if (controller == null || length <= 0) return;

        // Il ritardo è locale. Calcoliamo i tempi al passaggio fra le celle solo alla partenza.
        double perCell = duration / length;
        arrival = new double[path.size()];
        for (int i = 1; i < path.size(); i++)
        {
            Position p = path.get(i);
            var road = controller.getCellState(p.row(), p.column());
            double factor = 1;
            if (road.roadKind() != null)
                factor = 2 - Traffic.level(road.traffic(), road.roadKind().capacity).speed;
            double remaining = i == 1 ? 1 - offset : 1;
            arrival[i] = arrival[i - 1] + remaining * perCell * factor;
        }
        duration = arrival[arrival.length - 1];
    }

    double parked(double time) { return time - start - duration; }

    double distance(double time)
    {
        if (parked(time) >= 0) return path.size() - 1;
        double t = Math.max(0, (time - start) / duration);
        // Partenza e arresto dolci, velocità di crociera costante a parità di traffico.
        double progress = t;
        if (t < 0.15) progress = t * t / 0.3;
        else if (t > 0.85) progress = 0.85 - (1 - t) * (1 - t) / 0.3;
        else progress = t - 0.075;
        progress /= 0.85;
        if (arrival == null) return offset + (path.size() - 1 - offset) * progress;
        double elapsed = progress * duration;
        int i = 1;
        while (i < arrival.length - 1 && elapsed > arrival[i]) i++;
        double fraction = (elapsed - arrival[i - 1]) / (arrival[i] - arrival[i - 1]);
        if (i == 1) return offset + (1 - offset) * fraction;
        return i - 1 + fraction;
    }

    // In assenza di fiamme visibili può esserci ancora una propagazione in attesa del tick.
    void update(Controller controller, List<Position> route, boolean fireActive, double time)
    {
        if (route == null)
        {
            spraying = false;
            if (fireActive || returning) return;
            returning = true;
            moveTo(controller, station, time);
            return;
        }

        Position building = route.get(route.size() - 1);
        Position stop = route.get(route.size() - 2);
        if (spraying && building.equals(target) && stop.equals(path.get(path.size() - 1))) return;
        returning = false;
        target = building;
        spraying = true;
        moveTo(controller, stop, time);
    }

    // Se il tick cambia in corsa, conserva la frazione di strada già percorsa.
    private void moveTo(Controller controller, Position destination, double time)
    {
        double distance = distance(time);
        int index = (int) Math.ceil(distance);
        Position from = path.get(index);
        var next = new ArrayList<>(controller.fireEnginePath(from, destination));
        if (next.isEmpty() && !returning)
        {
            // Due strade possono comunicare solo attraverso il piazzale della caserma.
            next.addAll(controller.fireEnginePath(from, station));
            var exit = controller.fireEnginePath(station, destination);
            if (!next.isEmpty() && !exit.isEmpty()) next.addAll(exit.subList(1, exit.size()));
        }
        if (next.isEmpty())
        {
            // Se una demolizione ha isolato il mezzo, resta fermo finché dura l'incendio.
            travel(List.of(from), 0, time, controller);
            spraying = false;
            return;
        }

        double fraction = distance - Math.floor(distance);
        if (fraction > 0)
        {
            Position before = path.get(index - 1);
            if (next.size() > 1 && next.get(1).equals(before)) fraction = 1 - fraction;
            else next.add(0, before);
        }
        travel(next, fraction, time, controller);
    }
}
