package GUI;

import audio.SoundManager;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.Random;

// Un salto comprende la scia sommersa, la spinta, la fase in aria e il tuffo.
final class SeaJump
{
    static final double INTERVAL = 3.35;
    private static final double TAKEOFF_FRACTION = 0.37;
    private static final double TAKEOFF_TIME = 0.55;
    private static final int ROLL_INTERVAL = 15;
    private static final Color FOAM = Color.web("#f5ffff");
    private static final Color SPRAY = Color.web("#6af2fc");
    private static final Color BLUE = Color.web("#095388");
    private final Random random = new Random();
    private final GraphicsContext g;
    private final SeaMonster monster;
    private final SoundManager soundManager;
    private double lastTime;
    private int cycle = -1;
    private int side;
    private double position;
    private double heightFactor;
    private int direction;

    SeaJump(GraphicsContext graphics, SoundManager soundManager)
    {
        this.soundManager = soundManager;
        g = graphics;
        monster = new SeaMonster(graphics);
    }

    void reset()
    {
        cycle = -1;
        lastTime = 0;
    }

    // Il primo ciclo vale zero. Si contano i salti, indipendentemente dai tick.
    static boolean isAcrobatic(int cycle)
    {
        return cycle % ROLL_INTERVAL == ROLL_INTERVAL - 1;
    }

    // Inizia a girarsi fuori dall'acqua e si raddrizza prima del tuffo.
    static double rollAngle(double phase)
    {
        double t = Math.max(0, Math.min(1, (phase - 0.21) / 0.58));
        return 2 * Math.PI * t * t * (3 - 2 * t);
    }

    // Il primo salto sfrutta uno dei due lati larghi. Poi cambia lato a ogni tuffo.
    private void chooseJump(int current)
    {
        if (cycle < 0 || isAcrobatic(current))
        {
            // Sui lati larghi c'è spazio per un salto più alto.
            if (side == 2)
            {
                side = 3;
            }
            else if (side == 3)
            {
                side = 2;
            }
            else
            {
                side = 2 + random.nextInt(2);
            }
        }
        else
        {
            side = (side + 1 + random.nextInt(3)) % 4;
        }
        cycle = current;
        lastTime = 0;
        position = random.nextDouble();
        heightFactor = 0.82 + 0.18 * random.nextDouble();
        direction = random.nextBoolean() ? 1 : -1;
    }

    // La taglia dipende solo dalla finestra e resta la stessa anche durante il morso.
    static double monsterScale(double width, double height)
    {
        return Math.min(width / 1700, height / 1200);
    }

    // Dove il mare è stretto si accorcia la traiettoria, mantenendo libero il bordo della città.
    private static double sideTravel(double channel, double size)
    {
        return Math.max(60, Math.min(238, channel / size - 200));
    }

    void draw(double seconds, double width, double height, Bounds coast)
    {
        int current = (int) (seconds / INTERVAL);
        double size = monsterScale(width, height);
        if (cycle != current) chooseJump(current);
        if (side == 0 && coast.getMinY() < 210 * size) side = 2;
        if (side == 1 && height - coast.getMaxY() < 210 * size) side = 3;

        double x;
        double y;
        double travel;
        double rise;
        if (side >= 2)
        {
            double channel = side == 2 ? coast.getMinX() : width - coast.getMaxX();
            x = side == 2 ? channel / 2 : width - channel / 2;
            rise = isAcrobatic(cycle) ? 254 : 192 * heightFactor;
            travel = sideTravel(channel, size);
            double top = (rise + 112) * size;
            y = top + position * (height - top - 48 * size);
        }
        else
        {
            boolean bottom = side == 1;
            double channel = bottom ? height - coast.getMaxY() : coast.getMinY();
            double span = bottom ? width / 2 - Math.min(87, width * 0.26) : width;
            double clearance = 294 * size;
            x = clearance + position * (span - 2 * clearance);
            if (bottom && position > 0.5) x = width - x;
            y = (bottom ? height : channel) - 30 * size;
            travel = 420;
            rise = Math.min(112 * heightFactor, channel / size - 120);
        }
        render(seconds - cycle * INTERVAL, x, y, size, travel, rise);
    }

    // Una parabola più bassa conserva il centro delle bolle anche vicino al bordo superiore.
    void opening(double seconds, double width, double height, Bounds coast, Point2D origin)
    {
        cycle = 0;
        double x = origin.getX();
        double y = origin.getY();
        double size = monsterScale(width, height);
        boolean above = y < coast.getMinY();
        if (above)
        {
            side = 0;
            direction = x < width / 2 ? 1 : -1;
        }
        else
        {
            side = x < coast.getMinX() ? 2 : 3;
            direction = side == 2 ? -1 : 1;
        }
        double space = direction == 1 ? width - x : x;
        double travel = Math.min(above ? 420 : 238, Math.max(60,
                (space / size - 115) / (0.5 + TAKEOFF_FRACTION)));
        double rise = Math.min(above ? 112 : 175, Math.max(24, y / size - 88));
        double center = x + direction * TAKEOFF_FRACTION * travel * size;
        render(seconds, center, y, size, travel, rise);
    }

