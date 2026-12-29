package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.FootballMatch;
import java.util.ArrayList;
import java.util.List;

// Una sola sequenza sullo stadio originale. Campo e tribune rimangono visibili fino al crollo.
final class StadiumImpact extends Canvas
{
    static final int DURATION = 4100;
    private static final Color INK = Color.web("#210f24");
    private static final Color EDGE = Color.web("#540b22");
    private static final Color BLOOD = Color.web("#ac0829");
    private static final Color RED = Color.web("#ec1e32");
    private static final Color GLEAM = Color.web("#ff7972");
    private static final Color GOLD = Color.web("#ffce39");
    private static final double MARGIN = 30;
    private double elapsed = -1;
    private Play held;
    private final List<Runner> team = new ArrayList<>(10);
    private final double hitX, hitY;
    private double ballX, ballY;
    private record Runner(double x, double y, Color shirt, double dx, double dy, double delay) { }
    record Play(double time, FootballMatch game) { }

    StadiumImpact(int row, int column, double left, double top)
    {
        super(92 + 2*MARGIN, 92 + 2*MARGIN);
        setManaged(false);
        setMouseTransparent(true);
        relocate(left-MARGIN, top-MARGIN);
        hitX = 15 + column*31;
        hitY = 15 + row*31;
    }

    // Se Next Tick ha appena chiuso la partita, i giocatori restano sul campo durante il volo.
    void hold(Play play)
    {
        held = play;
        MatchArt.draw(getGraphicsContext2D(), MARGIN, MARGIN, play.time(), play.game());
    }

    void strike(Play play)
    {
        boolean mirror = play.game().away((int) (play.time() / MatchArt.ATTACK));
        var shot = MatchArt.positions(play.time(), play.game(), (x, y, shirt) ->
        {
            double px = mirror ? 92 - x : x;
            double distance = Math.hypot(px-hitX, y-hitY);
            int i = team.size();
            double angle = Math.atan2(y-hitY, px-hitX) + 0.48*Math.sin(13.7*i);
            double power = 21 + 11*Math.cos(4.4*i) + 10*Math.exp(-distance/24);
            team.add(new Runner(px,y,shirt,Math.cos(angle)*power,Math.sin(angle)*power,distance/250));
        });
        ballX = mirror ? 92 - shot.ball().getX() : shot.ball().getX();
        ballY = shot.ball().getY() - shot.height();
    }

    private static double unit(double t) { return Math.min(1, Math.max(0, t)); }

    void draw(double t)
    {
        elapsed = t;
        setOpacity(1-unit((t-3.55)/0.55));
        var g = getGraphicsContext2D();
        g.clearRect(0,0,getWidth(),getHeight());
        paint(g, t);
    }

    void drawZoom(GraphicsContext g)
    {
        g.save();
        g.translate(getLayoutX(), getLayoutY());
        if (elapsed >= 0)
        {
            g.setGlobalAlpha(getOpacity());
            paint(g, elapsed);
        }
        else if (held != null) MatchArt.draw(g, MARGIN, MARGIN, held.time(), held.game());
        g.restore();
    }

    private void paint(GraphicsContext g, double t)
    {
        g.save();
        g.translate(MARGIN, MARGIN);
        double spread = 1 - Math.pow(1-unit((t-0.18)/2.25),3);
        // Il bordo è irregolare e resta stabile fra i fotogrammi.
        if (spread > 0)
        {
            g.save();
            g.setGlobalAlpha(g.getGlobalAlpha()*0.9*spread);
            double cx = 46 + (hitX-46)*(1-spread);
            double cy = 44 + (hitY-44)*(1-spread);
            pool(g, cx, cy, 39*spread, 5);
            g.setFill(RED);
            for (int i=0;i<17;i++)
            {
                double a = i*2.4;
                double x = cx + spread*Math.cos(a)*(33+8*Math.sin(i*42));
                double y = cy + spread*Math.sin(a)*(27+9*Math.cos(i*13));
                g.fillOval(x-1.6,y-1.2,3.2,2.4);
            }
            g.restore();
        }
        int index = 0;
        for (Runner runner : team) toss(g,runner, index++, t-runner.delay());
        // Il pallone rimbalza due volte. Il cartellino rosso arriva in ritardo.
        double bounce = unit(t/2.1);
        double x = ballX + (67-ballX)*bounce;
        double y = ballY + (55-ballY)*bounce;
        double height = 60*Math.abs(Math.sin(bounce*3*Math.PI))*(1-bounce)*(1-bounce);
        g.setFill(INK);
        g.fillOval(x-2,y-1,5,2);
        g.fillOval(x-2.5,y-height-2.5,5,5);
        g.setFill(Color.WHITE);
        g.fillOval(x-2,y-height-2,4,4);
        g.setFill(INK);
        g.fillRect(x-0.8+Math.sin(17*bounce),y-height-0.8,1.6,1.6);
        if (t > 1.65)
        {
            double fall = unit((t-1.65)/1.15);
            g.translate(45 + 6*Math.sin(fall*8), -16 + 62*fall);
            g.rotate(15 + 720*fall);
            g.setFill(INK);
            g.fillRoundRect(-4.5,-6,9,12,2,2);
            g.setFill(Color.WHITE);
            g.fillRect(-3.7,-5.2,7.4,10.4);
            g.setFill(RED);
            g.fillRect(-3,-4.5,6,9);
        }
        g.restore();
    }

