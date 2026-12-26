package GUI;

import Events.EventType;
import audio.SoundManager;
import controller.Controller;
import javafx.animation.AnimationTimer;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;

import java.util.Random;

// Un solo mezzo per partita, fuori dal layout. La telecamera non modifica lo zoom della mappa.
final class NewsHelicopter extends Canvas
{
    private final MapViewport viewport;
    private final SoundManager sound;
    private final Random random = new Random();
    private EventType previous;
    private EventType story;
    private Point2D location;
    private boolean vertical;
    private boolean sea;
    private boolean airborne;
    private double monsterScale;
    private double x, y, elapsed, dodge, escapeX, escapeY;
    private int facing;
    private long lastFrame;

    private final AnimationTimer timer = new AnimationTimer()
    {
        @Override public void handle(long now)
        {
            if (lastFrame != 0 && now - lastFrame < 24_000_000L) return;
            double dt = lastFrame == 0 ? 0 : (now - lastFrame) * 1e-9;
            lastFrame = now;
            fly(dt);
        }
    };

    NewsHelicopter(MapViewport viewport, SoundManager sound)
    {
        super(156, 142);
        this.viewport = viewport;
        this.sound = sound;
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    static boolean selected(EventType type, Random random)
    {
        if (type == EventType.FIRE) return random.nextInt(3) == 0;
        return type == EventType.EARTHQUAKE && random.nextBoolean();
    }

    // Un sorteggio all'inizio dell'evento, mai a ogni aggiornamento della GUI.
    void report(Controller controller, GridView grid)
    {
        EventType type = controller.getActiveEventType();
        if (previous != type)
        {
            previous = type;
            if (type == null && story == EventType.FIRE && isVisible())
            {
                // Dopo lo spegnimento si allontana senza sparire sopra le case.
                elapsed = Math.max(elapsed, 7.1);
                return;
            }
            if (isVisible()) stop();
            if (!selected(type, random)) return;
            story = type;
        }
        if (story == null || type == null) return;
        if (story == EventType.FIRE)
        {
            Point2D fire = grid.fireLocation();
            if (fire != null) location = fire;
        }
        else
        {
            vertical = "vertical".equals(controller.getActiveEarthquakeDirection());
            int count = vertical ? controller.getNumberOfColumns() : controller.getNumberOfRows();
            double line = (controller.getActiveEarthquakeLineIndex() + 0.5) / count;
            location = vertical ? new Point2D(line, 0.5) : new Point2D(0.5, line);
        }
        if (location != null && !isVisible()) launch();
    }

    void follow(Point2D center, boolean jumping, double scale)
    {
        if (center == null) return;
        sea = true;
        location = center;
        airborne = jumping;
        monsterScale = scale;
        if (!isVisible()) launch();
    }

    private void launch()
    {
        elapsed = 0;
        lastFrame = 0;
        dodge = 0;
        setOpacity(0);
        setVisible(true);
        timer.start();
    }

    void stop()
    {
        timer.stop();
        setVisible(false);
        location = null;
        story = null;
        sea = false;
        airborne = false;
        sound.setNewsRotor(0);
    }

    static boolean tooClose(double distance, double size, double monsterScale, boolean airborne)
    {
        return airborne && distance < 45 * size + 96 * monsterScale;
    }

    void fly(double dt)
    {
        if (location == null || getScene() == null) return;
        double width = getScene().getWidth(), height = getScene().getHeight();
        if (width < 1 || height < 1) return;
        double size = Math.min(1.15, Math.min(width / 1280, height / 790));
        double duration = story == EventType.EARTHQUAKE ? GridView.EARTHQUAKE_SECONDS : 8;
        elapsed += dt;
        if (!sea && elapsed >= duration)
        {
            stop();
            return;
        }
        double focusX, focusY, goalX, goalY;
        if (sea)
        {
            var point = getParent().sceneToLocal(location);
            focusX = point.getX();
            focusY = point.getY();
            double side = focusX < width / 2 ? 1 : -1;
            goalX = focusX + side * size * (116 + 38 * Math.sin(elapsed * 1.8));
            goalY = focusY - size * (78 + 38 * Math.cos(elapsed * 1.8));
        }
        else
        {
            var grid = viewport.fullIsland(getParent());
            focusX = grid.getMinX() + location.getX() * grid.getWidth();
            focusY = grid.getMinY() + location.getY() * grid.getHeight();
            if (story == EventType.EARTHQUAKE)
            {
                double scan = 0.43 * Math.cos(Math.PI * elapsed / duration);
                if (vertical) focusY -= grid.getHeight() * scan;
                else focusX -= grid.getWidth() * scan;
                goalX = focusX + (vertical ? 65 : 0) * size;
                goalY = focusY - (vertical ? 0 : 68) * size;
            }
            else
            {
                goalX = focusX + 108 * size * Math.cos(1.6 * elapsed);
                goalY = focusY - 38 * size + 56 * size * Math.sin(1.6 * elapsed);
            }
        }
        double margin = 57 * size;
        goalX = Math.max(margin, Math.min(width - margin, goalX));
        goalY = Math.max(margin, Math.min(height - margin, goalY));
        if (elapsed == 0)
        {
            facing = goalX < width / 2 ? 1 : -1;
            x = facing == 1 ? -margin : width + margin;
            y = goalY;
        }

        // Una sola cabrata per passaggio ravvicinato, con rientro graduale in traiettoria.
        dodge = Math.max(0, dodge - dt);
        if (sea && dodge == 0 && tooClose(Math.hypot(x - focusX, y - focusY), size, monsterScale, airborne))
        {
            dodge = 1.55;
            escapeX = x < margin * 4 ? 1 : x > width - margin * 4 ? -1 : Math.copySign(1, x - focusX);
            escapeY = y < margin * 3 ? 1 : -1;
        }
        double bank = 0;
        if (dodge > 1.14)
        {
            bank = Math.sin((1.55 - dodge) * Math.PI / 0.41);
            goalX = x + escapeX * 180 * size;
            goalY = y + escapeY * 145 * size;
        }
        double fade = sea ? 1 : Math.min(1, (duration - elapsed) / 0.9);
        if (fade < 1)
        {
            goalX = x < width / 2 ? -margin : width + margin;
            goalY = Math.max(margin, y - 90 * size);
        }
        double dx = goalX - x, dy = goalY - y;
        double speed = size * (sea ? 740 : 590);
        double move = Math.min(1 - Math.exp(-(4 + 8 * bank) * dt), speed * dt / Math.max(1, Math.hypot(dx, dy)));
        x = Math.max(-margin, Math.min(width + margin, x + dx * move));
        y = Math.max(margin, Math.min(height - margin, y + dy * move));
        if (Math.abs(dx) > 62 * size) facing = dx > 0 ? 1 : -1;
        else if (Math.abs(dx) < 28 * size && Math.abs(focusX - x) > 45 * size)
            facing = focusX > x ? 1 : -1;
        double pitch = Math.max(-10, Math.min(10, dy * 0.08)) + bank * escapeY * 27;
        double alpha = Math.min(fade, Math.min(1, elapsed * 3));
        setOpacity(alpha);
        setScaleX(size);
        setScaleY(size);
        relocate(x - 78, y - 61 + size * Math.sin(elapsed * 4) * 2);
        NewsArt.draw(getGraphicsContext2D(), elapsed, facing, pitch, focusX - x, focusY - y);
        double proximity = Math.max(0, 1 - Math.hypot(focusX - x, focusY - y) / (530 * size));
        sound.setNewsRotor(alpha * (0.25 + 0.75 * proximity));
    }
}