    // Il volo e gli spruzzi usano un rettangolo locale, senza cancellare tutto il mare.
    private void render(double time, double x, double y, double size, double travel, double rise)
    {
        double half = Math.ceil((travel / 2 + 150) * size);
        double top = Math.ceil((rise + 138) * size);
        var layer = g.getCanvas();
        layer.setWidth(2 * half);
        layer.setHeight(top + Math.ceil(56 * size));
        layer.relocate(x - half, y - top);
        g.clearRect(0, 0, layer.getWidth(), layer.getHeight());
        g.save();
        g.translate(half, top);
        g.scale(direction * size, size);
        animate(time, travel, rise);
        g.restore();
    }

    // La pendenza della parabola orienta il muso senza ingrandire il corpo.
    private void animate(double time, double travel, double rise)
    {
        boolean acrobatic = isAcrobatic(cycle);
        double duration = acrobatic ? 2.26 : 1.94;
        double phase = (time - 0.46) / duration;
        double x = (phase - 0.5) * travel;
        double y = 132 - 4 * (rise + 132) * phase * (1 - phase);
        double takeoff = -TAKEOFF_FRACTION * travel;
        double landing = 0.35 * travel + 16;
        // Anche per un salto basso il tuffo ricade nella seconda metà del volo.
        double contactHeight = Math.min(81, rise * 0.8);
        double contact = 0.5 + 0.5 * Math.sqrt((rise - contactHeight) / (rise + 132));
        double impactTime = 0.46 + duration * contact;

        shadow(x, y, rise, phase);
        if (time < 0.94)
        {
            bubbles(takeoff, time);
        }
        if (phase > 0 && phase < 1)
        {
            double pitch = Math.toDegrees(Math.atan(4 * (rise + 132) * (2 * phase - 1) / travel));
            g.save();
            g.beginPath();
            g.rect(-420, -380, 840, 380);
            g.clip();
            g.translate(x, y);
            g.rotate(0.78 * pitch);
            double roll = acrobatic ? rollAngle(phase) : 0;
            monster.draw(phase, roll);
            g.restore();
        }
        // Il ridimensionamento può ridisegnare lo stesso fotogramma più volte.
        // Se un fotogramma salta direttamente al tuffo, evita lo spruzzo di uscita in ritardo.
        if (lastTime < TAKEOFF_TIME && time >= TAKEOFF_TIME && time < impactTime)
        {
            soundManager.playSeaBreach();
        }
        if (lastTime < impactTime && time >= impactTime)
        {
            soundManager.playSeaPlunge(acrobatic);
        }
        lastTime = time;
        splash(takeoff, time - TAKEOFF_TIME, 0.84);
        // Il volo più lungo lascia meno tempo alle onde prima del salto successivo.
        double elapsed = time - impactTime;
        if (acrobatic)
        {
            elapsed *= 1.26 / (INTERVAL - impactTime);
        }
        splash(landing, elapsed, acrobatic ? 1.33 : 1.16);
    }

    // L'acqua copre la parte sommersa. Al culmine del salto la bocca coincide con lo scafo.
    void bite(double time, SeaHunt prey)
    {
        double age = time - SeaHunt.BITE;
        double phase = 0.5 + age / 1.6;
        g.clearRect(0, 0, 420, 300);
        g.save();
        g.translate(270, 150);
        double x = -65 + 148 * (phase - 0.5);
        double y = 138 - 148 * 4 * phase * (1 - phase);
        if (time < 0.9) bubbles(-78, time);
        g.save();
        g.translate(0, 21);
        shadow(x, y - 21, 32, phase);
        g.restore();
        if (phase > 0 && phase < 1)
        {
            g.save();
            g.beginPath();
            g.moveTo(-270, -150);
            g.lineTo(150, -150);
            for (int i = 15; i >= -27; i--) g.lineTo(i * 10, waterline(i, time));
            g.closePath();
            g.clip();
            g.translate(x, y);
            g.rotate(100 * (phase - 0.5));
            monster.draw(phase, 0, prey, age);
            g.restore();
        }
        if (lastTime < 0.55 && time >= 0.55 && time < 1.62) soundManager.playSeaBreach();
        if (lastTime < 1.62 && time >= 1.62) soundManager.playSeaPlunge(false);
        lastTime = time;
        // La schiuma segue lo stesso profilo che nasconde la parte sommersa.
        if (time > 0.53 && time < 1.91)
        {
            g.save();
            g.setGlobalAlpha(SeaHunt.ease((time - 0.53) / 0.22) * SeaHunt.ease((1.91 - time) / 0.27));
            for (int k = -24; k <= 13; k++)
            {
                double d = k - x / 10;
                if (Math.abs(d) >= 11) continue;
                double r = (1 - d*d / 121) * (4 + 1.8 * Math.cos(k * 2.7 + 7 * time));
                g.setFill(SPRAY);
                g.fillOval(k * 10 - 1.9*r, waterline(k, time) - r, 3.8*r, 2*r);
                g.setFill(FOAM);
                g.fillOval(k * 10 - 1.4*r, waterline(k, time) - r, 2.8*r, r);
            }
            g.restore();
        }
        prey.spray(g, age);
        g.translate(0, 21);
        splash(-104, time - 0.55, 0.76);
        splash(-16, time - 1.62, 1.15);
        g.restore();
    }

