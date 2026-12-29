package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import model.Stadium;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Lo stadio viene rimosso dal modello all'avvio dello tsunami. Questa copia temporanea
// ne conserva le gradinate finché la cresta non le raggiunge, anche per un colpo di striscio.
final class StadiumFlood extends Canvas
{
    private static final Color SURF = Color.web("#eeffff");
    private static final Color MINT = Color.web("#6bf7ed");
    private static final Color DEEP = Color.web("#006697");
    private static final Color[] SCRAPS = {Color.web("#ef5944"), Color.web("#35597b"),
            Color.web("#eef3df"), Color.web("#1fbbed"), Color.web("#e4ac49")};
    private static final int[] ROWS = {0, 10, 19, 27, 59, 68, 78, 92};
    private record Block(int x, int y, int w, int h, double delay, double turn, double drift) {}
    private final List<Block> blocks = new ArrayList<>();
    private final Image structure;
    private final int dx, dy;
    private final boolean towers;
    private final double contact, span;
    private int carried;
    private boolean started;

    StadiumFlood(double x, double y, int work, String side, int distance, int depth)
    {
        super(92, 92);
        setManaged(false);
        setMouseTransparent(true);
        relocate(x, y);
        dx = side.equals("LEFT") ? 1 : side.equals("RIGHT") ? -1 : 0;
        dy = side.equals("UP") ? 1 : side.equals("DOWN") ? -1 : 0;
        contact = distance == 0 ? 1.34 : distance + 1;
        span = Math.min(3.1, depth + 1.25 - contact);
        towers = work == Stadium.BUILD_TICKS;
        structure = StadiumArt.structure(work);
        var random = new Random(15937);
        for (int i = 1; i < ROWS.length; i++)
        {
            int top = ROWS[i-1], h = ROWS[i] - top;
            for (int left = 0; left < 92;)
            {
                // Il prato resta un pezzo unico. Le due curve e le tribune cedono a settori.
                int w = Math.min(92-left, 9 + random.nextInt(10));
                if (top == 27) w = left == 19 ? 54 : 19;
                double delay = inland(left+w*0.5,top+h*0.5) + random.nextDouble(-4, 4);
                blocks.add(new Block(left, top, w, h, delay, random.nextDouble(-46, 46),
                        random.nextDouble(-7, 7)));
                left += w;
            }
        }
    }

    private double inland(double x, double y) { return 46 + dx*(x-46) + dy*(y-46); }
    private static double unit(double t) { return Math.max(0, Math.min(1, t)); }

    boolean start(double phase)
    {
        if (started || phase < contact) return false;
        started = true;
        return true;
    }

    void draw(double phase, TsunamiWave wave)
    {
        if (!started) return;
        var g = getGraphicsContext2D();
        g.clearRect(0,0,92,92);
        double front = (phase-contact)/span * 92;
        if (front >= 142) return;
        g.save();
        for (Block b : blocks)
        {
            double u = unit((front-b.delay-4)/37);
            if (u == 1) continue;
            double sink = u*u;
            // Il campo si vede sotto l'acqua, senza ruotare come i pezzi di tribuna.
            boolean grass = b.w == 54;
            double shift = grass ? 0 : u*(13 + b.drift*0.6);
            g.save();
            g.translate(b.x+b.w*0.5+dx*shift-dy*b.drift*sink,
                    b.y+b.h*0.5+dy*shift+dx*b.drift*sink);
            if (!grass)
            {
                g.rotate(b.turn*u);
                g.scale(1-0.18*sink,1-0.52*sink);
            }
            g.setGlobalAlpha(1-sink);
            g.drawImage(structure,2*b.x,2*b.y,2*b.w,2*b.h,-b.w*0.5,-b.h*0.5,b.w,b.h);
            if (u > 0)
            {
                g.setGlobalAlpha(0.55*(1-sink)*u);
                g.setFill(DEEP);
                g.fillRect(-b.w*0.5,-b.h*0.5,b.w,b.h);
            }
            g.restore();
        }
        // Coordinate locali con il mare in alto indipendentemente dal lato colpito.
        g.save();
        g.translate(46,46);
        g.transform(dy,-dx,dx,dy,0,0);
        g.translate(-46,-46);
        surge(g,front,phase);
        g.restore();
        if (towers)
        {
            tower(g,9,7,front);
            tower(g,83,7,front);
            tower(g,9,73,front);
            tower(g,83,73,front);
        }
        g.restore();

        // Al riflusso i frammenti proseguono sulla stessa corrente dei veicoli.
        while (carried < 9 && front >= 16 + carried*8)
        {
            int i = carried++;
            Block b = blocks.get((5 + 13*i) % blocks.size());
            double x = getLayoutX()+b.x+b.w*0.5, y = getLayoutY()+b.y+b.h*0.5;
            if (wave.touches(x,y,0,2,2))
                wave.carry(x,y,b.turn,0.94, gc -> fragment(gc,i));
        }
    }

