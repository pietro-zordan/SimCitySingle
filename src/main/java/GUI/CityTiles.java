package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import model.ConstructionType;
import model.Road;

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
    static final Color STREET = Color.web("#495b68");
    private static final Color TREE = Color.web("#0d624d");
    private static final Color LEAF = Color.web("#67be75");

    private static final Color MIDNIGHT = Color.web("#142338");
    private static final Color METAL = Color.web("#859eb0");
    private static final Color AMBER = Color.web("#ffb829");
    // Entrambe le sfumature terminano dentro la casella, anche lungo la costa.
    private static final RadialGradient LAMP = new RadialGradient(0, 0, 6, 6, 6, false,
            CycleMethod.NO_CYCLE, new Stop(0, Color.WHITE), new Stop(0.33, Color.web("#ffe89ac9")),
            new Stop(0.64, Color.web("#ffc55455")), new Stop(1, Color.web("#ffab3600")));
    private static final RadialGradient LAMP_POOL = new RadialGradient(0, 0, 11, 11, 11, false,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#ffdb8470")), new Stop(0.52, Color.web("#ffc2592c")),
            new Stop(0.82, Color.web("#ffb44c09")),
            new Stop(1, Color.web("#ffac4800")));

    static final RadialGradient LODGE_BACKGROUND = new RadialGradient(0, 0, 15, 15, 20, false,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#534280")), new Stop(1, Color.web("#191734")));
    private static final Color INDIGO = Color.web("#191637");
    private static final Color IRIS = Color.web("#35e2dc");

    static final RadialGradient FIRE_BACKGROUND = new RadialGradient(0, 0, 15, 18, 19, false,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#ee5926")), new Stop(1, Color.web("#582337")));
    private static final LinearGradient FLAME = new LinearGradient(0, 2, 0, 27, false,
            CycleMethod.NO_CYCLE, new Stop(0, Color.web("#ffed7d")), new Stop(0.38, Color.web("#ff9620")),
            new Stop(1, Color.web("#fa3822")));

    private CityTiles() { }

    // Fiamma a tre punte con bordo scuro, cuore chiaro e scintille.
    static void fire(GraphicsContext g)
    {
        g.beginPath();
        g.moveTo(13, 2);
        g.bezierCurveTo(16, 8, 8, 10, 10, 16);
        g.quadraticCurveTo(7, 15, 6, 11);
        g.bezierCurveTo(0, 20, 6, 28, 15, 28);
        g.bezierCurveTo(24, 28, 30, 18, 22, 10);
        g.quadraticCurveTo(22, 14, 19, 15);
        g.bezierCurveTo(22, 9, 18, 5, 13, 2);
        g.closePath();
        g.setStroke(MIDNIGHT);
        g.setLineWidth(1.7);
        g.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        g.stroke();
        g.setFill(FLAME);
        g.fill();

        g.beginPath();
        g.moveTo(15, 11);
        g.bezierCurveTo(16, 16, 7, 19, 10, 24);
        g.bezierCurveTo(13, 29, 24, 26, 20, 18);
        g.quadraticCurveTo(19, 21, 17, 21);
        g.quadraticCurveTo(19, 16, 15, 11);
        g.setFill(GOLD);
        g.fill();
        g.setFill(LIGHT);
        g.fillOval(13, 21, 4, 5);
        polygon(g, GOLD, 6, 3, 8, 6, 6, 9, 4, 6);
        polygon(g, LIGHT, 24, 3, 25.5, 5, 24, 7, 22.5, 5);
    }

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
            case PARK -> park(g, 0);
            case NUCLEAR_PLANT -> nuclearPlant(g);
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
            case CASINO -> CasinoArt.mask(g);
            case STADIUM -> StadiumArt.icon(g);
            case PORT -> port(g);
            case FIRE_STATION -> {
                // Autorimessa a due portoni, torre di avvistamento e insegna.
                box(g, MIDNIGHT, 2, 10, 26, 17);
                box(g, WALL, 3, 10, 24, 15);
                box(g, INK, 18, 3, 9, 10);
                box(g, AMBER, 20, 5, 5, 5);
                box(g, MIDNIGHT, 16, 2, 12, 3);
                box(g, MIDNIGHT, 2, 10, 26, 3);
                for (int x : new int[]{5, 16})
                {
                    box(g, INK, x, 14, 9, 11);
                    box(g, ROOF, x + 1, 15, 7, 9);
                    box(g, PANE, x + 1, 17, 7, 3);
                    box(g, LIGHT, x + 1, 22, 2, 1);
                    box(g, LIGHT, x + 6, 22, 2, 1);
                }
                g.save();
                g.translate(2, 0);
                g.scale(0.42, 0.42);
                fire(g);
                g.restore();
            }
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
            case MASONIC_LODGE -> lodge(g);
            default -> { } // La strada dipende dai vicini. L'erba ha un simbolo proprio.
        }
    }

    // I tre lati hanno riflessi diversi per distinguere la cornice anche a 30 px.
    private static void lodge(GraphicsContext g)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            g.setStroke(GOLD);
            g.setLineWidth(1.5);
            g.strokeLine(15 + side * 4, 6, 15 + side * 6, 2.5);
            g.strokeLine(15 + side * 7, 10, 15 + side * 11, 6);
            g.strokeLine(15 + side * 10, 14, 15 + side * 13, 13);
        }
        polygon(g, GOLD, 15, 2, 29, 27, 1, 27);
        polygon(g, LIGHT, 15, 2, 15, 6.5, 4.5, 24.5, 1, 27);
        polygon(g, AMBER, 15, 2, 29, 27, 25.5, 24.5, 15, 6.5);
        polygon(g, INDIGO, 15, 6.5, 25.5, 24.5, 4.5, 24.5);
        lodgeEye(g);
    }

    // L'occhio resta luminoso di notte quando la loggia è alimentata.
    private static void lodgeEye(GraphicsContext g)
    {
        g.setFill(Color.IVORY);
        g.beginPath();
        g.moveTo(8.8, 18.5);
        g.quadraticCurveTo(15, 10.5, 21.2, 18.5);
        g.quadraticCurveTo(15, 26.5, 8.8, 18.5);
        g.closePath();
        g.fill();
        g.setFill(IRIS);
        g.fillOval(11.5, 15, 7, 7);
        g.setFill(INDIGO);
        g.fillOval(13, 16.5, 4, 4);
        g.setFill(Color.WHITE);
        g.fillOval(13, 16, 1.8, 1.8);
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

    // Torre con vapore, cupola del reattore e trifoglio visibile anche nella barra.
    private static void nuclearPlant(GraphicsContext g)
    {
        g.setFill(Color.web("#e2f5ff"));
        g.fillOval(6, 3, 7, 5);
        g.fillOval(9, 1, 7, 5);

        g.setFill(SHADE);
        g.beginPath();
        g.moveTo(4, 8);
        g.quadraticCurveTo(8, 15, 2, 25);
        g.lineTo(17, 25);
        g.quadraticCurveTo(11, 15, 15, 8);
        g.closePath();
        g.fill();
        polygon(g, WALL, 5, 9, 10, 9, 9, 17, 10, 24, 4, 24, 7, 16);
        box(g, INK, 3, 7, 13, 3);
        box(g, Color.web("#ee593a"), 5, 11, 9, 2);

        g.setFill(METAL);
        g.fillRoundRect(17, 14, 11, 12, 11, 11);
        g.setFill(WALL);
        g.fillOval(18, 15, 8, 8);
        box(g, INK, 16, 20, 12, 5);
        box(g, SHADE, 19, 21, 3, 2);
        box(g, SHADE, 24, 21, 3, 2);
        box(g, MIDNIGHT, 2, 24, 26, 3);
        radiationSign(g, AMBER);
    }

    // Lo spazio in alto a destra resta libero sia dal vapore sia dalla cupola.
    private static void radiationSign(GraphicsContext g, Color face)
    {
        g.setFill(MIDNIGHT);
        g.fillOval(17, 1, 12, 12);
        g.setFill(face);
        g.fillOval(17.75, 1.75, 10.5, 10.5);
        g.setFill(MIDNIGHT);
        for (int angle = 0; angle < 360; angle += 120)
        {
            g.fillArc(18.5, 2.5, 9, 9, angle, 60, ArcType.ROUND);
        }
        g.setFill(face);
        g.fillOval(21, 5, 4, 4);
        g.setFill(MIDNIGHT);
        g.fillOval(22, 6, 2, 2);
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

    static void park(GraphicsContext g, double dry)
    {
        tree(g, 9, 14, dry);
        tree(g, 20, 10, dry * 0.65);
        tree(g, 18, 20, dry * 0.85);
    }

    private static void tree(GraphicsContext g, int x, int y, double dry)
    {
        box(g, INK, x - 1, y + 3, 2, 5);
        g.setFill(TREE.interpolate(Color.SADDLEBROWN, dry * 0.86));
        g.fillOval(x - 5, y - 5 + 2 * dry, 11, 11 - dry);
        g.setFill(LEAF.interpolate(Color.GOLDENROD, dry));
        g.fillOval(x - 5, y - 6 + 2 * dry, 9, 9 - dry);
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

    record Coast(boolean north, boolean east, boolean south, boolean west) { }
    static final Coast INLAND = new Coast(false, false, false, false);

    // Strade continue, con centro libero negli incroci e lampioni sul marciapiede.
    static void road(GraphicsContext g, int row, int column, boolean north, boolean east, boolean south, boolean west)
    {
        road(g, row, column, north, east, south, west, INLAND);
    }

    static void road(GraphicsContext g, int row, int column, boolean north, boolean east, boolean south,
                     boolean west, Coast coast)
    {
        road(g, row, column, north, east, south, west, coast, Road.Kind.CLASSIC, null);
    }

    static void road(GraphicsContext g, int row, int column, boolean north, boolean east, boolean south,
                     boolean west, Coast coast, Road.Kind kind, Color traffic)
    {
        g.save();
        g.setLineCap(javafx.scene.shape.StrokeLineCap.BUTT);
        Color asphalt = traffic == null ? STREET : traffic;
        box(g, SHADE, 0, 0, 30, 30);
        g.setFill(asphalt);
        g.fillRoundRect(4, 4, 22, 22, 6, 6);
        if (north) box(g, asphalt, 4, 0, 22, 15);
        if (south) box(g, asphalt, 4, 15, 22, 15);
        if (east) box(g, asphalt, 15, 4, 15, 22);
        if (west) box(g, asphalt, 0, 4, 15, 22);

        // Il bordo a mare è asfaltato, ma non aggiunge una svolta o una linea tratteggiata.
        if (coast.north) box(g, asphalt, 0, 0, 30, 4);
        if (coast.south) box(g, asphalt, 0, 26, 30, 4);
        if (coast.west) box(g, asphalt, 0, 0, 4, 30);
        if (coast.east) box(g, asphalt, 26, 0, 4, 30);

        RoadShape shape = roadShape(north, east, south, west);
        if (shape == RoadShape.CROSSROADS || shape == RoadShape.T_JUNCTION)
        {
            g.save();
            g.translate(15, 15);
            for (boolean open : new boolean[]{north, east, south, west})
            {
                if (open) box(g, WALL, -9, -9, 8, 1.3);
                g.rotate(90);
            }
            g.restore();
        }
        if (kind != null && kind != Road.Kind.CLASSIC)
        {
            laneMarkings(g, kind, shape, north, east, south, west);
        }
        else if (shape == RoadShape.CURVE)
        {
            // Le due direzioni sono perpendicolari: basta un unico arco tratteggiato.
            double startY = north ? 0 : 30;
            double endX = east ? 30 : 0;
            g.setStroke(WALL);
            g.setLineWidth(1.3);
            g.setLineDashes(5, 4);
            g.beginPath();
            g.moveTo(15, startY);
            g.quadraticCurveTo(15, 15, endX, 15);
            g.stroke();
            g.setLineDashes();
        }
        else
        {
            // La linea di ogni ramo si ferma prima del centro, anche negli incroci a T e a quattro vie.
            g.setFill(WALL);
            if (north) g.fillRect(14.25, 3, 1.5, 7);
            if (south) g.fillRect(14.25, 20, 1.5, 7);
            if (west) g.fillRect(3, 14.25, 7, 1.5);
            if (east) g.fillRect(20, 14.25, 7, 1.5);
        }

        g.restore();
        if (hasLamp(row, column)) streetLamp(g, row, false);
    }

    // Profilo del raccordo sul confine fra due tratti. Le coordinate includono il pixel fra celle.
    record Mouth(double top, double bottom, double divider)
    {
        double center() { return (top + bottom) / 2; }
        double lane(int side, double fraction)
        {
            return center() + side * (divider + fraction * (bottom - top - divider)) / 2;
        }
    }

    static Mouth mouth(int first, int last, Road.Kind kind)
    {
        double edge = last == first ? 4 : 3;
        double divider = switch (kind)
        {
            case MOTORWAY -> 10;
            case EXPRESSWAY -> 3;
            default -> 1.4;
        };
        return new Mouth(first * 31 + edge, last * 31 + 30 - edge, divider);
    }

    // Lo stesso quarto di cerchio viene ritagliato nelle celle e nei pixel fra le celle.
    static void bend(GraphicsContext g, Road.Kind kind, Road.Section section, Color traffic,
                     double x, double y, double width, double height)
    {
        Road.Bend bend = section.bend();
        double size = bend.width() * 31;
        double cx = (bend.column() - section.cellColumn()) * 31 + (bend.dx() > 0 ? size : 0) - 0.5;
        double cy = (bend.row() - section.cellRow()) * 31 + (bend.dy() > 0 ? size : 0) - 0.5;
        g.save();
        g.beginPath();
        g.rect(0, 0, width, height);
        g.clip();
        box(g, LAND, 0, 0, width, height);
        g.translate(cx - x, cy - y);
        g.scale(-bend.dx(), -bend.dy());
        g.setLineCap(javafx.scene.shape.StrokeLineCap.BUTT);
        Mouth profile = mouth(0, bend.width() - 1, kind);
        arc(g, SHADE, size / 2, size);
        arc(g, traffic == null ? STREET : traffic, size / 2, profile.bottom() - profile.top());
        Color median = kind == Road.Kind.MOTORWAY ? TREE : kind == Road.Kind.EXPRESSWAY ? SHADE : GOLD;
        arc(g, median, size / 2, profile.divider());
        int lanes = kind == Road.Kind.EXPRESSWAY ? 2 : 3;
        for (int side : new int[]{-1, 1})
        {
            arc(g, WALL, profile.lane(side, 0.96) + 0.5, 0.9);
            if (kind == Road.Kind.MOTORWAY) arc(g, WALL, profile.lane(side, 0) + 0.5, 0.9);
            g.setLineDashes(5, 5);
            for (int lane = 1; lane < lanes; lane++)
                arc(g, WALL, profile.lane(side, (double) lane / lanes) + 0.5, 0.9);
            g.setLineDashes();
        }
        g.restore();
    }

    private static void arc(GraphicsContext g, Color color, double radius, double width)
    {
        g.setLineWidth(width);
        g.setStroke(color);
        g.strokeArc(-radius, -radius, 2 * radius, 2 * radius, 0, -90, javafx.scene.shape.ArcType.OPEN);
    }

    // Ritaglia lo stesso disegno nelle due o tre caselle e nel pixel di giunzione.
    static void wideRoad(GraphicsContext g, Road.Kind kind, Road.Section section, Color traffic,
                         Mouth entry, Mouth exit, boolean seam)
    {
        g.save();
        if (section.axis() == Road.Axis.VERTICAL) g.transform(0, 1, 1, 0, 0, 0);
        g.beginPath();
        g.rect(0, 0, 30, seam ? 1 : 30);
        g.clip();
        g.translate(0, -31 * section.index() - (seam ? 30 : 0));
        Mouth full = mouth(0, section.width() - 1, kind);
        Mouth left = entry == null ? full : entry;
        Mouth right = exit == null ? full : exit;
        double height = section.width() * 31 - 1;
        box(g, SHADE, 0, 0, 30, height);
        band(g, traffic == null ? STREET : traffic, left, right, 1);
        Color median = kind == Road.Kind.MOTORWAY ? TREE : kind == Road.Kind.EXPRESSWAY ? SHADE : GOLD;
        band(g, median, left, right, 0);
        int lanes = kind == Road.Kind.EXPRESSWAY ? 2 : 3;
        g.setLineCap(javafx.scene.shape.StrokeLineCap.BUTT);
        g.setStroke(WALL);
        for (int side : new int[]{-1, 1})
        {
            g.setLineWidth(0.9);
            stripe(g, left, right, side, 0.96);
            if (kind == Road.Kind.MOTORWAY) stripe(g, left, right, side, 0);
            g.setLineDashes(5, 5);
            g.setLineDashOffset(7.5);
            for (int lane = 1; lane < lanes; lane++)
                stripe(g, left, right, side, (double) lane / lanes);
            g.setLineDashes();
        }
        if (entry == null) box(g, SHADE, 0, 0, 2, height);
        if (exit == null) box(g, SHADE, 28, 0, 2, height);
        g.restore();
    }

    private static void band(GraphicsContext g, Color color, Mouth left, Mouth right, double fraction)
    {
        double y1 = left.lane(-1, fraction), y2 = right.lane(-1, fraction);
        double y3 = right.lane(1, fraction), y4 = left.lane(1, fraction);
        g.setFill(color);
        g.beginPath();
        g.moveTo(0, y1);
        g.bezierCurveTo(10, y1, 20, y2, 30, y2);
        g.lineTo(30, y3);
        g.bezierCurveTo(20, y3, 10, y4, 0, y4);
        g.closePath();
        g.fill();
    }

    private static void stripe(GraphicsContext g, Mouth left, Mouth right, int side, double fraction)
    {
        double a = left.lane(side, fraction), b = right.lane(side, fraction);
        g.beginPath();
        g.moveTo(0, a);
        g.bezierCurveTo(10, a, 20, b, 30, b);
        g.stroke();
    }

    // I raccordi longitudinali usano il profilo della strada più stretta.
    static void wideSeam(GraphicsContext g, double x, double y, double gap, boolean horizontal,
                         Road.Section a, Road.Section b, Road.Kind kind, Color traffic)
    {
        int index = a.bend() != null ? b.index() : b.bend() != null ? a.index() : Math.min(a.index(), b.index());
        int width = Math.min(a.width(), b.width());
        Mouth edge = mouth(0, width - 1, kind);
        g.save();
        g.translate(x, y);
        if (!horizontal) g.transform(0, 1, 1, 0, 0, 0);
        box(g, SHADE, 0, 0, gap, 30);
        double start = index == 0 ? 3 : 0;
        double end = index == width - 1 ? 27 : 30;
        box(g, traffic == null ? STREET : traffic, 0, start, gap, end - start);
        double top = Math.max(0, edge.lane(-1, 0) - 31 * index);
        double bottom = Math.min(30, edge.lane(1, 0) - 31 * index);
        if (bottom > top)
            box(g, kind == Road.Kind.MOTORWAY ? TREE : kind == Road.Kind.EXPRESSWAY ? SHADE : GOLD,
                    0, top, gap, bottom - top);
        g.restore();
    }

    // La mezzeria e le corsie seguono le curve. Negli incroci resta libero il centro.
    private static void laneMarkings(GraphicsContext g, Road.Kind kind, RoadShape shape,
                                     boolean north, boolean east, boolean south, boolean west)
    {
        g.save();
        boolean divided = kind == Road.Kind.EXPRESSWAY || kind == Road.Kind.MOTORWAY;
        boolean six = kind == Road.Kind.SIX_LANES || kind == Road.Kind.MOTORWAY;
        Color median = GOLD;
        if (kind == Road.Kind.EXPRESSWAY) median = Color.web("#c2d4e5");
        if (kind == Road.Kind.MOTORWAY) median = Color.web("#195943");

        if (shape == RoadShape.ISOLATED)
        {
            g.beginPath();
            g.rect(4, 4, 22, 22);
            g.clip();
        }
        g.translate(15, 15);
        boolean[] exits = {north, east, south, west};
        for (int side = 0; side < 4; side++, g.rotate(90))
        {
            boolean curve = shape == RoadShape.CURVE;
            if (curve && !exits[(side + 1) % 4]) continue;
            if (!exits[side] && !(shape == RoadShape.ISOLATED && side % 2 == 0)) continue;
            double end = shape == RoadShape.CROSSROADS || shape == RoadShape.T_JUNCTION ? -8 : 0;
            g.setStroke(median);
            g.setLineWidth(divided ? 3.4 : 1.2);
            lane(g, 0, end, curve);
            g.setLineWidth(0.85);
            g.setStroke(WALL);
            if (divided)
            {
                lane(g, -1.7, end, curve);
                lane(g, 1.7, end, curve);
            }
            g.setLineDashes(3, 3);
            int lanes = six ? 3 : 2;
            for (int n = 1; n < lanes; n++)
            {
                double offset = divided ? 1.7 + 9.3 * n / lanes : 11.0 * n / lanes;
                lane(g, offset, end, curve);
                lane(g, -offset, end, curve);
            }
            g.setLineDashes();
        }
        g.restore();
    }

    private static void lane(GraphicsContext g, double offset, double end, boolean curve)
    {
        g.beginPath();
        g.moveTo(offset, -15);
        if (curve) g.quadraticCurveTo(offset, -offset, 15, -offset);
        else g.lineTo(offset, end);
        g.stroke();
    }

    // Il palo resta sul marciapiede. Il braccio porta la luce verso la carreggiata.
    private static void streetLamp(GraphicsContext g, int row, boolean lit)
    {
        g.save();
        if (row % 2 != 0)
        {
            g.translate(30, 30);
            g.scale(-1, -1);
        }
        if (lit)
        {
            g.setFill(LAMP_POOL);
            g.fillOval(0, 0, 22, 22);
            g.setFill(LAMP);
            g.fillOval(0, 0, 12, 12);
            g.setFill(Color.WHITE);
            g.fillOval(4.65, 4.65, 2.7, 2.7);
        }
        else
        {
            g.setFill(MIDNIGHT);
            g.fillOval(0.5, 0.5, 3.5, 3.5);
            g.setStroke(MIDNIGHT);
            g.setLineWidth(1.8);
            g.strokeLine(2, 2, 6, 6);
            g.setStroke(METAL);
            g.setLineWidth(0.8);
            g.strokeLine(2, 1.7, 6, 5.7);
            g.fillOval(4, 4, 4, 4);
            g.setFill(WALL);
            g.fillOval(4.8, 4.8, 2.4, 2.4);
        }
        g.restore();
    }

    // Copre il pixel di separazione tra due caselle stradali realmente collegate.
    static void roadSeam(GraphicsContext g, double x, double y, double gap, boolean horizontal, Coast coast, Color traffic)
    {
        g.setFill(SHADE);
        if (horizontal)
        {
            g.fillRect(x, y, gap, 30);
            g.setFill(traffic == null ? STREET : traffic);
            double top = coast.north ? 0 : 4;
            g.fillRect(x, y + top, gap, (coast.south ? 30 : 26) - top);
        }
        else
        {
            g.fillRect(x, y, 30, gap);
            g.setFill(traffic == null ? STREET : traffic);
            double left = coast.west ? 0 : 4;
            g.fillRect(x + left, y, (coast.east ? 30 : 26) - left, gap);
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
            case FIRE_STATION -> {
                box(g, LIGHT, 20, 5, 5, 5);
                box(g, GOLD, 6, 17, 7, 3);
                box(g, GOLD, 17, 17, 7, 3);
            }
            case PORT -> {
                box(g, LIGHT, 7, 7, 5, 3);
                box(g, GOLD, 9, 15, 2, 3);
            }
            case POLICE_STATION -> star(g, LIGHT);
            case MASONIC_LODGE -> lodgeEye(g);
            case CONSTRUCTION_COMPANY -> box(g, GOLD, 4, 10, 3, 3);
            case POWER_PLANT -> bolt(g, LIGHT);
            case INDUSTRIAL -> windows(g, glow, 7, 19, 6, 3, 1);
            case NUCLEAR_PLANT -> {
                radiationSign(g, GOLD);
                box(g, LIGHT, 19, 21, 3, 2);
                box(g, LIGHT, 24, 21, 3, 2);
            }
            case BANK -> box(g, glow, 6, 22, 18, 2);
            case ROAD -> {
                if (hasLamp(row, column)) streetLamp(g, row, true);
            }
            default -> { }
        }
    }

    // Faro a fasce, lanterna e ancora sulla banchina.
    private static void port(GraphicsContext g)
    {
        Color coral = Color.web("#f35a42");
        polygon(g, MIDNIGHT, 2, 24, 6, 9, 13, 9, 17, 24);
        polygon(g, WALL, 4, 23, 7, 10, 12, 10, 15, 23);
        polygon(g, coral, 6, 14, 7, 11, 12, 11, 13, 14);
        polygon(g, coral, 5, 21, 6, 17, 13, 17, 14, 21);
        box(g, MIDNIGHT, 5, 5, 9, 6);
        box(g, GOLD, 7, 7, 5, 3);
        polygon(g, coral, 3, 6, 9.5, 1, 16, 6);
        box(g, MIDNIGHT, 3, 10, 13, 2);
        box(g, INK, 8, 20, 3, 4);
        box(g, MIDNIGHT, 2, 23, 16, 2);
        g.save();
        g.setStroke(LIGHT);
        g.setLineWidth(1.9);
        g.strokeOval(20, 6, 4, 4);
        g.strokeLine(22, 10, 22, 21);
        g.strokeLine(18, 12, 26, 12);
        g.beginPath();
        g.moveTo(16.5, 16);
        g.quadraticCurveTo(22, 26, 27.5, 16);
        g.stroke();
        polygon(g, LIGHT, 15, 19, 16, 14, 20, 17);
        polygon(g, LIGHT, 24, 17, 28, 14, 29, 19);
        g.setStroke(Color.web("#88ebef"));
        for (int x = 1; x < 27; x += 7) g.strokeArc(x, 24, 7, 3, 180, 180, ArcType.OPEN);
        g.restore();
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

    private static void box(GraphicsContext g, Color fill, double x, double y, double w, double h)
    {
        g.setFill(fill);
        g.fillRect(x, y, w, h);
    }
}
