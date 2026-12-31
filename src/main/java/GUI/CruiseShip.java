package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;


// Nave panoramica. Scafo e ponti vengono dipinti una volta, solo acqua e luci si aggiornano.
final class CruiseShip extends javafx.scene.layout.Pane
{
    static final double ARRIVAL = 14, STAY = 12, AFTER_DOCKING = STAY + 14;
    static final double DEPARTURE = ARRIVAL + STAY, END = ARRIVAL + AFTER_DOCKING;
    private static final Color NAVY = Color.web("#0b2045");
    private static final Color GLASS = Color.web("#196994");
    private static final Color TEAK = Color.web("#e4aa71");
    private static final Color GOLD = Color.web("#ffcd5c");
    private static final Color MINT = Color.web("#54fff2");
    private static final Color CORAL = Color.web("#ff623e");
    private static final Color FOAM = Color.web("#dafdff");
    private static final Color WHITE = Color.web("#fffbed");
    private static final RadialGradient LIGHT = new RadialGradient(0,0,0.5,0.5,0.5,true,CycleMethod.NO_CYCLE,
            new Stop(0,WHITE),new Stop(0.23,GOLD),new Stop(1,Color.TRANSPARENT));
    private final Canvas wash = new Canvas(460, 162);
    private final Canvas hull = new Canvas(460, 162);
    private final Canvas lamps = new Canvas(460, 162);
    private double start = Double.NaN;
    private HarborView harbor;
    private HarborView.Berth port;
    private static final double FINAL_APPROACH = 8;
    private double queueGap;
    private double docking = Double.NaN;
    private boolean announced;
    private Runnable onPlunge = () -> { };
    private boolean splashPending;
    private double wreckAt = Double.NaN;
    private double alongCoast;
    private double wreckOffset;
    private static final double ICE_LIMIT = 0.70;
    private Runnable onDock = () -> { };

    void setOnPlunge(Runnable action) { onPlunge = action; }
    void setOnDock(Runnable action) { onDock = action; }
    private StreetTraffic.Cell pier;
    private CruiseShuttle shuttle;
    StreetTraffic.Cell pier() { return pier; }
    double dockingTime() { return docking; }
    private double width, height, scale, lastPaint;
    private HarborView.Side side;

    CruiseShip()
    {
        setMouseTransparent(true);
        setManaged(false);
        setVisible(false);
        resize(460, 162);
        getChildren().addAll(wash, hull, lamps);
        paintHull(hull.getGraphicsContext2D());
    }

    boolean active() { return !Double.isNaN(start); }
    boolean sinking() { return !Double.isNaN(wreckAt); }

    // Il ghiaccio può essere già presente alla partenza. Attende che entri in scena lo scafo.
    boolean hitIce(double now, double ice)
    {
        if (!active() || sinking() || !isVisible() || ice < ICE_LIMIT) return false;
        double entry = Math.min(0, 155*scale - port.before(width, height));
        if (alongCoast < entry || alongCoast > port.after(width, height)) return false;
        splashPending = true;
        wreckAt = now;
        wreckOffset = alongCoast / port.unit();
        docking = Double.NaN;
        shuttle.clear();
        lastPaint = -1;
        return true;
    }

    void cancel()
    {
        if (shuttle != null) shuttle.clear();
        shuttle = null;
        if (harbor != null) harbor.releaseCruise();
        harbor = null;
        docking = Double.NaN;
        start = Double.NaN;
        wreckAt = Double.NaN;
        hull.setScaleY(1);
        hull.setTranslateY(0);
        hull.setVisible(true);
        pier = null;
        setVisible(false);
    }

    boolean launch(double now, HarborView harbor, CruiseShuttle shuttle)
    {
        if (active()) return false;
        pier = harbor.reserveCruise();
        var dock = harbor.cruiseDock(pier);
        if (dock == null) return false;
        start = now;
        announced = false;
        this.shuttle = shuttle;
        this.harbor = harbor;
        queueGap = harbor.queueGap();
        docking = queueGap == 0 ? now + ARRIVAL : Double.NaN;
        side = dock.side();
        lastPaint = -1;
        return true;
    }

