package GUI;

import model.FootballMatch;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// Coordinate locali dello stadio 92 × 92. L'area di gioco va da (23, 29) a (69, 57).
final class MatchArt
{
    private static final Color INK = Color.web("#06172e");
    private static final Color BLUE = Color.web("#00dcff");
    private static final Color RED = Color.web("#ff4246");
    private static final Color GOLD = Color.web("#ffcf37");
    private static final Color SKIN = Color.web("#ffcc8f");
    private static final Color SHADOW = Color.web("#073c39", 0.62);
    private static final Color LIME = Color.web("#ccff44");
    private static final Color LED = Color.web("#ffe39a");
    private static final Color BOARD = Color.web("#082342");
    static final double ATTACK = 16;
    private static final double GOAL = 9.5;
    // Righe dei caratteri a matrice di punti.
    private static final int[][] TITLE = {
            {7, 4, 7, 1, 7}, {7, 2, 2, 2, 7}, {17, 27, 21, 17, 17},
            {7, 4, 4, 4, 7}, {7, 2, 2, 2, 7}, {7, 2, 2, 2, 2}, {5, 5, 2, 2, 2}
    };
    private static final int[][] DIGITS = {{7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}};

    private MatchArt() { }

    static int goals(double time, FootballMatch match)
    {
        if (time < GOAL) return 0;
        int shots = 1 + (int) ((time - GOAL) / ATTACK);
        return match.goals(shots);
    }

    static double sinceGoal(double time, FootballMatch match)
    {
        if (match.saved(Math.min(2, (int) (time / ATTACK)))) return -1;
        return time % ATTACK - GOAL;
    }

    static void draw(GraphicsContext g, double x, double y, double time, FootballMatch match)
    {
        g.save();
        g.translate(x, y);
        double fade = Math.min(1, Math.min(time, model.MatchCalendar.DURATION - time) * 1.8);
        g.setGlobalAlpha(fade);
        double wave = sinceGoal(time, match);
        boards(g, goals(time, match), wave, match, (int) (time / ATTACK));
        crowd(g, wave);
        action(g, time, match);
        g.restore();
    }

    private static void boards(GraphicsContext g, int goals, double wave, FootballMatch match, int play)
    {
        g.setFill(INK);
        g.fillRoundRect(19, 3, 54, 12, 4, 4);
        g.fillRoundRect(31, 72, 30, 12, 3, 3);
        g.setFill(BOARD);
        g.fillRect(20, 4, 52, 10);
        g.fillRect(32, 73, 28, 10);
        double x = 22;
        for (int letter = 0; letter < TITLE.length; letter++)
        {
            int width = letter == 2 ? 5 : 3;
            g.setFill(letter < 3 ? BLUE : Color.WHITE);
            glyph(g, x, 5.25, TITLE[letter], width);
            x += (width + 1) * 1.5;
            if (letter == 2) x += 3;
        }
        int blue = match.homeGoals(goals);
        g.setFill(BLUE);
        glyph(g, 36, 74.3, DIGITS[blue], 3);
        g.setFill(RED);
        glyph(g, 51.5, 74.3, DIGITS[goals - blue], 3);
        g.setFill(LED);
        g.fillRect(44, 77.3, 4, 1.5);
        if (wave >= 0 && wave < 3)
        {
            g.setFill(match.away(play) ? RED : BLUE);
            double length = 28 * Math.sin(Math.PI * wave / 3);
            g.fillRect(46 - length / 2, 82, length, 1.2);
        }
    }

    private static void glyph(GraphicsContext g, double x, double y, int[] rows, int width)
    {
        for (int row = 0; row < rows.length; row++)
            for (int col = 0; col < width; col++)
                if ((rows[row] & (1 << (width - 1 - col))) != 0)
                    g.fillRect(x + 1.5 * col, y + 1.5 * row, 1.28, 1.28);
    }

    // Il fronte della ola percorre le due tribune e le curve in senso orario.
    private static void crowd(GraphicsContext g, double wave)
    {
        if (wave < 0 || wave >= 5.8) return;
        double front = wave / 5.8 * 78;
        for (int i = 0; i < 68; i++)
        {
            double phase = (front - i) / 10;
            if (phase <= 0 || phase >= 1) continue;
            double rise = Math.sin(Math.PI * phase);
            int k = i % 34;
            double x = k < 21 ? 21 + k * 2.5 : 78;
            double y = k < 21 ? 21 : 26 + (k - 21) * 2.75;
            if (i >= 34)
            {
                x = 92 - x;
                y = 86 - y;
            }
            g.setFill(i % 3 == 0 ? GOLD : Color.WHITE);
            g.fillRect(x - 1, y - 4 * rise, 2, 2 + rise * 2.6);
            g.fillRect(x - 1.6, y - 5 * rise, 0.8, 2);
            g.fillRect(x + 0.8, y - 5 * rise, 0.8, 2);
        }
    }

