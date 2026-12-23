package GUI;

/* Invasione nemica temporaneamente disattivata.

import Events.EnemyInvasion;
import Events.EnemyInvasion.Position;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.ExplosionInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

// La stessa sequenza temporale governa movimento, dissolvenza, esplosioni e perdite.
final class InvasionAnimation
{
    private static final double FADE_SECONDS = 2.3;
    private static final double RING_SECONDS = 0.24;
    private static final Color OUTLINE = Color.web("#400e23");
    private static final Color UNIFORM = Color.web("#ed303c");
    private static final Color LIGHT = Color.web("#ffb089");
    private static final Color SHADOW = Color.rgb(27, 8, 24, 0.30);

    private final EnemyInvasion.Plan plan;
    private final double stepX;
    private final double stepY;
    private final Attack[] attacks;
    private final List<Wave> waves = new ArrayList<>();
    private final double duration;

    record Attack(EnemyInvasion.Target target, double x, double y, double arrival)
    {
        double opacity(double time)
        {
            return 1 - smooth((time - arrival) / FADE_SECONDS);
        }

        double destruction()
        {
            return arrival + FADE_SECONDS;
        }
    }

    private static final class Wave
    {
        final EnemyInvasion.Blast blast;
        final double start;
        int nextRing;

        Wave(EnemyInvasion.Blast blast, double start)
        {
            this.blast = blast;
            this.start = start;
        }

        double impact(Position position)
        {
            return start + blast.ring(position) * RING_SECONDS;
        }
    }

    // Al primo turno entrano dal bordo. Nei successivi ripartono dalle posizioni raggiunte.
    InvasionAnimation(EnemyInvasion.Plan plan, double stepX, double stepY)
    {
        this.plan = plan;
        this.stepX = stepX;
        this.stepY = stepY;
        attacks = new Attack[plan.targets().size()];
        double arrival = 1.5;
        if (plan.firstWave())
        {
            arrival = 3.5;
        }
        double end = 2.15;
        if (plan.firstWave())
        {
            end = 4.5;
        }
        for (int i = 0; i < attacks.length; i++)
        {
            EnemyInvasion.Target target = plan.targets().get(i);
            attacks[i] = new Attack(target, (target.column() + 0.5) * stepX,
                    (target.row() + 0.5) * stepY, arrival + i * 0.55);
            end = attacks[i].destruction() + 0.4;
        }

        for (EnemyInvasion.Blast blast : plan.blasts())
        {
            double start = blastStart(blast);
            waves.add(new Wave(blast, start));
            end = Math.max(end, start + blast.explosion().getRadius() * RING_SECONDS + 0.95);
        }
        duration = end;
    }

    // La prima centrale esplode appena scompare, le altre quando le raggiunge l'onda.
    private double blastStart(EnemyInvasion.Blast blast)
    {
        double start = Double.POSITIVE_INFINITY;
        Position center = new Position(blast.explosion().getColumn() + 0.5, blast.explosion().getRow() + 0.5);
        for (Wave wave : waves)
        {
            if (wave.blast.targetIndex() == blast.targetIndex() && wave.blast.reaches(center))
            {
                start = Math.min(start, wave.impact(center));
            }
        }
        if (Double.isFinite(start))
        {
            return start;
        }
        return attacks[blast.targetIndex()].destruction();
    }

    double duration()
    {
        return duration;
    }

    Attack[] attacks()
    {
        return attacks;
    }

    // Ogni anello aggiorna la griglia una volta sola anche se vengono saltati dei fotogrammi.
    void advanceExplosions(double time, BiConsumer<ExplosionInfo, Integer> showRing, Runnable sound)
    {
        for (Wave wave : waves)
        {
            ExplosionInfo info = wave.blast.explosion();
            while (wave.nextRing <= info.getRadius() && time >= wave.start + wave.nextRing * RING_SECONDS)
            {
                if (wave.nextRing == 0)
                {
                    sound.run();
                }
                showRing.accept(info, wave.nextRing);
                wave.nextRing++;
            }
        }
    }

    // In caso di onde sovrapposte conta solo la prima che raggiunge il soldato.
    double deathTime(Position position)
    {
        double hit = Double.POSITIVE_INFINITY;
        for (Wave wave : waves)
        {
            if (wave.blast.reaches(position))
            {
                hit = Math.min(hit, wave.impact(position));
            }
        }
        return hit;
    }

    void draw(GraphicsContext gc, double time)
    {
        gc.save();
        for (Attack attack : attacks)
        {
            drawImpacts(gc, attack, time);
        }
        for (Wave wave : waves)
        {
            drawWave(gc, wave.blast.explosion(), time - wave.start);
        }
        for (int i = 0; i < plan.origins().size(); i++)
        {
            drawFighter(gc, time, i);
        }
        gc.restore();
    }

    // I difensori colpiscono durante l'avvicinamento. Chi supera le difese si dispone attorno ai bersagli.
    private void drawFighter(GraphicsContext gc, double time, int i)
    {
        Position from = plan.origins().get(i);
        int index = i - plan.militaryLosses();
        double phase = i * 2.39996;
        double fraction = (double) i / plan.origins().size();
        double departure = 0;
        if (plan.firstWave())
        {
            departure = 3.0 * fraction;
        }
        double age = time - departure;
        if (age < 0)
        {
            return;
        }

        double x = from.x() * stepX;
        double y = from.y() * stepY;
        double death;
        if (index < 0)
        {
            death = departure + 0.28 + 0.64 * (0.5 + 0.5 * Math.sin(phase));
            double distance = Math.min(age, death - departure);
            double dx = 16 * Math.cos(phase);
            double dy = 16 * Math.sin(phase);
            if (plan.firstWave())
            {
                dx = (0.5 - plan.entryX()) * 210 + 42 * Math.cos(phase);
                dy = (0.5 - plan.entryY()) * 210 + 42 * Math.sin(phase);
            }
            x += dx * distance;
            y += dy * distance;
        }
        else
        {
            Position to = plan.destinations().get(index);
            death = deathTime(to);
            double arrival = 1.45 + 1.2 * fraction;
            if (plan.firstWave())
            {
                arrival = 3.4 + 2 * index / (double) plan.destinations().size();
            }
            double progress = Math.min(1, age / (arrival - departure));
            double run = progress * (1.3 - 0.3 * progress);
            double dx = to.x() * stepX - x;
            double dy = to.y() * stepY - y;
            double length = Math.max(1, Math.hypot(dx, dy));
            double lane = Math.sin(Math.PI * progress) * (22 * Math.cos(phase) + 2.4 * Math.sin(phase + age * 10));
            x += dx * run - lane * dy / length;
            y += dy * run + lane * dx / length;
            double motion = 3 * run * (1 - smooth((time - duration + 0.5) / 0.5));
            if (time < death)
            {
                x += motion * Math.cos(phase + 6 * age);
                y += motion * Math.sin(phase + 7 * age);
            }
        }

        if (time >= death)
        {
            drawLoss(gc, x, y, phase, time - death);
            return;
        }
        gc.setGlobalAlpha(1);
        if (plan.firstWave())
        {
            gc.setGlobalAlpha(smooth(age / 0.09));
        }
        drawSoldier(gc, x, y);
    }

    // Un lampo bianco e un piccolo sbuffo di frammenti segnano ogni perdita.
    private void drawLoss(GraphicsContext gc, double x, double y, double phase, double elapsed)
    {
        double progress = elapsed / 0.58;
        if (progress >= 1)
        {
            return;
        }
        gc.setGlobalAlpha(1 - smooth(progress));
        gc.setFill(Color.WHITE);
        double radius = 4 * (1 - progress);
        gc.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        gc.setStroke(OUTLINE);
        gc.setLineWidth(1.7);
        for (int j = 0; j < 4; j++)
        {
            double angle = phase + j * Math.PI / 2;
            double dx = Math.cos(angle);
            double dy = Math.sin(angle);
            double distance = 2 + 11 * progress;
            double px = x + dx * distance;
            double py = y + dy * distance + 8 * progress * progress;
            gc.strokeLine(px, py, px + 3 * dx, py + 3 * dy);
        }
    }

    // Il fronte caldo attraversa gli stessi anelli quadrati usati dal modello.
    private void drawWave(GraphicsContext gc, ExplosionInfo info, double elapsed)
    {
        if (elapsed < 0 || elapsed > info.getRadius() * RING_SECONDS + 0.95)
        {
            return;
        }
        for (int r = -info.getRadius(); r <= info.getRadius(); r++)
        {
            for (int c = -info.getRadius(); c <= info.getRadius(); c++)
            {
                double age = elapsed - Math.max(Math.abs(r), Math.abs(c)) * RING_SECONDS;
                if (age < 0 || age > 0.95)
                {
                    continue;
                }
                gc.setGlobalAlpha(0.94 * (1 - smooth(age / 0.95)));
                gc.setFill(Color.LIGHTYELLOW.interpolate(Color.ORANGERED, Math.min(1, age * 3)));
                gc.fillRect((info.getColumn() + c) * stepX, (info.getRow() + r) * stepY, stepX - 1, stepY - 1);
            }
        }
    }

    static void drawSurvivors(GraphicsContext gc, EnemyInvasion.Plan plan, double stepX, double stepY)
    {
        gc.save();
        for (Position position : plan.survivors())
        {
            drawSoldier(gc, position.x() * stepX, position.y() * stepY);
        }
        gc.restore();
    }

    // Il contorno scuro mantiene visibili i pallini anche sulle celle chiare.
    private static void drawSoldier(GraphicsContext gc, double x, double y)
    {
        gc.setFill(SHADOW);
        gc.fillOval(x - 2.8, y - 1.8, 7, 7);
        gc.setFill(OUTLINE);
        gc.fillOval(x - 3.2, y - 3.2, 6.4, 6.4);
        gc.setFill(UNIFORM);
        gc.fillOval(x - 2.2, y - 2.2, 4.4, 4.4);
        gc.setFill(LIGHT);
        gc.fillOval(x - 1.55, y - 1.65, 1.8, 1.8);
    }

    // Piccoli lampi di impatto scandiscono l'assalto durante la dissolvenza.
    private void drawImpacts(GraphicsContext gc, Attack attack, double time)
    {
        double elapsed = time - attack.arrival();
        if (elapsed < 0 || elapsed > FADE_SECONDS)
        {
            return;
        }
        gc.setStroke(Color.ORANGERED);
        gc.setLineWidth(1.7);
        for (int i = 0; i < 6; i++)
        {
            double pulse = (elapsed * 2.6 + i * 0.37) % 1;
            double angle = i * Math.PI / 3 + elapsed;
            double dx = Math.cos(angle);
            double dy = Math.sin(angle);
            double radius = 5 + pulse * 10;
            gc.setGlobalAlpha(1 - pulse);
            gc.strokeLine(attack.x() + dx * radius, attack.y() + dy * radius,
                    attack.x() + dx * (radius + 5), attack.y() + dy * (radius + 5));
        }
    }

    private static double smooth(double value)
    {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
*/
