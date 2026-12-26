package GUI;

import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.util.Duration;

// Un piccolo Canvas temporaneo sul mare. Rimane visibile anche se il porto è già scomparso.
final class ShipImpact extends Transition
{
    private static final Color FOAM = Color.web("#e4ffff");
    private static final Color WATER = Color.web("#119bd8");
    private static final Color SMOKE = Color.web("#435269");
    private final Canvas canvas = new Canvas(112, 112);
    private final int type;
    private final double heading;
    private final boolean tsunami;
    private final double waveAngle;

    private ShipImpact(HarborView.Ship ship, String wave)
    {
        type = ship.type;
        heading = ship.getRotate();
        tsunami = wave != null;
        waveAngle = switch (tsunami ? wave : "")
        {
            case "DOWN" -> 180;
            case "LEFT" -> -90;
            case "RIGHT" -> 90;
            default -> 0;
        };
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.setScaleX(ship.getWidth() / 94);
        canvas.setScaleY(canvas.getScaleX());
        canvas.relocate(ship.center().getX() - 56, ship.center().getY() - 56);
        setCycleDuration(Duration.millis(tsunami ? 980 : 650));
        setInterpolator(Interpolator.LINEAR);
    }

    static void play(HarborView harbor, HarborView.Ship ship, String wave)
    {
        var impact = new ShipImpact(ship, wave);
        harbor.getChildren().add(impact.canvas);
        impact.setOnFinished(event -> harbor.getChildren().remove(impact.canvas));
        impact.play();
    }

    @Override
    protected void interpolate(double t)
    {
        var g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, 112, 112);
        g.save();
        g.translate(56, 56);
        if (tsunami) wave(g, t);
        else blast(g, t);
        g.restore();
    }

    private void hull(GraphicsContext g, double angle, double scale, double tilt)
    {
        g.save();
        g.rotate(angle);
        g.scale(scale, scale * tilt);
        HarborView.hull(g, type, 0.6);
        g.restore();
    }

    // Lo scafo sobbalza nel lampo, ruota e si dissolve tra scintille e fumo.
    private void blast(GraphicsContext g, double t)
    {
        double u = Math.min(1, t / 0.68);
        double radius = 4 + 30 * (2 * t - t * t);
        g.setGlobalAlpha(1 - t);
        g.setFill(Color.ORANGERED);
        g.fillOval(-radius, -radius, 2 * radius, 2 * radius);
        g.setFill(Color.GOLD);
        g.fillOval(-0.75 * radius, -0.75 * radius, 1.5 * radius, 1.5 * radius);
        if (u < 1)
        {
            g.save();
            g.translate(0, -13 * Math.sin(Math.PI * u));
            hull(g, heading + 118 * u, 1 - u * u, 1);
            g.restore();
        }
        g.setLineWidth(2);
        for (int i = 0; i < 12; i++)
        {
            double angle = i * Math.PI / 6 + 0.4;
            double x = Math.cos(angle), y = Math.sin(angle);
            double distance = radius * (i % 2 == 0 ? 1.24 : 0.95);
            g.setStroke(i % 2 == 0 ? Color.LIGHTYELLOW : Color.ORANGE);
            g.strokeLine(x * distance, y * distance, x * (distance + 6), y * (distance + 6));
            if (i % 3 == 0)
            {
                double r = 2 + 11 * t;
                g.setFill(SMOKE);
                g.fillOval(x * 13 - r, y * 10 - r - 19 * t, 2 * r, 2 * r);
            }
        }
    }

    // La cresta avanza nella direzione dello tsunami. Prima solleva la nave, poi la sommerge.
    private void wave(GraphicsContext g, double t)
    {
        g.rotate(waveAngle);
        double crest = -26 + 57 * (1 - (1 - t) * (1 - t));
        double lift = Math.sin(Math.PI * Math.min(1, t / 0.7));
        double sink = Math.max(0, Math.min(1, (t - 0.28) / 0.5));
        double strength = Math.min(1, Math.min(t * 7, (1 - t) * 3));
        g.setGlobalAlpha(0.65 * strength);
        g.setFill(WATER);
        g.fillOval(-36, crest - 30, 72, 31);
        if (sink < 1)
        {
            g.save();
            g.setGlobalAlpha(1 - sink);
            g.translate(2 * lift, 17 * sink - 6 * lift);
            hull(g, heading - waveAngle + 32 * lift + 35 * sink, 1 - 0.45 * sink, 1 - 0.95 * sink);
            g.restore();
        }
        g.setGlobalAlpha(0.92 * strength);
        for (int i = -4; i <= 4; i++)
        {
            double y = crest + 2.4 * Math.sin(i * 2 + 8 * t);
            g.setFill(FOAM);
            g.fillOval(i * 8 - 7, y - 6, 14, 11);
            g.setFill(Color.TURQUOISE);
            g.fillOval(i * 8 - 6, y - 9, 12, 8);
        }
        g.setFill(FOAM);
        for (int i = 0; i < 16; i++)
        {
            double age = (t * 1.6 + i * 0.31) % 1;
            double r = 2.6 * (1 - age);
            double x = (i - 7.5) * (4 + 1.5 * age);
            g.fillOval(x - r, crest - 9 - age * 23, 2 * r, 2 * r);
        }
    }
}
