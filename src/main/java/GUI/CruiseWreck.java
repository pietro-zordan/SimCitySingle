package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

// Vista dall'alto. L'asse x segue la prua, il lato positivo di y guarda il molo.
final class CruiseWreck
{
    static final double SPLASH = 1.42;
    static final double DURATION = 5.6;
    private static final Color NAVY = Color.web("#102747");
    private static final Color FOAM = Color.web("#eaffff");
    private static final Color ICE = Color.web("#91e6ff");
    private static final Color RED = Color.web("#ff6248");
    private static final Color SEA = Color.web("#09699a");
    private static final LinearGradient KEEL = new LinearGradient(0,0,0,1,true, CycleMethod.NO_CYCLE,
            new Stop(0,Color.web("#661d33")), new Stop(0.45, RED),
            new Stop(0.55,Color.web("#ff9261")), new Stop(1,Color.web("#8f2235")));

    private static double smooth(double t)
    {
        t = Math.max(0, Math.min(1, t));
        return t*t*(3-2*t);
    }

    // Riusa i tre livelli della nave. Il ponte si inclina, lasciando visibili fiancata e carena.
    static void draw(Canvas wash, Canvas deck, Canvas lamps, double t)
    {
        double angle = Math.PI * (0.12*smooth(t/0.55) + 0.88*smooth((t-0.65)/1.65));
        if (t > 2.3) angle += 0.18*Math.sin(7*(t-2.3))*Math.exp(-2*(t-2.3));
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double sink = smooth((t-2.65)/1.85);
        deck.setVisible(cos > 0);
        deck.setScaleY(Math.max(0, cos));
        deck.setTranslateY(-20*sin);

        var water = wash.getGraphicsContext2D();
        var spray = lamps.getGraphicsContext2D();
        water.clearRect(0,0,460,162);
        spray.clearRect(0,0,460,162);
        water.save();
        spray.save();
        water.translate(230,81);
        spray.translate(230,81);
        water.setGlobalAlpha(0.42*(1-sink));
        water.setFill(SEA);
        water.fillOval(-157,-46,315,95);
        water.setGlobalAlpha(1);
        if (sin > 0.01) side(water, cos, sin);
        if (cos < 0 && sink < 1) underside(water, cos, sin, sink);
        spray.setLineCap(StrokeLineCap.ROUND);
        fragments(spray,t);
        splash(spray,t-SPLASH, -24);
        splash(spray,t-2.08, 12);
        bubbles(spray,t);
        water.restore();
        spray.restore();
    }

    private static void side(GraphicsContext g, double cos, double sin)
    {
        g.save();
        g.translate(0,40*cos - 20*sin);
        // A inizio rollio la fiancata segue il profilo affusolato della prua.
        double bow = 78 + 72*sin;
        g.scale(1,sin);
        g.setFill(NAVY);
        g.beginPath();
        g.moveTo(-143,-2);
        g.lineTo(bow,-2);
        g.lineTo(bow-23,33);
        g.quadraticCurveTo(121,41,95,41);
        g.lineTo(-117,41);
        g.quadraticCurveTo(-140,38,-143,0);
        g.fill();
        g.setFill(FOAM);
        g.fillRoundRect(-142,-2,bow+139,13,6,6);
        for (int i=0; i<28 && -128+i*10 < bow-3; i++)
        {
            g.setFill(NAVY);
            g.fillRoundRect(-135+i*10,1,7,6,2,2);
            g.setFill(Color.GOLD);
            g.fillOval(-129+i*9,16,4,4);
        }
        g.setFill(RED);
        g.fillRoundRect(-132,27,bow+107,10,9,9);
        g.restore();
    }

    // La prua si immerge per prima. Il bordo dell'acqua attraversa la chiglia fino alle eliche.
    private static void underside(GraphicsContext g, double cos, double sin, double sink)
    {
        g.save();
        g.setGlobalAlpha(1-0.78*sink);
        g.translate(0,20*sin);
        g.scale(1,-cos);
        g.beginPath();
        double edge = 160-320*sink;
        g.moveTo(-160,-45);
        for (int y=-45; y<=45; y+=3)
            g.lineTo(edge+5*Math.sin(0.25*y+12*sink),y);
        g.lineTo(-160,45);
        g.closePath();
        g.clip();
        g.beginPath();
        g.moveTo(-134,-24);
        g.quadraticCurveTo(-133,-35,-98,-35);
        g.lineTo(73,-35);
        g.quadraticCurveTo(110,-34,144,0);
        g.quadraticCurveTo(110,34,73,35);
        g.lineTo(-98,35);
        g.quadraticCurveTo(-133,35,-134,24);
        g.closePath();
        g.setFill(KEEL);
        g.fill();
        g.setStroke(NAVY);
        g.setLineWidth(4);
        g.stroke();
        g.setFill(NAVY);
        g.fillRoundRect(-133,-3,260,6,5,5);
        for (int sign : new int[]{-1,1})
        {
            g.fillRoundRect(-96,sign*21-1,177,3,3,3);
            g.setFill(Color.GOLD);
            g.fillRoundRect(-140,sign*16-2,36,4,3,3);
            g.fillOval(-142,sign*16-8,7,16);
            g.setFill(NAVY);
        }
        g.restore();
    }