    // L'attesa non consuma il tempo per lo sbarco né quello della navetta.
    void advance(double now)
    {
        if (!active()) return;
        if (sinking())
        {
            double elapsed = now - wreckAt;
            if (elapsed >= CruiseWreck.DURATION) cancel();
            else if (splashPending && elapsed >= CruiseWreck.SPLASH)
            {
                splashPending = false;
                if (elapsed < CruiseWreck.SPLASH + 0.5) onPlunge.run();
            }
            return;
        }
        if (Double.isNaN(docking) && now >= start + ARRIVAL && harbor.berthFree(now))
            docking = now + FINAL_APPROACH;
        if (now >= docking + AFTER_DOCKING)
        {
            // Una navetta in colonna termina la corsa anche dopo la partenza della nave.
            if (shuttle != null && shuttle.onRoad()) shuttle = null;
            cancel();
        }
        else if (!announced && now >= docking)
        {
            announced = true;
            if (now < docking + STAY) onDock.run();
        }
    }

    void update(double now, double w, double h, HarborView.Berth dock)
    {
        if (!active()) return;
        if (dock == null || dock.side() != side)
        {
            // Se il molo sparisce durante il naufragio, termina l'effetto sul posto.
            if (sinking())
            {
                advance(now);
                move(now);
            }
            else cancel();
            return;
        }
        advance(now);
        if (!active()) return;
        port = dock;
        width = w;
        height = h;
        // Sul lato sud la corsia passa fra la costa e i pulsanti di costruzione.
        scale = Math.min(1.05, dock.unit() / (side == HarborView.Side.SOUTH ? 66 : 49));
        setScaleX(scale);
        setScaleY(scale);
        setVisible(true);
        move(now);
    }

    // Frenata progressiva fino alla banchina e ripartenza da fermo.
    static double distance(double age)
    {
        if (age < ARRIVAL) return -Math.pow(1 - age / ARRIVAL, 2);
        if (age > DEPARTURE) return Math.pow((age - DEPARTURE) / (END - DEPARTURE), 2);
        return 0;
    }

    void move(double now)
    {
        if (!isVisible()) return;
        double age = now - start;
        double before = port.before(width,height) + 160*scale;
        double after = port.after(width,height) + 160*scale;
        double along, speed;
        if (sinking())
        {
            along = wreckOffset * port.unit();
            speed = 0;
        }
        else if (queueGap > 0 && (Double.isNaN(docking) || now < docking))
        {
            // Si ferma in fila, mantenendo la prua dietro all'ultima portacontainer.
            double gap = 154*scale + queueGap*port.unit();
            double braking = Math.max(0, 1 - age/ARRIVAL);
            along = -gap - before*braking*braking;
            speed = braking;
            if (!Double.isNaN(docking))
            {
                double remaining = Math.min(1, (docking-now)/FINAL_APPROACH);
                along = -gap*remaining*remaining*(3 - 2*remaining);
                speed = remaining*(1-remaining);
            }
        }
        else
        {
            double d = distance(now - docking + ARRIVAL);
            along = d * (d < 0 ? before : after);
            speed = Math.sqrt(Math.abs(d));
            if (along > 154*scale + port.unit()) harbor.clearChannel();
        }

        // Una sola rotta parallela alla banchina, con il centro dello scafo al pontile.
        alongCoast = along;
        double offshore = (42 + Math.sin(age * 1.7))*scale + 0.46*port.unit();
        double a = Math.toRadians(port.heading());
        double x = port.x() + along * Math.cos(a) + offshore * Math.sin(a);
        double y = port.y() + along * Math.sin(a) - offshore * Math.cos(a);
        setRotate(port.heading() + Math.sin(age * 1.1) * 0.25);
        relocate(x - 230, y - 81);
        if (sinking())
        {
            if (now - lastPaint >= 0.03)
            {
                lastPaint = now;
                CruiseWreck.draw(wash, hull, lamps, now - wreckAt);
            }
            return;
        }
        if (now - lastPaint > 0.064)
        {
            lastPaint = now;
            animate(age, speed);
            if (now >= docking && now < docking + STAY)
                shuttle.gangway(lamps.getGraphicsContext2D(), now, offshore / scale);
        }
    }