    private void pool(GraphicsContext g, double x, double y, double r, int seed)
    {
        g.save();
        g.translate(x, y);
        g.rotate(8*Math.sin(seed*17));
        g.scale(r, r*0.83);
        g.beginPath();
        g.moveTo(1,0);
        // Un solo contorno piatto, con rivoli che seguono le direzioni degli schizzi.
        for (int k = 0; k < 13; k++)
        {
            double a = (k+0.5)*Math.PI*2/13;
            double b = (k+1)*Math.PI*2/13;
            double length = 1.12 + 0.36*Math.sin(13.9*k+seed);
            g.quadraticCurveTo(0.65*Math.cos(a-0.18), 0.65*Math.sin(a-0.18),
                    length*Math.cos(a), length*Math.sin(a));
            g.quadraticCurveTo(0.74*Math.cos(a+0.18), 0.74*Math.sin(a+0.18),
                    Math.cos(b), Math.sin(b));
        }
        g.closePath();
        g.setFill(BLOOD);
        g.fill();
        g.setLineWidth(0.035);
        g.setStroke(EDGE);
        g.stroke();
        g.setFill(RED);
        g.fillOval(-0.67, -0.61, 1.33, 1.21);
        if (seed%2 != 0)
        {
            g.setFill(GLEAM);
            g.fillOval(-0.49,-0.36,0.19,0.055);
            g.fillOval(-0.26,-0.35,0.055,0.045);
        }
        g.restore();
    }

    private void toss(GraphicsContext g, Runner player, int i, double age)
    {
        double u = unit(age / (0.73 + 0.085*(i%5)));
        double x = player.x() + player.dx()*u, y = player.y() + player.dy()*u;
        double h = (16 + 3.5*(i%4))*4*u*(1-u);
        if (u < 1)
        {
            g.setFill(INK);
            g.fillOval(x-2,y-1,4,2);
            g.save();
            g.translate(x, y-h);
            g.rotate(u*(i%2==0?550:-430));
            g.scale(1+u,1+u);
            MatchArt.player(g,0,0,player.shirt(),u);
            g.restore();
            return;
        }
        double splash = unit((age - 0.73 - 0.085*(i%5))*2.2);
        pool(g,x,y,3 + 6*splash,i);
        for (int j=0;j<9;j++)
        {
            double a = j*2.4+i;
            double range = (7 + (j*7+i)%13)*splash;
            double dx = range*Math.cos(a);
            double dy = range*Math.sin(a) - 25*splash*(1-splash);
            g.setFill(j%2 == 0 ? EDGE : RED);
            g.fillOval(x+dx-1.2,y+dy-1,2.4,2);
        }
        // Rimane la maglia della squadra, poi una stellina si alza e svanisce.
        g.setFill(player.shirt());
        g.fillRect(x-2,y-1,4,1.8);
        g.fillRect(x-1,y,2,2);
        double rise = unit((age-1.2)/1.1);
        if (rise > 0 && rise < 1)
        {
            g.save();
            g.setGlobalAlpha(1-rise);
            g.setFill(GOLD);
            double sy = y - 6 - 24*rise;
            g.fillRect(x-0.6,sy-3,1.2,6);
            g.fillRect(x-2.4,sy-0.6,4.8,1.2);
            g.restore();
        }
    }
}