    private static double ease(double t)
    {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static Point2D pass(Point2D a, Point2D b, double fraction)
    {
        return a.add(b.subtract(a).multiply(fraction));
    }

    interface Players { void place(double x, double y, Color shirt); }
    record Shot(Point2D ball, double height) { }

    // Stesso schema per le posizioni in partita e per il fotogramma dell'impatto.
    static Shot positions(double time, FootballMatch match, Players players)
    {
        double t = time % ATTACK;
        int play = (int) (time / ATTACK);
        boolean away = match.away(play);
        boolean saved = match.saved(play);
        double flank = play == 0 ? -1 : 1;
        double run = ease(t / 8.3) - ease((t - 12) / 4);
        double cut = ease((t - 5) / 3) - ease((t - 12) / 4);
        double dive = ease((t - 8.7) / 0.9) - ease((t - 10.4) / 1.5);
        Color attack = away ? RED : BLUE;
        Color defense = away ? BLUE : RED;
        Point2D center = new Point2D(46, 43);
        Point2D striker = new Point2D(44 + 14 * run, 43 + flank * 3 * run);
        Point2D wing = new Point2D(37 + 15 * run, 43 + flank * (9 + run));
        Point2D runner = new Point2D(37 + 23 * run, 43 - flank * (9 - 5 * cut));
        Point2D back = new Point2D(31 + 9 * run, 43 - flank * 2 * run);
        players.place(25 + run * 3, 43 + flank * run, away ? LIME : GOLD);
        players.place(back.getX(), back.getY(), attack);
        players.place(wing.getX(), wing.getY(), attack);
        players.place(runner.getX(), runner.getY(), attack);
        players.place(striker.getX(), striker.getY(), attack);
        players.place(48 + 4 * run, 43 - flank * 3 * run, defense);
        players.place(55 + 4 * run, 43 + flank * 9, defense);
        players.place(55 + 7 * run, 43 - flank * 9, defense);
        players.place(61 + 2.7 * run, 43 + flank * run, defense);
        Point2D keeper = new Point2D(67 - dive, 43 + flank * 3.2 * dive);
        players.place(keeper.getX(), keeper.getY(), away ? GOLD : LIME);

        Point2D ball;
        double height = 0;
        if (t < 1) ball = center;
        else if (t < 2.4) ball = pass(center, back, (t - 1) / 1.4);
        else if (t < 4.3) ball = pass(back, wing, (t - 2.4) / 1.9);
        else if (t < 5.7) ball = wing.add(1.7, 0);
        else if (t < 7.8)
        {
            double fraction = (t - 5.7) / 2.1;
            ball = pass(wing, runner, fraction);
            height = 3 * Math.sin(Math.PI * fraction);
        }
        else
        {
            Point2D net = saved ? keeper.add(-1.6, 0) : new Point2D(70, 43 - flank * 2);
            if (t < 8.6) ball = pass(runner, striker, (t - 7.8) / 0.8);
            else if (t < GOAL) ball = pass(striker, net, (t - 8.6) / (GOAL - 8.6));
            else ball = pass(net, center, ease((t - 12) / 3.5));
        }
        return new Shot(ball, height);
    }

    private static void action(GraphicsContext g, double time, FootballMatch match)
    {
        boolean away = match.away((int) (time / ATTACK));
        g.save();
        if (away)
        {
            g.translate(92, 0);
            g.scale(-1, 1);
        }
        Shot shot = positions(time, match, (x, y, shirt) -> player(g, x, y, shirt, time));
        double x = shot.ball().getX(), y = shot.ball().getY(), height = shot.height();
        g.setFill(SHADOW);
        g.fillOval(x - 1.1, y, 3, 1.5);
        g.setFill(INK);
        g.fillOval(x - 1.65, y - 1.65 - height, 3.3, 3.3);
        g.setFill(Color.WHITE);
        g.fillOval(x - 1.2, y - 1.2 - height, 2.4, 2.4);
        g.restore();
    }

    static void player(GraphicsContext g, double x, double y, Color shirt, double t)
    {
        double stride = 0.5 * Math.sin(t * 14 + y);
        g.setFill(SHADOW);
        g.fillOval(x - 1, y, 3.9, 2.1);
        g.setFill(INK);
        g.fillRect(x - 1.1, y + stride, 0.9, 1.7);
        g.fillRect(x + 0.2, y - stride, 0.9, 1.7);
        g.fillRoundRect(x - 2, y - 1.8, 4, 3, 1.6, 1.6);
        g.setFill(shirt);
        g.fillRect(x - 1.55, y - 1.35, 3.1, 1.8);
        g.setFill(SKIN);
        g.fillOval(x - 0.85, y - 2.25, 1.7, 1.7);
    }
}