    private double waterline(int i, double time)
    {
        return 21 + 2.1 * Math.sin(i * 1.68 + time * 8) + 1.2 * Math.cos(i * 0.73 - time * 11);
    }

    // L'ombra si restringe e si schiarisce man mano che aumenta la distanza dall'acqua.
    private void shadow(double x, double y, double rise, double phase)
    {
        double altitude = Math.max(0, -y / rise);
        double opacity = Math.max(0, Math.min(1, Math.min(phase + 0.23, 1.22 - phase) * 4));
        double radius = 73 - 27 * altitude;
        g.save();
        g.translate(x + 13 * altitude, 0);
        g.setFill(Color.rgb(3, 43, 82, 0.48 * opacity * (1 - 0.47 * altitude)));
        g.fillOval(-radius, -9, 2 * radius, 18);
        g.fillOval(-0.74 * radius, -5, 1.48 * radius, 11);
        g.setStroke(Color.rgb(106, 242, 252, 0.7 * opacity));
        g.setLineWidth(1.7);
        g.strokeLine(-radius, 3, -radius * 0.42, 3);
        g.strokeLine(radius * 0.28, -2, radius * 0.86, -2);
        g.restore();
    }

    private void bubbles(double x, double time)
    {
        g.setStroke(FOAM);
        g.setLineWidth(2.2);
        for (int i = 0; i < 12; i++)
        {
            double t = (time - i * 0.041) / 0.48;
            if (t >= 0 && t <= 1)
            {
                double size = 3 + 6 * t;
                g.strokeOval(x + 24 * Math.sin(i * 4 + t), 4 - t * (8 + i * 3), size, size);
            }
        }
    }

    // Due onde concentriche e gocce con velocità e tempi di caduta diversi.
    private void splash(double x, double elapsed, double size)
    {
        if (elapsed < 0 || elapsed > 1.26)
        {
            return;
        }
        g.save();
        g.translate(x, 0);
        g.scale(size, size);
        double alpha = Math.min(1, (1.26 - elapsed) * 1.25);
        Color foam = FOAM.deriveColor(0, 1, 1, alpha);
        for (int i = 0; i < 2; i++)
        {
            double radius = 12 + 48 * elapsed + i * 14;
            g.setLineWidth(3.2);
            g.setStroke(BLUE.deriveColor(0, 1, 1, alpha));
            g.strokeOval(-radius, -radius * 0.16 + 2, 2 * radius, radius * 0.32);
            g.setStroke(foam);
            g.strokeOval(-radius, -radius * 0.16, 2 * radius, radius * 0.32);
        }

        for (int i = -8; i <= 8; i++)
        {
            double t = elapsed / (0.72 + 0.17 * Math.cos(i * 3.2));
            if (t > 1)
            {
                continue;
            }
            double dx = i * (3 + 8 * t) + 8 * t * Math.sin(i);
            double dy = -(52 + 29 * Math.cos(8 * i)) * 4 * t * (1 - t);
            g.setStroke(foam);
            g.setLineWidth(3 + 1.6 * Math.sin(i * 5));
            g.strokeLine(dx, dy, dx + i * 0.5, dy + 12 * (2 * t - 1));
            if (i % 3 == 0)
            {
                g.setFill(foam);
                g.fillOval(dx - 3, dy - 4, 6, 6);
            }
        }

        double t = elapsed / 0.68;
        if (t > 0 && t < 1)
        {
            g.scale(0.85 + t * 1.3, 6 * t * (1 - t));
            g.beginPath();
            g.appendSVGPath("M-45 0 Q-28 -7 -50 -23 Q-42 -29 -23 -12 Q-39 -43 -24 -34 Q-6 -4 0 -12 Q8 -8 10 -24 Q17 -28 18 -15 C26 -25 28 -47 36 -39 Q41 -37 28 -11 Q42 -25 48 -18 Q32 -8 42 0 Q0 12 -45 0 Z");
            g.setFill(SPRAY);
            g.fill();
            g.setStroke(foam);
            g.setLineWidth(3);
            g.stroke();
            g.beginPath();
            g.appendSVGPath("M-34 -2 Q-15 0 -26 -16 Q-12 -7 -9 -6 L-9 -11 Q-2 0 7 -9 Q22 -2 31 -20 Q24 -4 34 -3 Q-4 9 -34 -2 Z");
            g.setFill(foam);
            g.fill();
        }
        g.restore();
    }
}
