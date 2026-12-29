package GUI;

import GUI.StreetTraffic.Cell;
import audio.SoundManager;
import javafx.scene.canvas.GraphicsContext;
import model.Stadium;

import java.util.HashMap;
import java.util.Map;

// Il pubblico segue una sola partita in città, anche con più stadi.
final class StadiumMatch
{
    private static final class Ground
    {
        final double x, y;
        int sections;

        Ground(double x, double y)
        {
            this.x = x;
            this.y = y;
        }
    }

    private final Map<Cell, Cell> centers = new HashMap<>();
    private final Map<Cell, Ground> grounds = new HashMap<>();
    private model.FootballMatch fixture;
    private double elapsed = -1;
    private boolean finished;

    void clear()
    {
        centers.clear();
        grounds.clear();
    }

    // Basta una sezione in fiamme o rimossa per interrompere la gara in quello stadio.
    void updateCell(Cell cell, double x, double y, Stadium.Section section)
    {
        Cell old = centers.remove(cell);
        if (old != null && --grounds.get(old).sections == 0) grounds.remove(old);
        if (section == null || section.work() != Stadium.BUILD_TICKS) return;
        Cell center = new Cell(cell.row() + 1 - section.row(), cell.column() + 1 - section.column());
        centers.put(cell, center);
        Ground pitch = grounds.computeIfAbsent(center,
                key -> new Ground(x - 31 * section.column(), y - 31 * section.row()));
        pitch.sections++;
    }

    boolean hasOpenStadium()
    {
        for (Ground ground : grounds.values()) if (ground.sections == 9) return true;
        return false;
    }

    boolean active() { return elapsed >= 0; }
    boolean playingAt(int row, int column)
    {
        if (!active()) return false;
        Ground ground = grounds.get(new Cell(row, column));
        return ground != null && ground.sections == 9;
    }

    boolean finished() { return finished; }

    void cancel()
    {
        elapsed = -1;
        finished = false;
    }

    void advance(double time, model.FootballMatch game, boolean visible, SoundManager sound)
    {
        boolean ready = visible && hasOpenStadium();
        if (!ready || time < 0)
        {
            if (!ready || game != fixture) finished = false;
            else if (active()) finished = true;
            if (active() && sound != null)
            {
                sound.stopStadiumWave();
                if (finished) sound.playFullTime();
            }
            elapsed = -1;
            return;
        }
        finished = false;
        // La stessa gara può tornare visibile dopo una pausa o un evento.
        if (game != fixture && time < 0.6 && sound != null) sound.playKickoff();
        // Un solo boato per gol. Ricaricando a metà esultanza non parte una seconda volta.
        int score = MatchArt.goals(time, game);
        if (active() && game == fixture && score > MatchArt.goals(elapsed, game)
                && MatchArt.sinceGoal(time, game) < 0.6 && sound != null)
            sound.playStadiumWave(0.90 + score * 0.05);
        fixture = game;
        elapsed = time;
    }

    void draw(GraphicsContext g)
    {
        if (!active()) return;
        for (Ground pitch : grounds.values())
        {
            if (pitch.sections == 9) MatchArt.draw(g, pitch.x, pitch.y, elapsed, fixture);
        }
    }
}
