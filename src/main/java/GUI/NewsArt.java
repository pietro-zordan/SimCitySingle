package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

final class NewsArt
{
    private static final Color INK = Color.web("#092039");
    private static final Color RED = Color.web("#e83542");
    private static final Color LIGHT = Color.web("#fffef1");
    private static final Color GLASS = Color.web("#57cfed");
    private static final Color SHADE = Color.web("#90b6c8");
    private static final Color BLUE = Color.web("#126295");
    private static final Color GREEN = Color.web("#69ffab");
    private static final Color BLUR = Color.rgb(220, 247, 255, 0.21);
    private static final Color SHADOW = Color.rgb(6, 31, 57, 0.27);
    private static final Font LABEL = Font.font("SansSerif", FontWeight.EXTRA_BOLD, 9);

    private static void shape(GraphicsContext g, Color color, String outline)
    {
        g.setFill(color);
        g.beginPath();
        g.appendSVGPath(outline);
        g.fill();
    }

    static void draw(GraphicsContext g, double t, int facing, double pitch, double dx, double dy)
    {
        g.clearRect(0, 0, 156, 142);
        g.save();
        g.translate(78, 61);
        g.setFill(SHADOW);
        g.fillOval(-22, 39, 49, 12);
        g.fillOval(-36, 42, 75, 5);
        g.scale(facing, 1);
        g.rotate(pitch);
        g.setStroke(INK);
        g.setLineWidth(2.4);
        g.strokeLine(-9, 9, -12, 17);
        g.strokeLine(14, 9, 18, 17);
        g.strokeLine(-18, 17, 22, 17);
        g.strokeLine(21, 17, 26, 14);
        // Trave di coda, deriva, albero e turbina.
        shape(g, INK, "M-9 5 L-50 -4 L-56 -19 L-49 -19 L-42 -11 L-10 -8 Z");
        shape(g, RED, "M-12 2 L-49 -6 L-53 -17 L-50 -17 L-43 -9 L-11 -6 Z");
        shape(g, LIGHT, "M-42 -8 L-13 -6 L-13 -3 L-42 -6 Z");
        g.setFill(INK);
        g.fillRoundRect(-13, -17, 27, 11, 6, 6);
        g.fillRect(-2, -23, 4, 10);
        g.setFill(SHADE);
        g.fillRoundRect(-11, -15, 23, 6, 4, 4);
        for (int i = 0; i < 4; i++) g.fillRect(-17 + i * 2, -14, 1, 4);
        shape(g, INK, "M-23 -7 Q-17 -15 5 -14 Q22 -15 30 -3 Q39 10 21 13 L-5 13 Q-20 12 -23 -7");
        shape(g, LIGHT, "M-20 -7 Q-14 -13 7 -12 Q20 -12 28 -2 Q35 8 20 11 L-5 11 Q-17 10 -20 -7");
        shape(g, RED, "M-20 -6 L5 -6 L10 3 L30 3 Q30 9 18 10 L-5 10 Q-16 9 -20 -6");
        shape(g, INK, "M6 -12 Q22 -14 30 1 L9 1 Z");
        shape(g, BLUE, "M9 -10 Q22 -11 27 -1 L11 -1 Z");
        shape(g, GLASS, "M10 -10 Q21 -10 26 -3 L19 -3 Z");
        shape(g, LIGHT, "M14 -9 Q22 -8 24 -5 L21 -5 Z");
        g.setFill(INK);
        g.fillRoundRect(-5, -11, 10, 5, 2, 2);
        g.setFill(GLASS);
        g.fillRect(-4, -10, 7, 3);
        // Si compensa la riflessione per mantenere la scritta leggibile su entrambi i fianchi.
        g.save();
        g.translate(-3, 5.3);
        g.scale(facing, 1);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(LABEL);
        g.setFill(LIGHT);
        g.fillText("NEWS", 0, 0, 24);
        g.restore();
        g.save();
        g.translate(11, 14);
        g.rotate(Math.toDegrees(Math.atan2(dy, dx * facing)) - pitch);
        g.setFill(INK);
        g.fillOval(-5, -5, 10, 10);
        g.fillRect(2, -3, 5, 6);
        g.setFill(GLASS);
        g.fillOval(3, -2, 4, 4);
        g.restore();
        g.setFill(t % 1 < 0.24 ? LIGHT : RED);
        g.fillOval(-54, -20, 4, 4);
        g.setFill(t % 1 > 0.5 ? GREEN : LIGHT);
        g.fillOval(25, 4, 4, 3);
        // Rotore di coda e disco ellittico dell'elica principale.
        g.save();
        g.translate(-48, -9);
        g.setFill(BLUR);
        g.fillOval(-9, -9, 18, 18);
        g.rotate((t * 1820) % 360);
        g.setFill(INK);
        g.fillRect(-8, -1.3, 16, 2.6);
        g.fillRect(-1.3, -8, 2.6, 16);
        g.setFill(LIGHT);
        g.fillOval(-2, -2, 4, 4);
        g.restore();
        g.translate(0, -22);
        g.setFill(BLUR);
        g.fillOval(-47, -6, 94, 12);
        for (int i = 0; i < 3; i++)
        {
            double angle = t * 19 + i * Math.PI * 2 / 3;
            double x = 46 * Math.cos(angle), y = 5 * Math.sin(angle);
            g.setStroke(INK);
            g.strokeLine(0, 0, x, y);
            g.setStroke(LIGHT);
            g.strokeLine(0.87 * x, 0.87 * y, x, y);
        }
        g.setFill(INK);
        g.fillOval(-4, -2.5, 8, 5);
        g.restore();
    }
}
