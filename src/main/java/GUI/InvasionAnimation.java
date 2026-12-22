package GUI;

import Events.EnemyInvasion;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

// Calcola i movimenti in secondi, così la velocità non dipende dal numero di fotogrammi.
final class InvasionAnimation
{
    private static final int MAX_SOLDIERS = 100;
    private static final double REINFORCEMENTS = 5.2;
    private static final double FADE_SECONDS = 2.3;
    private static final Color OUTLINE = Color.web("#400e23");
    private static final Color UNIFORM = Color.web("#ed303c");
    private static final Color LIGHT = Color.web("#ffb089");
    private static final Color SHADOW = Color.rgb(27, 8, 24, 0.30);

    private final double startX;
    private final double startY;
    private final Attack[] attacks;
    private final int soldiers;
    private final double duration;

    record Attack(EnemyInvasion.Target target, double x, double y, double travel, double arrival)
    {
        // La costruzione comincia a sbiadire solo quando i primi invasori la raggiungono.
        double opacity(double time)
        {
            return 1 - smooth((time - arrival) / FADE_SECONDS);
        }
    }

    // Divide i rinforzi in gruppi e allunga il tragitto per gli edifici più distanti.
    InvasionAnimation(EnemyInvasion.Plan plan, double width, double height, double stepX, double stepY, int size)
    {
        startX = plan.entryX() * width;
        startY = plan.entryY() * height;
        attacks = new Attack[plan.targets().size()];
        soldiers = Math.min(MAX_SOLDIERS, attacks.length * 22);
        double lastArrival = 0;
        for (int i = 0; i < attacks.length; i++)
        {
            EnemyInvasion.Target target = plan.targets().get(i);
            double x = target.column() * stepX + size / 2.0;
            double y = target.row() * stepY + size / 2.0;
            double travel = 1.1 + Math.hypot(x - startX, y - startY) / 125;
            double arrival = travel + i * REINFORCEMENTS * soldiers / (MAX_SOLDIERS * attacks.length);
            attacks[i] = new Attack(target, x, y, travel, arrival);
            lastArrival = Math.max(lastArrival, arrival);
        }
        duration = lastArrival + FADE_SECONDS + 1.25;
    }

    double duration()
    {
        return duration;
    }

    Attack[] attacks()
    {
        return attacks;
    }

    // Le ondate escono dallo stesso punto e si aprono a ventaglio verso i bersagli.
    void draw(GraphicsContext gc, double time)
    {
        gc.save();
        double retreat = smooth((time - duration + 1.1) / 1.1);
        for (Attack attack : attacks)
        {
            drawImpacts(gc, attack, time);
        }
        for (int i = 0; i < soldiers; i++)
        {
            int group = i * attacks.length / soldiers;
            Attack attack = attacks[group];
            double departure = REINFORCEMENTS * i / MAX_SOLDIERS;
            double age = time - departure;
            if (age <= 0)
            {
                break;
            }

            // Ogni soldato segue una traiettoria leggermente diversa e occupa un posto intorno all'edificio.
            double phase = i * 2.39996;
            double progress = Math.min(1, age / attack.travel());
            double spread = Math.sin(Math.PI * progress);
            double run = progress * (1.3 - 0.3 * progress);
            double lane = spread * (19 * Math.cos(phase) + 2.4 * Math.sin(phase + age * 10));
            double distance = Math.max(1, Math.hypot(attack.x() - startX, attack.y() - startY));
            double x = startX + (attack.x() - startX) * run - lane * (attack.y() - startY) / distance;
            double y = startY + (attack.y() - startY) * run + lane * (attack.x() - startX) / distance;

            double siege = Math.max(0, time - attack.arrival());
            double angle = phase + 0.48 * siege;
            double radius = 16 + 7 * Math.sin(i * 1.7) + 3.5 * Math.cos(8 * siege + phase);
            radius += 10 * smooth(siege / FADE_SECONDS) + 14 * retreat;
            x += run * radius * Math.cos(angle);
            y += run * radius * Math.sin(angle);
            gc.setGlobalAlpha(smooth(age / 0.13) * (1 - retreat));
            drawSoldier(gc, x, y);
        }
        gc.restore();
    }

    // Il contorno scuro mantiene visibili i pallini anche sulle celle chiare.
    private void drawSoldier(GraphicsContext gc, double x, double y)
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