    private static void fragments(GraphicsContext g, double t)
    {
        for (int i=0; i<24; i++)
        {
            double age = t - (i%6)*0.065;
            if (age < 0) continue;
            double drift = 1-Math.exp(-1.5*age);
            g.save();
            g.translate(-118+11*i+Math.sin(i*17)*32*drift, 31+(8+i%5*4)*drift+3*Math.sin(t*4+i));
            g.rotate(i*137+drift*120);
            g.scale(0.45+i%4*0.19,0.45+i%4*0.19);
            g.setGlobalAlpha(smooth(age/0.15)*smooth((DURATION-t)/1.2));
            g.setFill(ICE);
            g.fillPolygon(new double[]{-11,-4,12,8,-6},new double[]{-3,-10,-4,7,10},5);
            g.setFill(FOAM);
            g.fillPolygon(new double[]{-11,-4,12,1},new double[]{-3,-10,-4,3},4);
            g.restore();
        }
    }

    private static void splash(GraphicsContext g, double age, double y)
    {
        if (age < 0 || age > 1.65) return;
        for (int i=0; i<86; i++)
        {
            double u = (age - 0.32*Math.abs(Math.sin(i*21)))/(0.68+0.12*(i%6));
            if (u < 0 || u > 1) continue;
            double x = -139+i*3.3+23*u*Math.cos(i*13);
            double distance = (i%2==0 ? 1 : -1)*(18+30*Math.abs(Math.cos(i*7)));
            double dy = distance*(2*u-u*u);
            g.setGlobalAlpha(0.95*(1-u*u));
            g.setStroke(i%3==0 ? ICE : FOAM);
            g.setLineWidth((5+i%7)*(1-u)+1);
            g.strokeLine(x,y+dy,x+6*(1-u),y+dy*(0.6+0.4*u));
        }
    }

    private static void bubbles(GraphicsContext g, double t)
    {
        if (t < 2.6) return;
        // Anelli che si allargano dietro la prua e poi dietro la poppa.
        for (int i=0; i<4; i++)
        {
            double u = (t-2.85-i*0.36)/1.65;
            if (u < 0 || u > 1) continue;
            double radius = 15+55*u;
            g.setGlobalAlpha(0.7*Math.sin(Math.PI*u));
            g.setStroke(FOAM);
            g.setLineWidth(2.4-1.5*u);
            g.strokeOval(105-70*i-radius,-radius*0.72,2*radius,1.44*radius);
        }
        for (int i=0; i<90; i++)
        {
            double u = (t-2.65-i*0.018-0.26*Math.sin(i*3))/1.08;
            if (u < 0 || u > 1) continue;
            double x = 152-304*smooth(i/90.0)+Math.sin(i)*17;
            double y = Math.sin(17*i)*(30+19*u);
            double r = (3+i%8)*(0.4+u);
            g.setStroke(FOAM);
            g.setLineWidth(1.8);
            g.setGlobalAlpha((1-u)*smooth((DURATION-t)/0.6));
            g.strokeOval(x-r,y-r,2*r,2*r);
        }
        for (int i=0; i<3; i++)
        {
            g.save();
            g.translate(-105+97*i+5*Math.sin(t*3+i), 27*Math.cos(i*4+t));
            g.rotate(30*t+120*i);
            g.setGlobalAlpha(smooth((t-2.6)/0.6)*smooth((DURATION-t)/0.9));
            g.setLineWidth(5);
            g.setLineCap(StrokeLineCap.BUTT);
            for (int j=0; j<8; j++)
            {
                g.setStroke(j%2==0 ? RED : FOAM);
                g.strokeArc(-7,-7,14,14,j*45,46, ArcType.OPEN);
            }
            g.restore();
        }
    }
}
