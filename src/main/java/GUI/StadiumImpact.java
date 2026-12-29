package GUI;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.FootballMatch;
import model.ExplosionInfo;
import java.util.ArrayList;
import java.util.List;

// Una sola sequenza sullo stadio originale. Campo e tribune rimangono visibili fino al crollo.
final class StadiumImpact extends Canvas
{
    static final int DURATION = 4100;
    private static final Color INK = Color.web("#210f24");
    private static final Color EDGE = Color.web("#500e21");
    private static final Color BLOOD = Color.web("#850c24");
    private static final Color RED = Color.web("#c81530");
    private final StadiumCollapse collapse;
    private final boolean occupied;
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
        this(row,column,left,top,null);
    }

    StadiumImpact(int row, int column, double left, double top, ExplosionInfo nuclear)
    {
        super(92 + 2*MARGIN, 92 + 2*MARGIN);
        collapse = nuclear == null ? null : new StadiumCollapse(nuclear);
        occupied = nuclear == null || nuclear.stadiumHit().work() == model.Stadium.BUILD_TICKS;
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
        if (play == null || !occupied) return;
        boolean mirror = play.game().away((int) (play.time() / MatchArt.ATTACK));
        var shot = MatchArt.positions(play.time(), play.game(), (x, y, shirt) ->
        {
            double px = mirror ? 92 - x : x;
            double distance = Math.hypot(px-hitX, y-hitY);
            int i = team.size();
            double angle = Math.atan2(y-hitY, px-hitX) + 0.48*Math.sin(13.7*i);
            double power = 21 + 11*Math.cos(4.4*i) + 10*Math.exp(-distance/24);
            if (collapse == null)
                team.add(new Runner(px,y,shirt,Math.cos(angle)*power,Math.sin(angle)*power,distance/250));
            else
                team.add(new Runner(px,y,shirt, collapse.dx*16 + Math.cos(angle)*12,
                        collapse.dy*16 + Math.sin(angle)*12,collapse.delay(px,y)));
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
        if (collapse != null) collapse.draw(g,t);
        if (occupied) stains(g,t);
        if (team.isEmpty())
        {
            g.restore();
            return;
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

    // Tracce piatte e asimmetriche. Lasciano scoperte parti del terreno e delle linee di gioco.
    private void stains(GraphicsContext g, double t)
    {
        double spread = unit((t-0.18)/1.15);
        if (spread == 0) return;
        g.save();
        g.setGlobalAlpha(g.getGlobalAlpha()*0.88);
        if (collapse == null)
        {
            for (int i=0; i<7; i++)
            {
                double a = i*2.39+0.38;
                double length = (i%2 == 0 ? 18 : 10)+4*Math.sin(i*17);
                trace(g,46+6*Math.cos(a),43+4*Math.sin(a),a,length,5+(i%3)*1.8,spread,i);
            }
        }
        else
        {
            // Lesioni sulle tribune anche se il campo è vuoto. La scia segue l'onda.
            double direction = Math.atan2(collapse.dy,collapse.dx);
            for (int i=0; i<8; i++)
            {
                double a = 0.3+i*Math.PI/4;
                double x = 46+29*Math.cos(a), y = 44+23*Math.sin(a);
                double age = unit((t-collapse.delay(x,y)-0.58)/0.8);
                trace(g,x,y,direction+0.42*Math.sin(i*3.6),10+i%4*3,3+i%3,age,i);
            }
        }
        g.restore();
    }

    private static void trace(GraphicsContext g, double x, double y, double angle,
                              double length, double width, double spread, int seed)
    {
        if (spread<=0) return;
        g.save();
        g.translate(x,y);
        g.rotate(Math.toDegrees(angle));
        double run = 1-Math.pow(1-spread,3);
        g.scale(length*run,width*Math.sqrt(run)*(seed%2==0?1:-1));
        g.setFill(seed%3==0 ? EDGE : BLOOD);
        g.beginPath();
        double tail = 0.86 + 0.22*Math.cos(seed*13.8);
        g.moveTo(-0.45,0.12);
        g.bezierCurveTo(-0.55,-0.55,-0.17,-0.26,-0.03,-0.73);
        g.quadraticCurveTo(0.1,-0.97,0.22,-0.6);
        g.bezierCurveTo(0.43,-0.33,0.62,-0.77,tail,-0.65);
        g.quadraticCurveTo(0.35,-0.27,0.6,-0.19);
        g.bezierCurveTo(0.84,-0.03,1.04,-0.22,1.1,0.05);
        g.bezierCurveTo(1.13,0.17,0.53,0.05,0.62,0.26);
        g.bezierCurveTo(0.3,0.11,0.31,0.55,0.49,0.86);
        g.bezierCurveTo(0.29,0.91,0.22,0.4,0.06,0.67);
        g.bezierCurveTo(-0.22,0.93,-0.04,0.35,-0.45,0.12);
        g.closePath();
        g.fill();
        g.setFill(RED);
        g.beginPath();
        g.moveTo(-0.17,0.04);
        g.quadraticCurveTo(-0.02,-0.59,0.26,-0.34);
        g.lineTo(0.62,-0.5);
        g.quadraticCurveTo(0.09,-0.12,0.44,0.12);
        g.quadraticCurveTo(0.09,-0.11,0.16,0.32);
        g.closePath();
        g.fill();
        g.restore();
        g.save();
        g.translate(x,y);
        g.rotate(Math.toDegrees(angle));
        for (int j=0;j<8;j++)
        {
            double phase = seed*22.4+j*2.39;
            double offset = Math.sin(phase*3)*width*1.7;
            double r = (0.28+0.61*Math.abs(Math.cos(phase)))*run;
            g.setFill(j%3==1 ? RED : EDGE);
            g.fillOval(length*(0.67+0.94*Math.abs(Math.cos(phase*2)))*run,offset*run,r*2.4,r*1.4);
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
        double angle = Math.atan2(player.dy(), player.dx());
        trace(g,x,y,angle,7+i%4,2.4+(i%3)*0.8,splash,i);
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