    // Per le barche da diporto la corsia libera è quella esterna.
    // La distanza cresce gradualmente già prima di incrociare la prua.
    BoatTraffic.Pose pass(BoatTraffic.Trip trip, BoatTraffic.Pose boat)
    {
        if (!isVisible()) return boat;
        boolean vertical = side == HarborView.Side.EAST || side == HarborView.Side.WEST;
        if (trip.vertical() != vertical || side == HarborView.Side.NORTH
                || vertical && trip.left() != (side == HarborView.Side.WEST)) return boat;
        double dx = boat.x() - (getLayoutX() + 230);
        double dy = boat.y() - (getLayoutY() + 81);
        double gap = Math.abs(vertical ? dy : dx) - 154*scale - 36*boat.scale();
        double t = Math.max(0, Math.min(1, 1 - gap/(200*scale)));
        double sign = vertical && trip.left() ? -1 : 1;
        double height = trip.type() == BoatTraffic.Type.SAIL ? 56 : 40;
        double offset = 55*scale + height*boat.scale() - sign*(vertical ? dx : dy);
        if (offset <= 0 || t == 0) return boat;
        double shift = sign*offset*t*t*(3-2*t);
        return new BoatTraffic.Pose(boat.x() + (vertical ? shift : 0), boat.y() + (vertical ? 0 : shift),
                boat.scale(), boat.tilt());
    }

    private static void box(GraphicsContext g, Color color, double x, double y, double w, double h, double r)
    {
        g.setFill(color);
        g.fillRoundRect(x, y, w, h, r, r);
    }

    private static void paintHull(GraphicsContext g)
    {
        g.translate(230,81);
        g.beginPath();
        g.moveTo(-143,-25);
        g.quadraticCurveTo(-142,-39,-113,-40);
        g.lineTo(72,-40);
        g.bezierCurveTo(112,-40,147,-11,150,0);
        g.bezierCurveTo(147,11,112,40,72,40);
        g.lineTo(-113,40);
        g.quadraticCurveTo(-143,39,-143,25);
        g.closePath();
        g.setFill(NAVY);
        g.fill();
        g.setLineWidth(4);
        g.setStroke(WHITE);
        g.stroke();
        box(g,WHITE,-139,-31,244,62,20);
        box(g,TEAK,-135,-27,233,54,18);
        for (int sign : new int[]{-1,1})
        {
            g.save();
            g.scale(1,sign);
            box(g,GLASS,-124,28,218,6,5);
            for (int i=0;i<38;i++) box(g,WHITE,-119+i*5.5,28,1.4,6,1);
            for (int i=0;i<9;i++)
            {
                double x=-91+i*19;
                box(g,WHITE,x,31,16,6,5);
                box(g,CORAL,x+1,32,14,4,4);
                box(g,GOLD,x+5,32,6,4,2);
            }
            g.setStroke(TEAK);
            g.setLineWidth(3);
            g.strokeLine(99,28,137,3);
            g.restore();
        }
        // Solarium di poppa con piscina a due vasche, sdraio e ombrelloni a spicchi.
        box(g,WHITE,-126,-14,48,28,16);
        box(g,GLASS,-124,-12,44,24,16);
        box(g,MINT,-122,-10,28,20,14);
        box(g,Color.DEEPSKYBLUE,-119,-7,22,14,12);
        g.setFill(MINT);
        g.fillOval(-93,-6,12,12);
        for (int sign : new int[]{-1,1})
        {
            for(int i=0;i<5;i++) box(g,WHITE,-113+i*6,sign*20-3,4,7,2);
            for (int j=0;j<6;j++)
            {
                g.setFill(j%2==0?CORAL:WHITE);
                g.fillArc(-129,sign*19-6,12,12,j*60,60,ArcType.ROUND);
            }
        }
        box(g,NAVY,-72,-23,161,49,17);
        box(g,WHITE,-73,-25,159,47,17);
        box(g,GLASS,-66,-20,144,37,15);
        box(g,FOAM,-62,-17,136,30,13);
        // Fumaioli gemelli, prese d'aria, radar e plancia vetrata.
        for(int x : new int[]{-50,-15})
        {
            box(g,GLASS,x+3,-9,24,21,9);
            box(g,CORAL,x,-11,24,20,9);
            box(g,GOLD,x+6,-11,5,20,2);
            box(g,NAVY,x+3,-8,17,14,7);
            for(int j=0;j<3;j++) box(g,GLASS,x+6+j*5,-6,2,10,2);
        }
        for(int i=0;i<6;i++) box(g,GLASS,16+i*3,-10,1.5,17,1);
        for(int sign : new int[]{-1,1})
        {
            g.setFill(GLASS);
            g.fillOval(42,sign*9-5,13,13);
            g.setFill(WHITE);
            g.fillOval(40,sign*9-7,13,13);
        }
        box(g,NAVY,77,-32,18,64,15);
        box(g,MINT,84,-29,7,58,8);
        box(g,WHITE,75,-28,11,56,9);
        for(int i=-2;i<=2;i++) box(g,NAVY,85,10*i,6,2,1);
        g.setFill(GLASS);
        g.fillOval(99,-13,26,26);
        g.setStroke(WHITE);
        g.setLineWidth(1.7);
        g.strokeOval(101,-11,22,22);
        g.strokeLine(107,-6,107,6);
        g.strokeLine(117,-6,117,6);
        g.strokeLine(107,0,117,0);
        g.setFill(GOLD);
        g.fillOval(131,-3,6,6);
    }

