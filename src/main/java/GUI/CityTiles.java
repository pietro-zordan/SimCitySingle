package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import model.ConstructionType;

// Piccoli edifici sulle caselle da 30 px. I colori dei lotti restano quelli della barra.
final class CityTiles
{
    static final Color LAND = Color.web("#dae8dd");
    static final Color EDGE = Color.rgb(32, 60, 75, 0.24);
    private static final Color INK = Color.web("#24425a");
    private static final Color WALL = Color.web("#f5ead3");
    private static final Color SHADE = Color.web("#b6c8c8");
    private static final Color ROOF = Color.web("#378369");
    private static final Color PANE = Color.web("#365778");
    private static final Color GOLD = Color.web("#ffdb84");
    private static final Color LIGHT = Color.web("#fff5c3");
    private static final Color STREET = Color.web("#495b68");
    private static final Color TREE = Color.web("#0d624d");
    private static final Color LEAF = Color.web("#67be75");

    private static final Color MIDNIGHT = Color.web("#142338");
    private static final Color METAL = Color.web("#859eb0");
    private static final Color AMBER = Color.web("#ffb829");
    private static final RadialGradient LAMP = new RadialGradient(0, 0, 8, 7, 8, false,
            CycleMethod.NO_CYCLE, new Stop(0, LIGHT), new Stop(0.4, Color.rgb(255, 203, 86, 0.62)),
            new Stop(1, Color.rgb(255, 174, 42, 0)));

    private CityTiles() { }

    static void draw(GraphicsContext g, ConstructionType type)
    {
        switch (type)
        {
            case RESIDENTIAL -> {
                box(g, EDGE, 6, 12, 21, 15);
                box(g, WALL, 6, 12, 18, 13);
                box(g, SHADE, 20, 12, 4, 13);
                g.setFill(ROOF);
                g.fillPolygon(new double[]{3, 15, 27}, new double[]{14, 4, 14}, 3);
                box(g, INK, 13, 19, 4, 6);
                windows(g, PANE, 8, 17, 10, 2, 1);
            }
            case COMMERCIAL -> {
                box(g, EDGE, 10, 7, 16, 20);
                box(g, PANE, 7, 6, 16, 19);
                box(g, INK, 20, 6, 3, 19);
                box(g, WALL, 6, 5, 18, 3);
                windows(g, SHADE, 9, 10, 6, 2, 3);
            }
            case INDUSTRIAL -> {
                box(g, INK, 19, 5, 4, 17);
                box(g, WALL, 19, 7, 4, 3);
                g.setFill(SHADE);
                g.fillPolygon(new double[]{5, 13, 13, 20, 20, 25, 25, 5},
                        new double[]{15, 10, 15, 11, 15, 15, 25, 25}, 8);
                box(g, INK, 5, 16, 20, 9);
                windows(g, SHADE, 7, 19, 6, 3, 1);
            }
            case PARK -> {
                tree(g, 9, 14);
                tree(g, 20, 10);
                tree(g, 18, 20);
            }
            case NUCLEAR_PLANT -> {
                for (int x : new int[]{5, 16})
                {
                    g.setFill(SHADE);
                    g.fillPolygon(new double[]{x, x + 2, x, x + 9, x + 7, x + 9},
                            new double[]{24, 16, 8, 8, 16, 24}, 6);
                    box(g, WALL, x, 7, 9, 3);
                    box(g, INK, x, 23, 9, 2);
                }
            }
            case BANK -> {
                g.setFill(INK);
                g.fillPolygon(new double[]{3, 15, 27}, new double[]{12, 5, 12}, 3);
                for (int x = 7; x <= 21; x += 7)
                {
                    box(g, WALL, x, 13, 3, 9);
                }
                box(g, INK, 5, 23, 21, 2);
            }
            case POWER_PLANT -> {
                box(g, INK, 4, 8, 22, 17);
                box(g, SHADE, 3, 6, 24, 3);
                box(g, PANE, 6, 10, 18, 13);
                bolt(g, GOLD);
            }
            case WASTE_TREATMENT_PLANT -> recyclingBin(g);
            case POLICE_STATION -> {
                polygon(g, WALL, 4, 7, 15, 3, 26, 7, 24, 19, 15, 27, 6, 19);
                polygon(g, PANE, 6, 8, 15, 5, 24, 8, 22, 18, 15, 24, 8, 18);
                star(g, GOLD);
            }
            case CONSTRUCTION_COMPANY -> {
                box(g, MIDNIGHT, 5, 24, 15, 3);
                box(g, AMBER, 9, 3, 5, 21);
                for (int y = 10; y <= 20; y += 5)
                {
                    polygon(g, INK, 10, y, 13, y, 10, y + 4);
                }
                box(g, AMBER, 3, 6, 24, 3);
                box(g, SHADE, 3, 9, 5, 5);
                box(g, MIDNIGHT, 22, 9, 2, 8);
                box(g, WALL, 19, 17, 8, 5);
            }
            case MILITARY_BASE -> {
                for (int y = 6; y <= 15; y += 9)
                {
                    polygon(g, MIDNIGHT, 3, y, 15, y+5, 27, y, 27, y+7, 15, y+12, 3, y+7);
                    polygon(g, GOLD, 4, y, 15, y+5, 26, y, 26, y+4, 15, y+9, 4, y+4);
                }
            }
            case CRIMINAL_ACTIVITY -> {
                // Cappello a tesa larga e maschera.
                polygon(g, SHADE, 6, 12, 10, 4, 15, 6, 20, 4, 24, 12);
                box(g, INK, 7, 10, 16, 3);
                box(g, WALL, 2, 12, 26, 3);
                polygon(g, WALL, 4, 17, 26, 17, 24, 23, 19, 25, 15, 22, 11, 25, 6, 23);
                box(g, MIDNIGHT, 8, 19, 5, 2);
                box(g, MIDNIGHT, 17, 19, 5, 2);
            }
            case TERRORISTIC_GROUP -> {
                hood(g, 7, 11);
                hood(g, 23, 11);
                hood(g, 15, 7);
                polygon(g, GOLD, 15, 11, 25, 27, 5, 27);
                box(g, MIDNIGHT, 14, 17, 2, 5);
                box(g, MIDNIGHT, 14, 23, 2, 2);
            }
            default -> { } // La strada dipende dai vicini. Erba e loggia hanno simboli propri.
        }
    }

