package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import model.ExplosionInfo;
import model.Stadium;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Pezzi della copertura e delle gradinate, nelle coordinate del campo 92 × 92.
final class StadiumCollapse
{
    private static final Color ASH = Color.web("#494056");
    private static final Color DUST = Color.web("#cebfa9");
    private static final Color[] DEBRIS = {Color.web("#dce8df"), Color.web("#555b68"),
            Color.web("#7991a2"), Color.web("#162d47"), Color.web("#baaf9f")};
    private static final int[] FLOORS = {0, 10, 17, 26, 40, 53, 61, 70, 77, 85, 92};
    private record Piece(int x, int y, int w, int h, double delay, double dx, double dy, double spin) { }
    private record Chip(double x, double y, double dx, double dy, double delay, double size, Color paint) { }
    private final List<Piece> sections = new ArrayList<>();
    private final List<Chip> chips = new ArrayList<>();
    private final Image building;
    private final boolean towers;
    final double dx, dy;

    StadiumCollapse(ExplosionInfo blast)
    {
        var hit = blast.stadiumHit();
        double distance = Math.hypot(hit.column()-blast.getColumn(), hit.row()-blast.getRow());
        dx = (hit.column()-blast.getColumn())/distance;
        dy = (hit.row()-blast.getRow())/distance;
        towers = hit.work() == Stadium.BUILD_TICKS;
        building = StadiumArt.structure(hit.work());
        Random random = new Random(hit.row()*731L + hit.column());
        for (int i=1; i<FLOORS.length; i++)
        {
            int y = FLOORS[i-1], h = FLOORS[i]-y;
            for (int x=0; x<92;)
            {
                int w = Math.min(92-x, 10+random.nextInt(14));
                double cx = x+w*0.5, cy = y+h*0.5;
                double start = delay(cx,cy) + random.nextDouble()*0.13;
                double push = 4+random.nextDouble()*10;
                sections.add(new Piece(x,y,w,h,start,dx*push+(46-cx)*0.27,dy*push+(46-cy)*0.25,
                        random.nextDouble(-67,67)));
                for (int k=0; k<2; k++)
                {
                    double speed = random.nextDouble(6,23);
                    chips.add(new Chip(cx,cy,dx*speed+random.nextDouble(-14,14),
                            dy*speed+random.nextDouble(-12,12),start,random.nextDouble(1,4.2),
                            DEBRIS[random.nextInt(DEBRIS.length)]));
                }
                x += w;
            }
        }
    }

    double delay(double x, double y)
    {
        return Math.max(0, 0.39 + ((x-46)*dx+(y-46)*dy)*0.008);
    }

    private static double unit(double t) { return Math.max(0,Math.min(1,t)); }

    void draw(GraphicsContext g, double t)
    {
        g.save();
        double alpha = g.getGlobalAlpha();
        // Terra annerita sotto le gradinate. Il bordo frastagliato rimane all'interno del lotto.
        g.setFill(ASH);
        g.beginPath();
        g.moveTo(6,6);
        for (int side=0; side<4; side++)
        {
            for (int i=1; i<=16; i++)
            {
                double x = 6 + i*5;
                double y = 2 + (i*13 + side*17)%9;
                switch (side)
                {
                    case 0 -> g.lineTo(x,y);
                    case 1 -> g.lineTo(92-y,x);
                    case 2 -> g.lineTo(92-x,92-y);
                    case 3 -> g.lineTo(y,92-x);
                }
            }
        }
        g.closePath();
        g.fill();
        g.setGlobalAlpha(alpha*0.52);
        for (Chip c : chips)
        {
            g.setFill(c.paint);
            g.fillRect(c.x+c.dx*0.51, c.y+c.dy*0.42, c.size*0.6,c.size*0.4);
        }
        g.setGlobalAlpha(alpha);
        for (Piece p : sections)
        {
            double u = unit((t-p.delay)/0.82);
            double fall = u*u;
            double height = 22*u*(1-u);
            double scale = 1-0.37*fall;
            g.save();
            g.translate(p.x+p.w*0.5+p.dx*fall, p.y+p.h*0.5+p.dy*fall-height);
            g.rotate(p.spin*fall);
            g.scale(scale,1-0.6*fall);
            g.setGlobalAlpha(alpha*(1-0.43*fall));
            double ratio = building.getWidth()/92;
            g.drawImage(building,p.x*ratio,p.y*ratio,p.w*ratio,p.h*ratio,
                    -p.w*0.5,-p.h*0.5,p.w,p.h);
            g.restore();
        }
        for (int i=0; i<chips.size(); i++)
        {
            Chip c = chips.get(i);
            double age = t-c.delay;
            if (age <= 0) continue;
            double u = unit(age/(0.6+0.07*(i%7)));
            double height = (10+i%18)*4*u*(1-u);
            double x = c.x+c.dx*u, y = c.y+c.dy*u;
            g.save();
            g.translate(x,y-height);
            g.rotate(u*(i%2 == 0 ? 295 : -247));
            g.setFill(ASH);
            g.fillRect(-c.size/2,0,c.size,c.size*0.9);
            g.setFill(c.paint);
            g.fillRect(-c.size/2,-0.5,c.size,c.size*0.58);
            g.restore();
        }
        if (towers)
        {
            fall(g,9,7,t-delay(9,7));
            fall(g,83,7,t-delay(83,7));
            fall(g,9,73,t-delay(9,73));
            fall(g,83,73,t-delay(83,73));
        }

        // Le nuvole di polvere partono dai singoli settori quando toccano terra.
        for (int i=0; i<sections.size(); i+=2)
        {
            Piece p = sections.get(i);
            double u = (t-p.delay-0.42)/1.1;
            if (u<=0 || u>=1) continue;
            double radius = 4+u*(8+i%6);
            g.setGlobalAlpha(alpha*1.85*u*(1-u));
            g.setFill(i%4==0 ? DUST : Color.LIGHTGRAY);
            g.fillOval(p.x+p.dx*u-radius/2, p.y+p.dy*u-13*u, 2*radius, radius*1.4);
        }
        g.restore();
    }

    private void fall(GraphicsContext g, int x, int y, double age)
    {
        double u = unit(age/0.8);
        double sign = Math.abs(dx)>0.25 ? Math.signum(dx) : (x<46 ? 1 : -1);
        double bounce = unit((age-0.8)/0.32);
        g.save();
        g.translate(x+dx*6*bounce,y+10+dy*6*bounce-2*Math.sin(Math.PI*bounce));
        g.rotate(sign*((93+dy*32)*u*u-12*Math.sin(Math.PI*bounce)));
        StadiumArt.tower(g,0,-10);
        if (u>0.15 && u<0.92)
        {
            g.setFill(Color.GOLD);
            for (int k=0; k<7; k++)
                g.fillRect(11*Math.cos(4*k)*u, -10+12*Math.sin(4*k)*u, 1.2, 1.2);
        }
        g.restore();
    }
}
