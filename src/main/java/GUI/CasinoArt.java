package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;
import javafx.scene.shape.StrokeLineCap;

// Maschera veneziana disegnata su 30 × 30, condivisa da mappa e barra delle costruzioni.
final class CasinoArt
{
    static final Color VELVET = Color.web("#39144e");
    private static final Color INK = Color.web("#130b2e");
    private static final Color GOLD = Color.web("#ffb936");
    private static final Color IVORY = Color.web("#fff7ba");
    private static final Color PINK = Color.web("#ff388f");
    private static final Color AQUA = Color.web("#30f8ee");
    private static final LinearGradient SILK = new LinearGradient(0,0,0,1,true,CycleMethod.NO_CYCLE,
            new Stop(0, IVORY), new Stop(0.42, GOLD), new Stop(0.77, Color.web("#ff8634")), new Stop(1, IVORY));
    private static final RadialGradient GLOW = new RadialGradient(0,0,0.5,0.5,0.5,true,CycleMethod.NO_CYCLE,
            new Stop(0, Color.web("#ff46a5", 0.6)), new Stop(1, Color.TRANSPARENT));

    private CasinoArt() { }

    static void mask(GraphicsContext g)
    {
        g.save();
        g.translate(15, 0);
        for (int side : new int[]{-1, 1})
        {
            g.save();
            g.scale(side, 1);
            g.setFill(PINK);
            g.fillPolygon(new double[]{0, 6, 9, 7, 3}, new double[]{10, 3, 3, 8, 12}, 5);
            g.beginPath();
            g.moveTo(-0.2, 11);
            g.bezierCurveTo(5, 6, 10, 11, 14, 7);
            g.bezierCurveTo(13, 16, 11, 22, 5, 20);
            g.lineTo(-0.2, 24);
            g.closePath();
            g.setFill(SILK);
            g.fill();
            g.setStroke(IVORY);
            g.setLineWidth(0.9);
            g.stroke();
            g.beginPath();
            g.moveTo(2, 16);
            g.quadraticCurveTo(4, 11, 11, 13);
            g.quadraticCurveTo(8, 20, 2, 16);
            g.setFill(INK);
            g.fill();
            g.setFill(AQUA);
            g.fillOval(7, 18, 2, 2);
            g.restore();
        }
        g.setFill(GOLD);
        g.fillPolygon(new double[]{0, 3, 0, -3}, new double[]{1, 6, 12, 6}, 4);
        g.setFill(AQUA);
        g.fillPolygon(new double[]{0, 2, 0, -2}, new double[]{3, 6, 9, 6}, 4);
        g.setFill(INK);
        g.fillRoundRect(-12, 25, 24, 4, 4, 4);
        g.setFill(GOLD);
        g.fillRoundRect(-9, 26, 18, 1.5, 1, 1);
        g.restore();
    }

    // Il neon segue le luci della città, compreso lo spegnimento durante i fuochi.
    static void night(GraphicsContext g, double x, double y, double time, double lights)
    {
        if (lights <= 0) return;
        g.save();
        g.translate(x, y);
        g.setGlobalAlpha(lights);
        g.setFill(GLOW);
        g.fillOval(-4, -4, 38, 38);
        mask(g);
        g.setStroke(PINK);
        g.setLineWidth(1.25);
        g.strokeRoundRect(1, 1, 28, 28, 7, 7);
        g.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 7; i++)
        {
            double phase = time * 3.6 - i * 0.84;
            g.setGlobalAlpha(lights * (0.65 + 0.35 * Math.sin(phase)));
            g.setStroke(i % 2 == 0 ? AQUA : Color.WHITE);
            double u = 4.5 + 3.5 * i;
            g.strokeLine(u, 26.5, u + 0.6 * Math.cos(phase), 24 - 1.6 * Math.sin(phase));
            g.setFill(IVORY);
            g.fillOval(u - 0.7, 1, 1.5, 1.5);
        }
        g.restore();
    }
}
