package GUI;

import audio.SoundManager;
import java.util.function.IntConsumer;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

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
    private double lights;
    private static final double LIFT = 0.78;
    private static final Color INK = Color.web("#123348");
    private static final Color[] CARGO = {Color.web("#ff6542"), Color.web("#ffc13d"), Color.web("#37ced5")};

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
        if (target != null) target.setOpacity(1);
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
            // Da qui lo scafo viene disegnato fra la lingua e i denti, senza la scia.
            if (elapsed >= LIFT)
            {
                target.setOpacity(0);
                if (sea.getLighting() != null) lights = sea.getLighting().lights();
            }
            if (elapsed >= BITE)
            {
                caught = ship == null ? sea.boats().devour(trip) : sea.harbor().devour(ship, sea.seconds());
                target.setOpacity(1);
                if (!caught)
                {
                    reset();
                    cycle = current;
                    return true;
                }
                sound.playBite(vessel(), (point.getX() / width - 0.5) * 1.2);
                if (ship != null && ship.order != null) onLoss.accept(ship.order.reward());
            }
        }

        double size = SeaJump.monsterScale(width, height);
        setScaleX(direction * size);
        setScaleY(size);
        relocate(point.getX() - 210 - 60 * direction * size, point.getY() - 150);
        jump.bite(elapsed, this);
        return true;
    }

    static double ease(double u)
    {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    // Il punto di partenza è nel mare. Quello di arrivo segue la rotazione della testa.
    void drawHull(GraphicsContext g, double age)
    {
        if (age < LIFT - BITE || age > 0.18) return;
        double lift = ease((age + BITE - LIFT) / (BITE - LIFT));
        double gulp = ease((age + 0.025) / 0.205);
        Point2D throat = g.getTransform().transform(191 - 39 * gulp, 80);
        double size = Math.abs(getScaleY());
        if (size <= 0) return;
        double x = 270 + (throat.getX() - 270) * lift;
        double y = 150 + (throat.getY() - 150) * lift - 14 * Math.sin(Math.PI * lift);
        double angle = target.getRotate();
        if (trip != null && trip.vertical()) angle = trip.direction() * 90;
        angle = Math.IEEEremainder(angle, 360);
        double unit = ship != null ? target.getWidth() / 94
                : (trip.vertical() ? target.getHeight() : target.getWidth()) / 112;
        double scale = unit / size;
        // Ruota lo scafo di taglio verso la gola. La mascella lo nasconde al morso.
        g.save();
        g.setTransform(1, 0, 0, 1, x, y);
        g.rotate(direction * angle * (1 - lift) + 32 * Math.sin(Math.PI * lift) - 16 * lift + 35 * gulp);
        double facing = trip != null && !trip.vertical() ? trip.direction() : 1;
        g.scale(direction * facing * scale * (1 - 0.65 * gulp), scale * (1 - 0.87 * gulp));
        g.setGlobalAlpha(1 - gulp * gulp);
        if (ship != null) HarborView.hull(g, ship.type, lights);
        else if (trip.vertical()) BoatTraffic.deck(g, trip.type(), lights);
        else
        {
            g.translate(0, (trip.type() == BoatTraffic.Type.SAIL ? 19 : 10) * lift);
            if (trip.type() == BoatTraffic.Type.SAIL) BoatTraffic.sail(g, age, lights);
            else BoatTraffic.hull(g, trip.type(), lights);
        }
        g.restore();
    }

    // Spruzzi e frammenti ricadono in mare con velocità diverse per ogni scafo.
    void spray(GraphicsContext g, double age)
    {
        if (!caught || age < 0 || age > 0.68) return;
        boolean cargo = vessel() == SoundManager.Vessel.CARGO;
        boolean wood = vessel() == SoundManager.Vessel.SAIL;
        for (int i = 0; i < (cargo ? 22 : 15); i++)
        {
            double u = age / (0.44 + 0.21 * Math.sin(2.4 * i));
            if (u >= 1) continue;
            double x = 8 + u * (24 + 70 * Math.cos(i * 2.4));
            double y = 21 * u - 4 * u * (1 - u) * (26 + 18 * Math.sin(i * 4.7));
            g.save();
            g.translate(x, y);
            g.rotate(i * 65 + 430 * u);
            g.setGlobalAlpha(1 - u*u);
            if (i % 5 == 0 && (cargo || wood))
            {
                double h = cargo ? 5 : 2;
                g.setFill(INK);
                g.fillRoundRect(-5, -h/2-1, 10, h+2, 2, 2);
                g.setFill(cargo ? CARGO[i%3] : Color.BURLYWOOD);
                g.fillRect(-4, -h/2, 8, h);
                g.setFill(Color.WHITE);
                g.fillRect(-3, -h/2, 5, 0.8);
            }
            else
            {
                g.setFill(i % 3 == 0 ? Color.AQUA : Color.WHITE);
                g.fillOval(-1.6, -3, 3.2, 6);
            }
            g.restore();
        }
    }
}
