package GUI;

import controller.Controller;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.ConstructionType;

import java.util.Random;

// Manto legato alle caselle. Si ridisegna solo se cambia la costruzione o una strada vicina.
final class SnowCover extends Canvas
{
    private static final Color ICE = Color.web("#a6cde6");
    private static final Color SNOW = Color.web("#f5fdff");
    private static final Color POWDER = Color.web("#e1f3ff");
    private static final Color PACKED = Color.rgb(204, 230, 245, 0.46);
    private static final Color FROST = Color.rgb(222, 243, 255, 0.21);
    private final GraphicsContext g = getGraphicsContext2D();
    private final Random texture = new Random(0);

    SnowCover()
    {
        setMouseTransparent(true);
        setOpacity(0);
    }

    void paint(double x, double y, Controller.CellState state, int row, int column,
               boolean north, boolean east, boolean south, boolean west)
    {
        g.clearRect(x, y, 30, 30);
        if (state != null && state.onFire()) return;

        g.save();
        g.translate(x, y);
        // La stessa casella mantiene i suoi cumuli anche dopo un tick o un ridisegno.
        texture.setSeed(row * 73856093L ^ column * 19349663L);
        if (state == null || state.empty())
        {
            field();
        }
        else if (state.stadium() != null)
        {
            StadiumArt.snow(g, state.stadium());
        }
        else
        {
            boolean road = state.displayType() == ConstructionType.ROAD;
            if (road)
            {
                g.setFill(PACKED);
                g.fillRect(0, 0, 30, 30);
                if (!north) curb(0);
                if (!east) curb(90);
                if (!south) curb(180);
                if (!west) curb(270);
            }
            else
            {
                g.setFill(FROST);
                g.fillRect(1, 1, 28, 28);
                // Il vento addossa la neve a un lato, lasciando libero l'ingresso.
                boolean left = texture.nextBoolean();
                double width = texture.nextDouble(9, 20);
                drift(left ? 1 : 29 - width, 28, width, texture.nextDouble(3, 7));
                if (texture.nextBoolean()) drift(left ? 22 : 1, 27, 7, 2.5);
                roof(state.displayType());
            }
        }
        g.restore();
    }

    // La neve compatta continua anche sul pixel che unisce due tratti di asfalto.
    void roadSeam(double x, double y, double width, double height, boolean connected)
    {
        g.clearRect(x, y, width, height);
        if (!connected) return;
        g.setFill(PACKED);
        g.fillRect(x, y, width, height);
    }

    private void field()
    {
        g.setFill(POWDER);
        g.fillRect(1, 1, 28, 28);
        g.setFill(SNOW);
        g.beginPath();
        g.moveTo(1, 1);
        g.lineTo(29, 1);
        g.lineTo(29, texture.nextDouble(12, 26));
        g.bezierCurveTo(20, 27, 12, 14, 1, texture.nextDouble(18, 28));
        g.closePath();
        g.fill();
        if (texture.nextInt(5) == 0)
        {
            // Piccole orme attraversano soltanto alcuni lotti liberi.
            g.setFill(ICE);
            double x = texture.nextDouble(6, 14);
            for (int i = 0; i < 5; i++)
                g.fillOval(x + 2 * i + (i % 2) * 3, 22 - i * 4, 1.6, 2.3);
        }
        else
        {
            g.setFill(Color.WHITE);
            g.fillOval(texture.nextDouble(3, 15), texture.nextDouble(20, 26), 10, 1.5);
        }
    }

    private void roof(ConstructionType type)
    {
        switch (type)
        {
            case RESIDENTIAL, BANK -> pitchedRoof();
            case COMMERCIAL -> drift(texture.nextDouble(2, 10), 4, texture.nextDouble(9, 18), 3.5);
            case PARK -> {
                branches(9, 14);
                branches(20, 10);
                branches(18, 20);
            }
            case INDUSTRIAL -> {
                drift(18, 5, 6, 3);
                drift(5, 14, texture.nextDouble(8, 15), 4);
            }
            case NUCLEAR_PLANT -> {
                drift(3, 7, 13, 3);
                drift(18, 17, 9, 3);
            }
            case POWER_PLANT, CONSTRUCTION_COMPANY, WASTE_TREATMENT_PLANT ->
                    drift(texture.nextDouble(2, 8), 7, texture.nextDouble(12, 20), 4);
            case POLICE_STATION, FIRE_STATION, MILITARY_BASE ->
                    drift(texture.nextDouble(3, 10), 5, texture.nextDouble(10, 17), 3);
            case PORT -> drift(4, 6, 11, 3);
            case GRASS -> {
                drift(2, 8, texture.nextDouble(10, 23), 5);
                drift(17, 20, 11, 5);
            }
            default -> { } // I simboli di pericolo e della loggia restano scoperti.
        }
    }

    private void pitchedRoof()
    {
        g.save();
        if (texture.nextBoolean())
        {
            g.translate(30, 0);
            g.scale(-1, 1);
        }
        double depth = texture.nextDouble(7, 12);
        g.setFill(SNOW);
        g.beginPath();
        g.moveTo(3, 13);
        g.quadraticCurveTo(5, 9, 14, 3);
        g.quadraticCurveTo(16, 2, 26, 12);
        g.quadraticCurveTo(21, 12, 18, depth - 1);
        g.quadraticCurveTo(16, depth + 2, 13, depth);
        g.quadraticCurveTo(9, 14, 3, 13);
        g.fill();
        g.setFill(POWDER);
        g.fillPolygon(new double[]{15, 24, 18}, new double[]{4, 11, depth - 2}, 3);
        g.restore();
    }

    private void branches(double x, double y)
    {
        double width = texture.nextDouble(6, 11);
        drift(x - width / 2, y - 1, width, texture.nextDouble(3, 6));
        if (texture.nextBoolean()) drift(x - 5, y + 2, 5, 2);
    }

    // Il bordo azzurro sotto la cresta dà spessore anche sulla neve in ombra.
    private void drift(double x, double base, double width, double height)
    {
        double peak = x + width * texture.nextDouble(0.25, 0.72);
        double end = x + width;
        g.setFill(ICE);
        g.fillOval(x, base - height * 0.55, width, height * 0.55 + 0.9);
        g.setFill(SNOW);
        g.beginPath();
        g.moveTo(x, base);
        g.quadraticCurveTo(x, base - height * 0.65, peak - width * 0.18, base - height * 0.65);
        g.quadraticCurveTo(peak, base - height * 1.35, peak + width * 0.18, base - height * 0.55);
        g.quadraticCurveTo(end, base - height * 0.55, end, base);
        g.quadraticCurveTo(peak, base + 0.45, x, base);
        g.fill();
    }

    // Banchi discontinui solo sui marciapiedi, senza invadere corsie o incroci.
    private void curb(int angle)
    {
        g.save();
        g.translate(15, 15);
        g.rotate(angle);
        g.translate(-15, -15);
        double width = texture.nextDouble(10, 26);
        double start = texture.nextDouble(0, 30 - width);
        drift(start, 3.5, width, texture.nextDouble(1.8, 3.4));
        if (start > 7) drift(1, 3, 5, 2);
        else if (start + width < 22) drift(24, 3, 5, 2);
        g.restore();
    }
}
