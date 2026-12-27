package GUI;

import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

// Un piccolo disegno sopra il bagliore della cella, solo per i mezzi colpiti.
final class VehicleImpact extends Transition
{
    private final Canvas sprite = new Canvas(48, 48);
    private final StreetTraffic.Vehicle vehicle;
    private final double time;

    private VehicleImpact(StreetTraffic.Vehicle vehicle, double time)
    {
        this.vehicle = vehicle;
        this.time = time;
        sprite.setManaged(false);
        sprite.setMouseTransparent(true);
        sprite.relocate(vehicle.position.getX() - 24, vehicle.position.getY() - 24);
        setCycleDuration(Duration.millis(480));
        setInterpolator(Interpolator.LINEAR);
    }

    static void play(Pane map, StreetTraffic.Vehicle vehicle, double time)
    {
        VehicleImpact impact = new VehicleImpact(vehicle, time);
        map.getChildren().add(impact.sprite);
        impact.setOnFinished(event -> map.getChildren().remove(impact.sprite));
        impact.play();
    }

    @Override
    protected void interpolate(double t)
    {
        GraphicsContext g = sprite.getGraphicsContext2D();
        g.clearRect(0, 0, 48, 48);
        g.save();
        g.translate(24, 24);
        if (vehicle.bike) g.scale(0.8, 0.8);

        // Il mezzo sobbalza e si rimpicciolisce nel punto in cui si trovava.
        if (t < 0.6)
        {
            double u = t / 0.6;
            g.save();
            g.translate(0, -6 * Math.sin(Math.PI * u));
            g.rotate(125 * u);
            g.scale(1 - u * u, 1 - u * u);
            g.translate(-vehicle.position.getX(), -vehicle.position.getY());
            StreetSprites.draw(g, vehicle, time, 0, 0, 0);
            g.restore();
        }

        g.setGlobalAlpha(vehicle.opacity * (1 - t));
        for (int i = -1; i <= 1; i++)
        {
            double r = 2 + 5 * t;
            g.setFill(i == 0 ? Color.LIGHTSLATEGRAY : Color.DARKSLATEGRAY);
            g.fillOval(i * 7 * t - r, -t * (13 - 5 * Math.abs(i)) - r, 2 * r, 2 * r);
        }
        g.setLineWidth(1.8);
        for (int i = 0; i < 8; i++)
        {
            double angle = i * Math.PI / 4 + vehicle.id;
            double distance = (i % 2 == 0 ? 17 : 12) * (1 - (1 - t) * (1 - t));
            double x = Math.cos(angle), y = Math.sin(angle);
            double fall = 10 * t * t - 6 * t;
            g.setStroke(i % 2 == 0 ? Color.ORANGERED : Color.LIGHTYELLOW);
            g.strokeLine(x * distance, y * distance + fall, x * (distance + 3), y * (distance + 3) + fall);
        }
        g.restore();
    }
}