    private void animate(double age, double speed)
    {
        var water = wash.getGraphicsContext2D();
        var g = lamps.getGraphicsContext2D();
        for (var layer : new GraphicsContext[]{water,g})
        {
            layer.clearRect(0,0,460,layer.getCanvas().getHeight());
            layer.save();
            layer.translate(230,81);
        }
        water.setFill(Color.rgb(4,27,64,0.35));
        water.fillRoundRect(-146,-39,280,90,75,75);
        water.setLineCap(StrokeLineCap.ROUND);
        for (int sign : new int[]{-1,1})
        {
            for(int i=0;i<32;i++)
            {
                double t = (i*0.618 + age*(0.1+speed*0.28))%1;
                double x = 150 - 369*t;
                double y = sign*(43 + 6*Math.sin(i*17) + 23*t*speed - Math.max(0,x-78)*0.46);
                water.setGlobalAlpha((0.26+speed*0.66)*Math.sin(t*Math.PI));
                water.setLineWidth(1+i%3);
                water.setStroke(i%3==0 ? MINT : FOAM);
                water.strokeLine(x,y,x-5-10*speed,y+sign*2);
            }
            for(int i=0;i<24;i++)
            {
                double x=-122+i*10;
                g.setGlobalAlpha(0.65+0.35*Math.cos(i*0.5-age*3));
                g.setFill(LIGHT);
                g.fillOval(x-5,sign*38-5,10,10);
                g.setFill(WHITE);
                g.fillOval(x-1.6,sign*38-1.6,3.2,3.2);
                water.setFill(GOLD);
                water.setGlobalAlpha(0.2+0.12*Math.sin(age*3+i));
                water.fillRoundRect(x-3,sign*(47+4*Math.sin(i+age*2)),7,2.4,2,2);
            }
            g.setGlobalAlpha(1);
            g.setFill(sign==1 ? Color.LIME : CORAL);
            g.fillOval(80,sign*32-3,6,6);
        }
        for(int i=0;i<9;i++)
        {
            double u=(i/9.0 + age*0.33)%1;
            double size=6+14*u;
            g.setGlobalAlpha(0.43*(1-u));
            g.setFill(FOAM);
            g.fillOval(-43-u*(50+speed*47),-5-18*u+4*Math.sin(i+age),size,size);
        }
        g.setGlobalAlpha(0.72);
        g.setFill(WHITE);
        for (int i=0;i<4;i++) g.fillRect(-116+Math.sin(age*3+i)*3,i*3-5,8,1);
        g.setGlobalAlpha(0.55+0.45*Math.sin(age*5));
        g.setFill(LIGHT);
        g.fillOval(121,-14,28,28);
        g.restore();
        water.restore();
    }
}
