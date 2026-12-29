package GUI;

import audio.SoundManager;
import java.util.function.IntConsumer;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;

// Un solo bersaglio per salto. Il morso segue lo scafo anche se la finestra cambia dimensione.
final class SeaHunt extends Canvas
{
    static final double BITE = 1.15;
    private final SeaJump jump;
    private final SoundManager sound;
    private final IntConsumer onLoss;
    private int cycle = -1;
    private HarborView.Ship ship;
    private BoatTraffic.Trip trip;
    private Canvas target;
    private Point2D point;
    private boolean caught;
    private int direction;

    SeaHunt(SoundManager sound, IntConsumer onLoss)
    {
        super(420, 300);
        this.sound = sound;
        this.onLoss = onLoss;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
        jump = new SeaJump(getGraphicsContext2D(), sound);
    }

    void reset()
    {
        if (target != null)
        {
            target.setScaleX(1);
            target.setScaleY(1);
        }
        target = null;
        ship = null;
        trip = null;
        caught = false;
        cycle = -1;
        setVisible(false);
    }

    private SoundManager.Vessel vessel()
    {
        if (ship != null)
        {
            return switch (ship.type % 6)
            {
                case 1 -> SoundManager.Vessel.YACHT;
                case 3 -> SoundManager.Vessel.SPEEDBOAT;
                case 5 -> SoundManager.Vessel.SAIL;
                default -> SoundManager.Vessel.CARGO;
            };
        }
        return switch (trip.type())
        {
            case YACHT -> SoundManager.Vessel.YACHT;
            case SAIL -> SoundManager.Vessel.SAIL;
            case SPEEDBOAT -> SoundManager.Vessel.SPEEDBOAT;
        };
    }

    boolean draw(double time, DayNightView sea, double width, double height, Bounds coast)
    {
        int current = (int) (time / SeaJump.INTERVAL);
        double elapsed = time - current * SeaJump.INTERVAL;
        if (cycle != current)
        {
            reset();
            cycle = current;
            ship = sea.harbor().passingShip(sea.seconds(), BITE);
            if (ship == null) trip = sea.boats().passingTrip();
            if (ship == null && trip == null) return false;
            target = ship == null ? sea.boats() : ship;
            point = ship == null ? sea.boats().center() : ship.center();
            direction = point.getX() < coast.getMinX() ? 1 : -1;
            if (point.getY() < coast.getMinY() || point.getX() < 190 || point.getX() > width - 190)
                direction = point.getX() < width / 2 ? -1 : 1;
            else if (point.getY() > coast.getMaxY())
                direction = point.getX() < width / 2 ? 1 : -1;
            jump.reset();
            setVisible(true);
        }
        if (target == null) return false;

        if (!caught)
        {
            point = ship == null ? sea.boats().center() : ship.center();
            boolean present = ship == null ? sea.boats().passingTrip() == trip
                    : ship.getParent() == sea.harbor() && !ship.moored;
            if (!present || elapsed > BITE + 0.55)
            {
                reset();
                cycle = current;
                return true;
            }
            double scale = Math.max(0.25, Math.min(1, (BITE - elapsed) / 0.21));
            target.setScaleX(scale);
            target.setScaleY(scale);
            if (elapsed >= BITE)
            {
                caught = ship == null ? sea.boats().devour(trip) : sea.harbor().devour(ship, sea.seconds());
                if (caught)
                {
                    sound.playBite(vessel(), (point.getX() / width - 0.5) * 1.2);
                    if (ship != null && ship.order != null) onLoss.accept(ship.order.reward());
                    target.setScaleX(1);
                    target.setScaleY(1);
                }
            }
        }

        double size = SeaJump.monsterScale(width, height);
        setScaleX(direction * size);
        setScaleY(size);
        relocate(point.getX() - 210 - 60 * direction * size, point.getY() - 150);
        jump.bite(elapsed);
        return true;
    }
}
