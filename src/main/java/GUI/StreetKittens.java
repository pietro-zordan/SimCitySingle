package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import javafx.geometry.Bounds;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

// Due gattini sullo stesso tratto libero. Tutti i movimenti seguono l'orologio della città.
final class StreetKittens
{
    static final double DURATION = 11.6;
    // In una corsia da 15 px il corpo occupa circa 10 px, esclusa la coda.
    private static final double SCALE = 0.4;
    private static final Color INK = Color.web("#172034");
    private static final Color CREAM = Color.web("#fff7df");
    private static final Color ROSE = Color.web("#ff7896");
    private static final Color GOLD = Color.web("#ffac3e");
    private static final Color STRIPE = Color.web("#ce521b");
    private static final Color STORM = Color.web("#596782");
    private static final Color YARN = Color.web("#ff477b");
    private static final Color MINT = Color.web("#48f9dc");
    private static final Color SHADOW = Color.rgb(10, 22, 38, 0.48);
    private final StreetTraffic traffic;
    private List<Cell> lane = List.of();
    private double start;
    private boolean vertical;

    StreetKittens(StreetTraffic traffic) { this.traffic = traffic; }
    boolean active() { return !lane.isEmpty(); }

    boolean launch(double now, Bounds view)
    {
        if (active() || traffic.chase() != null) return false;
        int choices = 0;
        for (Cell center : traffic.streets())
        {
            if (!traffic.availableForTruck(center)) continue;
            for (Direction side : List.of(Direction.EAST, Direction.SOUTH))
            {
                Cell first = center.next(side.opposite());
                Cell last = center.next(side);
                if (!view.contains(first.column()*31+1, first.row()*31+1)
                        || !view.contains(last.column()*31+29, last.row()*31+29)) continue;
                if (!traffic.availableForTruck(first) || !traffic.availableForTruck(last)) continue;
                if (ThreadLocalRandom.current().nextInt(++choices) == 0)
                {
                    lane = List.of(first, center, last);
                    vertical = side == Direction.SOUTH;
                }
            }
        }
        if (!active()) return false;
        traffic.deliveries.addAll(lane);
        start = now;
        return true;
    }

    void clear()
    {
        if (!active()) return;
        traffic.deliveries.removeAll(lane);
        lane = List.of();
    }

    void advance(double now)
    {
        if (active() && (now-start >= DURATION || !traffic.deliveries.containsAll(lane))) clear();
    }

    private static double ease(double u)
    {
        u = Math.max(0, Math.min(1, u));
        return u*u*(3-2*u);
    }

    void draw(GraphicsContext g, double now)
    {
        if (!active()) return;
        Cell center = lane.get(1);
        double t = now - start;
        double fade = ease(t/0.55) * ease((DURATION-t)/0.55);
        double cuddle = ease((t-6.1)/1.4) * ease((10.6-t)/0.8);
        double run = 1 - ease(t/1.1) + ease((t-10.4)/1.2);
        // Il gomitolo rimbalza quattro volte, poi rotola accanto alla coppia.
        double play = Math.min(4, Math.max(0, (t-1.25)/1.16));
        double pass = -Math.cos(Math.PI * play);
        double bounce = Math.abs(Math.sin(Math.PI * play));
        double aside = ease((t-5.9)/1.15);
        g.save();
        g.translate(center.column()*31+15, center.row()*31+15);
        g.scale(SCALE, SCALE);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setGlobalAlpha(fade);
        for (int sign = -1; sign <= 1; sign += 2)
        {
            double tap = ease((sign*pass-0.65)/0.35) * (1-aside);
            double distance = 34 + 25*run - 5*tap - (vertical ? 22 : 20.5)*cuddle;
            double hop = 3.4*Math.abs(Math.sin(play*Math.PI + sign*0.43))*(1-aside)
                    + run*2*Math.abs(Math.sin(t*8));
            g.save();
            g.translate(vertical ? sign*(2 + 3*cuddle) : sign*distance, vertical ? sign*distance : 0);
            g.scale(-sign, 1);
            g.setFill(SHADOW);
            g.fillOval(-13, 8, 25, 6);
            g.translate(0, -hop + 1.5);
            // Anche sulle strade verticali i musi restano diritti.
            kitten(g, sign < 0, t + sign*0.47, tap, cuddle, sign, vertical);
            g.restore();
        }
        double along = pass*14 - 26*aside;
        double across = 8 - 7*bounce + 1.8*aside;
        g.save();
        if (vertical) g.translate(-pass*(across+4) + 6*aside, (pass*20+2)*(1-aside));
        else g.translate(along, across);
        g.scale(1.23,1.23);
        yarn(g, along*0.27);
        g.restore();
        for (int i = 0; i < 3; i++)
        {
            double age = (t-7.15-i*0.64)/1.55;
            if (age <= 0 || age >= 1) continue;
            g.save();
            g.translate(7*Math.sin(4*age+i*3), (vertical ? -28 : -11) - 16*age);
            double s = 1.15*Math.sin(Math.PI*age);
            g.scale(s,s);
            path(g, YARN, 1.35, "M0 5 C-15 -4 -4 -9 0 -4 C4 -9 15 -4 0 5 Z");
            g.setFill(CREAM);
            g.fillOval(-4.3,-4.3,2,1.8);
            g.restore();
        }
        g.restore();
    }

