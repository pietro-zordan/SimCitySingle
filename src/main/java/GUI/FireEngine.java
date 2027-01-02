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
    private double lastTime;
    private double elapsed;
    private Controller controller;
    private StreetTraffic traffic;
    private double[] referenceDelay;
    private double duration;
    private double offset;
    private double[] arrival;
    private double[] crossing;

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
        lastTime = time;
        elapsed = 0;
        this.controller = controller;
        double length = path.size() - 1 - offset;
        duration = length > 0 ? Math.min(9, 0.65 + 0.28 * length) : 0;
        arrival = null;
        if (length <= 0) return;

        // Profilo iniziale per l'accelerazione e la frenata. Durante il viaggio
        // avanza più o meno rapidamente in base al traffico del tratto corrente.
        referenceDelay = new double[path.size()];
        double perCell = duration / length;
        arrival = new double[path.size()];
        for (int i = 1; i < path.size(); i++)
        {
            referenceDelay[i] = delay(i);
            double remaining = i == 1 ? 1 - offset : 1;
            arrival[i] = arrival[i - 1] + remaining * perCell * referenceDelay[i];
        }
        duration = arrival[arrival.length - 1];
        // Istante in cui il profilo di accelerazione raggiunge il confine
        // di ciascun tratto. L'ultimo è anche l'istante di arrivo.
        crossing = new double[path.size()];
        for (int i = 1; i < path.size(); i++)
        {
            double progress = arrival[i] / duration * 0.85;
            double t = progress + 0.075;
            if (progress < 0.075) t = Math.sqrt(0.3 * progress);
            else if (progress > 0.775) t = 1 - Math.sqrt(0.3 * (0.85 - progress));
            crossing[i] = t * duration;
        }
    }

    void watchTraffic(StreetTraffic traffic) { this.traffic = traffic; }

    private double delay(int i)
    {
        if (controller != null && !controller.trafficEnabled()) return 1;
        Position to = path.get(i);
        Position next = i + 1 < path.size() ? path.get(i + 1) : to;
        int dr = next.row() - to.row(), dc = next.column() - to.column();
        if (traffic != null) return traffic.fireDelay(to, dr, dc);
        if (controller == null) return 1;
        var road = controller.getCellState(to.row(), to.column());
        if (road.roadKind() == null) return 1;
        return 2 - Traffic.level(road.trafficToward(dr, dc), road.roadKind().capacity).speed;
    }

    // Aggiorna solo il tempo ancora da percorrere. Più letture nello stesso
    // fotogramma non spostano il camion e un cambio di carico non lo fa saltare.
    private void advance(double time)
    {
        double remaining = time - lastTime;
        if (remaining <= 0) return;
        lastTime = time;
        while (remaining > 0 && elapsed < duration)
        {
            double distance = position();
            int i = Math.min((int) distance + 1, path.size() - 1);
            if (i < path.size() - 1 && elapsed >= crossing[i]) i++;
            double rate = referenceDelay[i] / delay(i);
            if (traffic != null && (controller == null || controller.trafficEnabled()))
                rate *= traffic.firePace(path, i, distance - (i - 1));
            double dt = Math.min(remaining, 0.04);
            // Il tempo residuo del fotogramma usa il traffico del nuovo tratto.
            if (dt * rate >= crossing[i] - elapsed)
            {
                remaining -= (crossing[i] - elapsed) / rate;
                elapsed = crossing[i];
                continue;
            }
            elapsed += dt * rate;
            remaining -= dt;
        }
        elapsed += remaining;
    }

    double parked(double time)
    {
        advance(time);
        return elapsed - duration;
    }

    double distance(double time)
    {
        advance(time);
        return position();
    }

    private double position()
    {
        if (elapsed >= duration) return path.size() - 1;
        double t = elapsed / duration;
        // Partenza e arresto dolci, velocità di crociera costante a parità di traffico.
        double progress = t;
        if (t < 0.15) progress = t * t / 0.3;
        else if (t > 0.85) progress = 0.85 - (1 - t) * (1 - t) / 0.3;
        else progress = t - 0.075;
        progress /= 0.85;
        double referenceTime = progress * duration;
        int i = 1;
        while (i < arrival.length - 1 && referenceTime > arrival[i]) i++;
        double fraction = (referenceTime - arrival[i - 1]) / (arrival[i] - arrival[i - 1]);
        if (i == 1) return offset + (1 - offset) * fraction;
        return i - 1 + fraction;
    }

    // In assenza di fiamme visibili può esserci ancora una propagazione in attesa del tick.
    void update(Controller controller, List<Position> route, boolean fireActive, double time)
    {
        advance(time);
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