    private static void hood(GraphicsContext g, int x, int y)
    {
        g.setFill(MIDNIGHT);
        g.fillRoundRect(x - 5, y - 5, 10, 13, 9, 9);
        g.fillOval(x - 6, y + 5, 12, 7);
        box(g, WALL, x - 3, y, 6, 2);
    }

    private static void bolt(GraphicsContext g, Color color)
    {
        polygon(g, color, 15, 4, 22, 4, 17, 13, 23, 13, 11, 27, 14, 17, 8, 17);
    }

    private static void star(GraphicsContext g, Color color)
    {
        polygon(g, color, 15, 7, 17, 12, 23, 12, 18, 16, 20, 21,
                15, 18, 10, 21, 12, 16, 7, 12, 13, 12);
    }

    private static void recyclingBin(GraphicsContext g)
    {
        box(g, MIDNIGHT, 8, 23, 4, 4);
        box(g, MIDNIGHT, 18, 23, 4, 4);
        polygon(g, TREE, 5, 8, 25, 8, 23, 24, 7, 24);
        box(g, TREE, 11, 3, 8, 4);
        box(g, LEAF, 4, 6, 22, 3);
        g.save();
        g.translate(15, 17);
        for (int i = 0; i < 3; i++)
        {
            polygon(g, LIGHT, 6, 2, 6, 5, 0, 5, 0, 7, -4, 3.5, 0, 0, 0, 2);
            g.rotate(120);
        }
        g.restore();
    }