    private static void kitten(GraphicsContext g, boolean tabby, double t, double tap,
                               double cuddle, int sign, boolean vertical)
    {
        Color fur = tabby ? GOLD : STORM;
        Color marking = tabby ? STRIPE : INK;
        double wag = Math.sin(t*4);
        g.setStroke(INK);
        // Coda arricciata con la punta bianca.
        g.beginPath();
        g.moveTo(-6, 8);
        g.bezierCurveTo(-15, 11, -18, 5, -17+3*wag, -1+2*wag);
        g.bezierCurveTo(-15+3*wag, -6, -21+2*wag, -8, -21+2*wag, -4);
        g.setLineWidth(6.7); g.stroke();
        g.setStroke(fur); g.setLineWidth(4); g.stroke();
        g.setFill(CREAM);
        g.fillOval(-23+2*wag, -6, 4.3, 4.3);
        path(g, fur, 1.7, "M-11 8 Q-14 -1 -4 -5 Q6 -5 7 9 Q1 14 -11 8 Z");
        path(g, marking, 0, "M-11 2 L-6 4 L-11 5 Z M-10 6 L-6 7 L-9 9 Z");
        path(g, CREAM, 0, "M-4 3 Q2 5 6 2 L6 10 L-3 10 Z");
        g.setFill(CREAM); g.setStroke(INK); g.setLineWidth(1.3);
        g.fillOval(-11,7,8,5); g.strokeOval(-11,7,8,5);
        g.fillOval(-2,7,7,5); g.strokeOval(-2,7,7,5);
        g.setFill(tabby ? MINT : ROSE);
        g.fillRoundRect(-4, 3, 11, 3, 2, 2);
        g.setFill(Color.GOLD); g.fillOval(1,4,3.3,3.3);
        g.save();
        g.translate(3 + 0.8*cuddle, -4 + 0.65*Math.sin(3*t) + tap - (vertical ? sign*2.7*cuddle : 0));
        g.rotate(4*wag + tap*8 + cuddle*(vertical ? sign*12 : -9));
        path(g, fur, 2.2, "M-10 -2 L-10 -13 L-3 -7 Q0 -8 3 -7 L10 -13 L10 -2 Q14 8 0 9 Q-14 8 -10 -2 Z");
        path(g, ROSE, 0, "M-8.6 -8.5 L-4 -6 L-8 -3 Z M8.6 -8.5 L4 -6 L8 -3 Z");
        if (tabby)
            path(g, STRIPE, 0, "M-5 -6 L-3.1 -2 L-2 -6 Z M-1.4 -6.8 L0 -1 L1.6 -6.8 Z M3 -6 L4 -2 L6 -6 Z");
        else
            path(g, CREAM, 0, "M-1 -6 Q1 -1 -4 3 L6 4 Q2 0 2 -6 Z");
        g.setFill(CREAM);
        g.fillOval(-6,1,14,7);
        boolean closed = cuddle > 0.8 || Math.cos(t*2.7) > 0.995;
        for (int side : new int[]{-1, 1})
        {
            double x = 1 + side*4.85;
            g.setStroke(INK);
            if (closed)
            {
                g.setLineWidth(1.7);
                g.beginPath(); g.moveTo(x-2,0); g.quadraticCurveTo(x,-2.5,x+2,0); g.stroke();
            }
            else
            {
                g.setFill(INK); g.fillOval(x-2.6,-3.6,5.7,6.3);
                g.setFill(tabby ? MINT : Color.GOLD); g.fillOval(x-1.2,0.2,2.7,1.9);
                g.setFill(Color.WHITE); g.fillOval(x-1.6,-3.3,2.7,2.7);
            }
            g.setFill(ROSE); g.fillOval(x-1.5,2.6,3.5,1.6);
            g.setStroke(CREAM); g.setLineWidth(1.6);
            g.strokeLine(side*7,3,side*13,1.7);
            g.strokeLine(side*7,4,side*12,5.6);
        }
        path(g, ROSE, 0.8, "M-0.6 2 L2.8 2 L1 4 Z");
        g.setStroke(INK); g.setLineWidth(1);
        g.beginPath(); g.moveTo(-1.6,4.4); g.quadraticCurveTo(0,6,1,4);
        g.quadraticCurveTo(2.5,6,3.7,4.4); g.stroke();
        g.restore();
        g.setFill(CREAM); g.setStroke(INK); g.setLineWidth(1.25);
        double x = 4+tap*6, y = 7-tap*2;
        if (vertical && sign > 0) y -= 10*tap;
        g.fillOval(x,y,6,5); g.strokeOval(x,y,6,5);
    }

    private static void yarn(GraphicsContext g, double angle)
    {
        g.setStroke(ROSE); g.setLineWidth(1.5);
        g.beginPath(); g.moveTo(0,2); g.bezierCurveTo(5,7,8,0,10,3); g.stroke();
        g.rotate(angle);
        g.setFill(YARN); g.setStroke(INK); g.setLineWidth(1.2);
        g.fillOval(-4.6,-4.6,9.2,9.2); g.strokeOval(-4.6,-4.6,9.2,9.2);
        g.setStroke(CREAM); g.setLineWidth(1);
        g.beginPath(); g.moveTo(-3,-2); g.quadraticCurveTo(0,-2,3,2);
        g.moveTo(-3,0); g.quadraticCurveTo(0,0,1.5,3); g.stroke();
    }

    private static void path(GraphicsContext g, Color color, double width, String shape)
    {
        g.beginPath(); g.appendSVGPath(shape); g.setFill(color); g.fill();
        if (width > 0)
        {
            g.setStroke(INK); g.setLineWidth(width); g.stroke();
        }
    }
}
