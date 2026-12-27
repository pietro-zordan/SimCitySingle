package GUI;

import audio.SoundManager;
import javafx.geometry.Bounds;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import model.FootballMatch;
import model.MatchCalendar;

// Un solo tabellone sul mare anche in presenza di più stadi. Non entra nel layout della griglia.
final class MatchDisplay extends Canvas
{
    private static final double WIDTH = 780, HEIGHT = 150;
    private static final Color NAVY = Color.web("#081934");
    private static final Color CYAN = Color.web("#48edff");
    private static final Color RED = Color.web("#ff616e");
    private static final Color GOLD = Color.web("#ffdc61");
    private static final Font TEAM = Font.font("System", FontWeight.BOLD, 18);
    private static final Font SCORE = Font.font("Monospaced", FontWeight.BOLD, 27);
    private static final Font TITLE = Font.font("System", FontWeight.BOLD, 13);
    private final GraphicsContext g = getGraphicsContext2D();
    final CityFireworks finale = new CityFireworks();
    private MapViewport viewport;
    private double lastShowTime = -1;
    private int lastGame = -1, lastScore = -1;
    private String lastTitle;

    MatchDisplay()
    {
        super(WIDTH, HEIGHT);
        setManaged(false);
        setMouseTransparent(true);
        setVisible(false);
    }

    void follow(MapViewport viewport) { this.viewport = viewport; }

    void update(MatchCalendar calendar, StadiumMatch match, boolean visible, SoundManager sound)
    {
        int game = calendar.fixture();
        FootballMatch teams = FootballMatch.at(game);
        double after = calendar.sinceWhistle();
        boolean finalScore = match.finished() && after >= 0;
        boolean show = finalScore && teams.homeWins() && after >= 2;
        double end = teams.homeWins() ? 2 + VictoryFireworks.DURATION : 4;
        if (!visible || viewport == null || !(match.active() || finalScore && after < end))
        {
            if (isVisible()) hide(sound);
            return;
        }
        Bounds coast = viewport.visibleIsland(getParent());
        double scale = Math.min(coast.getMinY() / HEIGHT, coast.getWidth() * 1.33 / WIDTH);
        if (scale <= 0)
        {
            hide(sound);
            return;
        }
        // Anche con lo zoom, tutto il disegno resta a nord della prima riga della città.
        setScaleX(scale);
        setScaleY(scale);
        relocate(coast.getCenterX() - WIDTH / 2, coast.getMinY() - (1 + scale) * HEIGHT / 2);
        setVisible(true);
        if (show)
        {
            double t = after - 2;
            setOpacity(Math.min(1, Math.min(t * 3, (VictoryFireworks.DURATION - t) * 2)));
            g.clearRect(0, 0, WIDTH, HEIGHT);
            VictoryFireworks.draw(g, t, lastShowTime, sound);
            finale.setOpacity(getOpacity());
            finale.draw(coast.getCenterX(), coast.getMinY() - scale * (HEIGHT - 104), scale, t);
            lastShowTime = t;
            lastTitle = null;
            return;
        }
        finale.setVisible(false);
        if (lastShowTime >= 0) sound.stopFireworks();
        lastShowTime = -1;
        double time = finalScore ? MatchCalendar.DURATION : calendar.matchTime();
        double fade = finalScore ? (end - after) * 2 : time * 2;
        if (finalScore && teams.homeWins()) fade = (2 - after) * 2;
        setOpacity(Math.min(1, fade));
        int score = MatchArt.goals(time, game);
        String title = calendar.friendlyActive() ? "AMICHEVOLE" : "IN CAMPO";
        if (finalScore) title = teams.homeWins() ? "VITTORIA SIMCITY" : "FINE PARTITA";
        if (game == lastGame && score == lastScore && title.equals(lastTitle)) return;
        lastGame = game;
        lastScore = score;
        lastTitle = title;
        board(teams, score, title);
    }

    private void hide(SoundManager sound)
    {
        finale.setVisible(false);
        if (lastShowTime >= 0 && sound != null) sound.stopFireworks();
        lastShowTime = -1;
        setVisible(false);
    }

    private void board(FootballMatch teams, int score, String title)
    {
        g.clearRect(0, 0, WIDTH, HEIGHT);
        g.setFill(NAVY);
        g.fillRoundRect(180, 51, 420, 50, 18, 18);
        g.setFill(Color.web("#173358"));
        g.fillRoundRect(183, 54, 414, 42, 14, 14);
        g.setFill(NAVY);
        g.fillRoundRect(342, 52, 96, 46, 10, 10);
        g.fillRoundRect(307, 30, 166, 27, 16, 16);
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(TITLE);
        g.setFill(GOLD);
        g.fillText(title, 390, 48);
        crest(207, CYAN);
        crest(573, RED);
        g.setFont(TEAM);
        g.setFill(Color.WHITE);
        g.fillText("SimCity", 280, 81);
        g.fillText(teams.opponent(), 500, 81, 117);
        int home = teams.homeGoals(score);
        g.setFont(SCORE);
        g.setFill(CYAN);
        g.fillText(String.valueOf(home), 365, 84);
        g.setFill(GOLD);
        g.fillRect(385, 74, 10, 3);
        g.setFill(RED);
        g.fillText(String.valueOf(score - home), 415, 84);
    }

    private void crest(double x, Color color)
    {
        g.setFill(color);
        g.fillPolygon(new double[]{x - 11, x, x + 11, x + 9, x, x - 9},
                new double[]{64, 61, 64, 79, 88, 79}, 6);
        g.setFill(NAVY);
        g.fillRect(x - 6, 68, 12, 3);
        g.fillRect(x - 4, 74, 8, 3);
    }
}