    private static void polygon(GraphicsContext g, Color color, double... points)
    {
        g.setFill(color);
        g.beginPath();
        g.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2)
        {
            g.lineTo(points[i], points[i + 1]);
        }
        g.closePath();
        g.fill();
    }

    private static void tree(GraphicsContext g, int x, int y)
    {
        box(g, INK, x - 1, y + 3, 2, 5);
        g.setFill(TREE);
        g.fillOval(x - 5, y - 5, 11, 11);
        g.setFill(LEAF);
        g.fillOval(x - 5, y - 6, 9, 9);
    }

    enum RoadShape { ISOLATED, DEAD_END, STRAIGHT, CURVE, T_JUNCTION, CROSSROADS }

    // Distingue le sei forme usando soltanto le quattro strade adiacenti.
    static RoadShape roadShape(boolean north, boolean east, boolean south, boolean west)
    {
        int exits = 0;
        if (north) exits++;
        if (east) exits++;
        if (south) exits++;
        if (west) exits++;
        if (exits == 0) return RoadShape.ISOLATED;
        if (exits == 1) return RoadShape.DEAD_END;
        if (exits == 3) return RoadShape.T_JUNCTION;
        if (exits == 4) return RoadShape.CROSSROADS;
        if ((north && south) || (east && west)) return RoadShape.STRAIGHT;
        return RoadShape.CURVE;
    }

    // Asfalto e marciapiedi si uniscono alle strade vicine; la segnaletica cambia con gli incroci.
    static void road(GraphicsContext g, int row, int column, boolean north, boolean east, boolean south, boolean west)
    {
        box(g, SHADE, 0, 0, 30, 30);
        box(g, STREET, 4, 4, 22, 22);
        if (north) box(g, STREET, 4, 0, 22, 5);
        if (south) box(g, STREET, 4, 25, 22, 5);
        if (east) box(g, STREET, 25, 4, 5, 22);
        if (west) box(g, STREET, 0, 4, 5, 22);

        // Quattro angoli dei marciapiedi, con un cordolo chiaro lungo l'asfalto.
        Color curb = Color.web("#cbd5d3");
        box(g, curb, 3, 3, 1, 1);
        box(g, curb, 26, 3, 1, 1);
        box(g, curb, 3, 26, 1, 1);
        box(g, curb, 26, 26, 1, 1);
        if (!north) box(g, curb, 4, 3, 22, 1);
        if (!south) box(g, curb, 4, 26, 22, 1);
        if (!west) box(g, curb, 3, 4, 1, 22);
        if (!east) box(g, curb, 26, 4, 1, 22);

        RoadShape shape = roadShape(north, east, south, west);
        if (shape == RoadShape.STRAIGHT)
        {
            if (north)
            {
                box(g, WALL, 14, 3, 2, 8);
                box(g, WALL, 14, 18, 2, 8);
            }
            else
            {
                box(g, WALL, 3, 14, 8, 2);
                box(g, WALL, 18, 14, 8, 2);
            }
        }
        else if (shape == RoadShape.CURVE)
        {
            // Una linea curva collega le due corsie senza attraversare il marciapiede.
            double startX = 15, startY = 15, endX = 15, endY = 15;
            if (north) startY = 0;
            else if (south) startY = 30;
            if (east) endX = 30;
            else if (west) endX = 0;
            g.setStroke(WALL);
            g.setLineWidth(1.5);
            g.setLineDashes(4, 3);
            g.beginPath();
            g.moveTo(startX, startY);
            g.quadraticCurveTo(15, 15, endX, endY);
            g.stroke();
            g.setLineDashes();
        }
        else if (shape == RoadShape.T_JUNCTION || shape == RoadShape.CROSSROADS)
        {
            // Attraversamenti pedonali su ogni ramo; il centro rimane libero.
            for (int i = 8; i <= 22; i += 4)
            {
                if (north) box(g, WALL, i, 5, 2, 3);
                if (south) box(g, WALL, i, 22, 2, 3);
                if (west) box(g, WALL, 5, i, 3, 2);
                if (east) box(g, WALL, 22, i, 3, 2);
            }
            if (north) box(g, WALL, 14, 0, 2, 3);
            if (south) box(g, WALL, 14, 27, 2, 3);
            if (west) box(g, WALL, 0, 14, 3, 2);
            if (east) box(g, WALL, 27, 14, 3, 2);
        }
        else if (shape == RoadShape.DEAD_END)
        {
            // Una breve linea centrale termina prima del fondo cieco.
            if (north) box(g, WALL, 14, 2, 2, 9);
            if (south) box(g, WALL, 14, 19, 2, 9);
            if (west) box(g, WALL, 2, 14, 9, 2);
            if (east) box(g, WALL, 19, 14, 9, 2);
        }

        if (hasLamp(row, column))
        {
            box(g, MIDNIGHT, 2, 5, 3, 15);
            box(g, METAL, 3, 6, 1, 13);
            box(g, MIDNIGHT, 1, 18, 5, 3);
            box(g, MIDNIGHT, 3, 4, 9, 3);
            box(g, SHADE, 5, 4, 6, 1);
            box(g, WALL, 6, 7, 5, 2);
        }
    }

    static boolean hasLamp(int row, int column)
    {
        return (row + column) % 2 == 0;
    }

    static void lights(GraphicsContext g, ConstructionType type, int row, int column)
    {
        Color glow = (row + 2 * column) % 3 == 0 ? LIGHT : GOLD;
        switch (type)
        {
            case RESIDENTIAL -> windows(g, glow, 8, 17, 10, 2, 1);
            case POLICE_STATION -> star(g, LIGHT);
            case CONSTRUCTION_COMPANY -> box(g, GOLD, 4, 10, 3, 3);
            case POWER_PLANT -> bolt(g, LIGHT);
            case COMMERCIAL -> {
                for (int i = 0; i < 6; i++)
                {
                    if ((row * 3 + column + i) % 4 != 0)
                    {
                        box(g, glow, 9 + 6 * (i % 2), 10 + 5 * (i / 2), 4, 3);
                    }
                }
            }
            case INDUSTRIAL -> windows(g, glow, 7, 19, 6, 3, 1);
            case NUCLEAR_PLANT -> windows(g, LIGHT, 7, 7, 11, 2, 1);
            case BANK -> box(g, glow, 6, 22, 18, 2);
            case ROAD -> {
                if (hasLamp(row, column))
                {
                    polygon(g, Color.rgb(255, 207, 97, 0.18), 6, 8, 11, 8, 18, 21, 2, 21);
                    g.setFill(Color.rgb(255, 213, 122, 0.28));
                    g.fillOval(2, 18, 16, 6);
                    g.setFill(LAMP);
                    g.fillRect(0, 0, 16, 15);
                    box(g, LIGHT, 6, 7, 5, 2);
                }
            }
            default -> { }
        }
    }

    private static void windows(GraphicsContext g, Color color, int x, int y, int spacing, int columns, int rows)
    {
        for (int i = 0; i < rows; i++)
        {
            for (int j = 0; j < columns; j++)
            {
                box(g, color, x + spacing * j, y + i * 5, 4, 3);
            }
        }
    }

    private static void box(GraphicsContext g, Color fill, int x, int y, int w, int h)
    {
        g.setFill(fill);
        g.fillRect(x, y, w, h);
    }
}
