package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// Due solchi per auto. Il manto torna intatto in pochi secondi, indipendentemente dai tick.
final class SnowTracks
{
    private static final Color ASPHALT = Color.web("#223e54");
    private static final double LIFETIME = 4.5;
    private record Axle(double x, double y, double dx, double dy, double time, StreetTraffic.Cell cell) { }
    private record Track(Axle start, Axle end) { }
    private final Map<StreetTraffic.Vehicle, Axle> previous = new IdentityHashMap<>();
    private final ArrayDeque<Track> tracks = new ArrayDeque<>();

    void clear()
    {
        previous.clear();
        tracks.clear();
    }

    void erase(StreetTraffic.Cell cell)
    {
        if (previous.isEmpty() && tracks.isEmpty()) return;
        previous.values().removeIf(axle -> cell.equals(axle.cell));
        tracks.removeIf(track -> cell.equals(track.start.cell) || cell.equals(track.end.cell));
    }

    boolean update(double time, double cover, List<StreetTraffic.Vehicle> cars, PoliceChase chase)
    {
        if (cover <= 0.05)
        {
            if (!tracks.isEmpty() || !previous.isEmpty()) clear();
            return false;
        }
        while (!tracks.isEmpty() && time - tracks.peek().end.time >= LIFETIME) tracks.remove();
        previous.values().removeIf(axle -> time - axle.time > 0.5);
        for (var car : cars) recordAxle(car, time);
        if (chase != null)
        {
            recordAxle(chase.driver, time);
            recordAxle(chase.patrol, time);
        }
        return !tracks.isEmpty();
    }

    // Misura la distanza, così una coda al semaforo non deposita centinaia di segmenti.
    private void recordAxle(StreetTraffic.Vehicle car, double time)
    {
        if (car.bike || car.opacity < 0.5 || car.beyond != 0) return;
        var point = car.position;
        var last = previous.get(car);
        double distance = last == null ? 0 : point.distance(last.x, last.y);
        if (last != null && distance < 2.5) return;
        var forward = car.lane.tangent(car.progress).normalize();
        double width = car.kind == StreetTraffic.Kind.BUS ? 3.3 : 2.6;
        var axle = new Axle(point.getX(), point.getY(), -forward.getY() * width,
                forward.getX() * width, time, car.lane.cell);
        previous.put(car, axle);
        if (last != null && distance <= 10) tracks.add(new Track(last, axle));
    }

    void draw(GraphicsContext g, double time, double cover)
    {
        g.save();
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineWidth(1.55);
        g.setStroke(ASPHALT);
        // I segmenti sono in ordine cronologico. Raggruppa quelli con la stessa trasparenza.
        int shade = 0;
        g.beginPath();
        for (Track track : tracks)
        {
            var a = track.start;
            var b = track.end;
            int level = (int) Math.ceil(12 * (1 - (time - b.time) / LIFETIME));
            if (level != shade)
            {
                if (shade != 0) g.stroke();
                g.beginPath();
                shade = level;
                g.setGlobalAlpha(cover * 0.72 * shade / 12);
            }
            g.moveTo(a.x + a.dx, a.y + a.dy);
            g.lineTo(b.x + b.dx, b.y + b.dy);
            g.moveTo(a.x - a.dx, a.y - a.dy);
            g.lineTo(b.x - b.dx, b.y - b.dy);
        }
        g.stroke();
        g.restore();
    }
}