    private void surge(GraphicsContext g, double front, double phase)
    {
        double fade = unit((124-front)/32);
        // Solo la cresta è contornata. Il dorso si confonde con l'onda della città.
        g.beginPath();
        g.moveTo(-3,front);
        for (int x=0; x<=96; x+=4)
            g.lineTo(x,front+3*Math.sin(x*0.19+phase*6)+1.4*Math.cos(x*0.46-phase*7));
        g.setGlobalAlpha(0.88*fade);
        g.setLineWidth(4);
        g.setStroke(MINT);
        g.stroke();
        g.lineTo(96,front-44);
        g.lineTo(-3,front-44);
        g.closePath();
        g.clip();
        for (int i=0; i<8; i++)
        {
            g.setGlobalAlpha((0.42-0.052*i)*fade);
            g.setFill(i == 0 ? MINT : DEEP);
            g.fillRect(0,front-6*i,92,6);
        }
        for (int i=0; i<32; i++)
        {
            double x = (i*37)%92;
            double y = front - (i*17 + phase*21)%46;
            g.setGlobalAlpha(fade*(0.6+0.3*Math.sin(i+phase*6)));
            g.setFill(i%3 == 0 ? SURF : MINT);
            g.fillRoundRect(x,y,1.5,4+i%6,1.5,1.5);
        }
        for (int i=0; i<25; i++)
        {
            double x = i*3.8, y = front - 4 + 2.8*Math.sin(i*0.7+phase*6);
            g.setGlobalAlpha(fade);
            g.setFill(SURF);
            g.fillOval(x-3,y-2,7,4.2+1.6*Math.cos(i+phase*5));
        }
    }

    private void tower(GraphicsContext g, int x, int y, double front)
    {
        double u = unit((front-inland(x,y))/32);
        if (u >= 1) return;
        g.save();
        g.translate(x, y+9);
        g.rotate((dx != 0 ? dx : x < 46 ? 1 : -1)*u*u*100);
        g.setGlobalAlpha(1-u*u);
        StadiumArt.tower(g,0,-9);
        g.restore();
        if (u <= 0) return;
        g.save();
        g.setFill(SURF);
        g.setGlobalAlpha(1-u);
        for (int i=0; i<9; i++)
        {
            double r = i%3 == 0 ? 2 : 1;
            g.fillOval(x+u*21*Math.cos(i*2.4)-r, y+u*16*Math.sin(i*2.4)-24*u*(1-u)-r,2*r,2*r);
        }
        g.restore();
    }

    private static void fragment(GraphicsContext g, int i)
    {
        g.setFill(DEEP);
        g.fillRect(-5,-2,10,5);
        g.setFill(SCRAPS[i%SCRAPS.length]);
        g.fillRect(-4,-2,8,3);
        g.setFill(SURF);
        g.fillRect(-3,-2,3,1);
    }
}
