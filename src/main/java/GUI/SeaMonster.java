package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineJoin;

// Disegno a inchiostro in coordinate 240 x 140. Le parti mobili ruotano attorno alle articolazioni.
final class SeaMonster
{
    private static final Color INK = Color.web("#061c31");
    private static final Color DARK = Color.web("#09445a");
    private static final Color TEAL = Color.web("#077e85");
    private static final Color SKIN = Color.web("#13c4ae");
    private static final Color LIGHT = Color.web("#88ffe1");
    private static final Color IVORY = Color.web("#fffbd7");
    private static final Color GOLD = Color.web("#ffc536");
    private static final Color THROAT = Color.web("#400e28");
    private static final Color GUM = Color.web("#ac2340");
    private static final Color TONGUE = Color.web("#ff5360");
    private static final Color PINK = Color.web("#ffadb0");
    private static final Color SHADE = Color.web("#073648");
    private static final Color MINT = Color.web("#44ead1");
    private static final Color PAPER = Color.web("#fffef2");
    private static final Color ENAMEL = Color.web("#9ad6ce");
    private static final Paint CHEEK = new RadialGradient(0, 0, 166, 15, 87, false, CycleMethod.NO_CYCLE,
            new Stop(0, LIGHT), new Stop(0.33, SKIN), new Stop(0.83, TEAL), new Stop(1, DARK));
    private static final Paint IRIS = new RadialGradient(0, 0, 140, 46, 10, false, CycleMethod.NO_CYCLE,
            new Stop(0.25, IVORY), new Stop(0.7, GOLD), new Stop(1, Color.web("#e47712")));
    private final GraphicsContext g;

    SeaMonster(GraphicsContext graphics)
    {
        g = graphics;
    }

    // Il centro del disegno coincide con il punto della traiettoria calcolato per il salto.
    void draw(double phase, double roll)
    {
        draw(phase, roll, null, 0);
    }

    void draw(double phase, double roll, SeaHunt prey, double age)
    {
        g.save();
        g.translate(-120, -70);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setStroke(INK);
        double arch = Math.sin(phase * Math.PI);
        double kick = Math.sin(phase * Math.PI * 2 - 0.45);
        double flap = Math.sin(phase * Math.PI * 3 - 0.56);
        double turn = arch * arch;
        double vertical = Math.cos(roll);
        double depth = Math.sin(roll);
        if (roll > 0 && roll < 2 * Math.PI)
        {
            drawSpiral(roll);
        }

        // Il fianco si accorcia in prospettiva quando il muso si gira verso chi guarda.
        g.save();
        g.translate(128, 62);
        g.rotate(13 * kick);
        g.scale(1.09 - 0.16 * turn, 0.9 + 0.12 * turn);
        g.translate(-128, -62);
        // Il piano della coda e quello delle zampe ruotano attorno al dorso.
        g.save();
        project(56, vertical, 0);
        tail(Math.sin((phase - 0.12) * Math.PI * 2));
        g.restore();
        g.save();
        project(60, vertical - 0.47 * depth, -18 * depth);
        leg(86, 62, 0.78, 44 + 19 * kick, true);
        g.restore();
        g.save();
        project(60, vertical, -25 * depth);
        pivot(174, 28, 12 * flap);
        shape(TEAL, 4, "M166 25 Q227 -6 237 29 Q216 17 173 38 Z");
        shape(SKIN, 0, "M177 23 Q218 2 232 22 Q217 11 177 29 Z");
        shape(LIGHT, 0, "M187 19 Q221 6 229 19 Q215 11 187 21 Z");
        g.restore();
        g.restore();

        shape(TEAL, 4, "M64 57 Q76 24 118 26 Q147 10 182 27 L150 98 Q89 97 64 57 Z");
        shape(DARK, 0, "M74 59 Q94 80 135 66 L148 95 Q89 94 74 59");
        shape(SKIN, 0, "M74 44 Q100 17 150 26 L116 35 Q98 34 74 44");
        shape(SKIN, 0, "M68 55 Q76 69 102 76 Q81 76 68 55 M72 50 Q88 38 107 41 Q87 41 72 50");
        hatch(72, 53, 6, 3.8, 8);
        g.save();
        project(60, vertical, 0);
        for (int i = 0; i < 4; i++)
        {
            pivot(86 + 15 * i, 31 - i * 2, i * 7 - 15);
            g.translate(86 + 15 * i, 31 - i * 2);
            shape(SKIN, 3, "M-5 0 Q-14 -14 -6 -11 Q-3 -18 1 -11 Q9 -13 3 0 Z");
            g.restore();
        }
        g.restore();
        g.save();
        project(60, vertical + 0.47 * depth, 18 * depth);
        leg(100, 68, 0.92 + 0.15 * turn, 5 + 29 * kick, false);
        g.restore();
        g.restore();

        // La testa precede il corpo nella picchiata. La pinna più vicina si apre in volo.
        pivot(125, 59, -7 * kick);
        g.translate(124, 56);
        g.scale(0.9 + 0.17 * turn, 0.92 + 0.13 * turn);
        g.translate(-124, -56);
        // Il muso è rivolto verso il giocatore, perciò la rotazione si vede frontalmente.
        pivot(168, 63, Math.toDegrees(roll));
        head(phase, turn, prey, age);
        g.restore();
        g.restore();
        g.save();
        project(60, vertical, 25 * depth);
        pivot(119, 35, 18 * flap + 5);
        g.translate(119, 35);
        g.scale(0.81 + 0.2 * arch, 0.82 + 0.25 * arch);
        g.translate(-119, -35);
        shape(TEAL, 4, "M128 31 Q107 27 76 9 Q28 12 3 35 Q40 17 71 21 Q94 37 124 39 Q129 38 128 31 Z");
        shape(LIGHT, 0, "M14 28 Q33 14 75 11 L110 29 L72 16 Q37 17 14 28");
        shape(DARK, 0, "M69 19 L111 34 L89 29 Z M22 27 L58 17 L71 20 Q47 20 22 27");
        shape(PAPER, 0, "M40 18 L73 10 L80 14 L70 13 Z");
        hatch(79, 16, 6, 4, 5);
        g.restore();
        g.restore();
        g.restore();
    }

    // Proiezione sullo schermo dopo la rotazione lungo l'asse muso-coda.
    private void project(double axisY, double height, double offset)
    {
        g.translate(0, axisY + offset);
        g.scale(1, height);
        g.translate(0, -axisY);
    }

    // Due scie di gocce seguono la rotazione e si assottigliano verso le estremità.
    private void drawSpiral(double roll)
    {
        double intensity = Math.sin(roll / 2);
        g.save();
        for (int band = 0; band < 2; band++)
        {
            double angle = roll + band * Math.PI;
            for (int i = 0; i < 14; i++)
            {
                double a = angle - i * 0.13;
                double x = 70 + band * 46 + 32 * Math.sin(a) - i * 2;
                double y = 62 - 88 * Math.cos(a);
                double radius = (3.4 - i * 0.2) * intensity;
                g.setFill(i % 3 == 0 ? PAPER : LIGHT);
                g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
            }
        }
        g.restore();
    }

    // Tratti d'inchiostro a punta che seguono il volume delle zone in ombra.
    private void hatch(double x, double y, int count, double spacing, double length)
    {
        g.save();
        g.translate(x, y);
        g.setFill(SHADE);
        for (int i = 0; i < count; i++)
        {
            double h = length * (0.72 + 0.3 * Math.sin(i * 1.6));
            g.beginPath();
            g.moveTo(0, 0);
            g.quadraticCurveTo(-1, h * 0.5, -4, h);
            g.lineTo(-1.6, h * 0.75);
            g.closePath();
            g.fill();
            g.translate(spacing, 1.45);
        }
        g.restore();
    }

    private void tail(double kick)
    {
        pivot(78, 50, 26 * kick - 14);
        shape(TEAL, 4, "M91 33 Q77 30 64 42 L54 39 L55 49 L41 48 L43 58 L31 61 L34 70 L23 77 L28 83 L24 102 Q43 65 88 64 Z");
        shape(SKIN, 0, "M29 87 Q43 49 81 42 L79 50 Q47 55 29 87");
        shape(DARK, 0, "M26 94 Q44 59 81 53 L80 61 Q48 63 26 94");
        shape(MINT, 0, "M35 70 Q37 64 41 63 L39 70 Z M47 56 L49 51 L54 53 Z M57 47 L57 42 L61 45 Z");
        shape(LIGHT, 0, "M35 74 Q52 50 68 50 Q52 55 35 74");
        g.restore();
    }

    // Zampe palmate con tre dita e ombra sotto la coscia.
    private void leg(double x, double y, double size, double angle, boolean far)
    {
        g.save();
        g.translate(x, y);
        g.scale(size, size);
        g.rotate(angle);
        shape(far ? DARK : TEAL, 4, "M9 -26 Q-18 -14 -11 8 L-3 19 L-2 43 L-14 54 Q-19 62 -10 59 L0 54 L4 64 Q10 69 11 59 L10 54 L23 58 Q32 54 21 50 L8 43 L5 17 Q18 -9 9 -26");
        if (far)
        {
            shape(TEAL, 0, "M0 17 L2 46 L-11 56 L5 49 Z M6 48 L17 53 L9 52 Z");
            g.restore();
            return;
        }
        shape(SKIN, 0, "M6 -22 Q-16 -4 -4 10 Q-5 -3 9 -8 Z M0 20 L2 46 L-11 56 L5 49 Z");
        shape(LIGHT, 0, "M-9 -6 Q-9 -16 6 -19 L-4 -9 Z");
        shape(MINT, 0, "M-10 55 L-3 53 L-12 57 Z M2 54 L7 61 L5 62 Z M9 49 L20 53 L13 53 Z");
        shape(DARK, 0, "M-4 3 L9 -4 L8 2 Z M-3 10 L7 6 L5 11 Z M0 17 L5 14 L3 28 Z");
        g.restore();
    }

    private void head(double phase, double turn, SeaHunt prey, double age)
    {
        shape(CHEEK, 4.5, "M114 44 Q118 22 149 18 L144 9 Q146 3 151 9 Q159 1 159 10 L156 17 Q219 13 224 54 L211 73 L143 98 Q104 91 114 44 Z");
        shape(TEAL, 0, "M115 53 Q121 38 139 35 L158 47 Q201 37 218 46 L163 77 L140 96 Q108 85 115 53");
        shape(DARK, 0, "M116 69 L129 60 L122 74 L132 69 L127 85 L141 78 L139 95 Q118 87 116 69");
        shape(LIGHT, 0, "M153 23 Q187 14 211 35 Q181 23 162 30 Z M182 32 L203 35 L188 37 Z");
        shape(PAPER, 0, "M155 24 Q176 17 191 24 Q171 22 155 26 Z M118 49 Q119 33 130 29 Q122 37 118 49");
        shape(MINT, 0, "M117 65 Q118 77 128 86 Q117 82 117 65 M159 35 Q168 28 176 34 Q166 32 159 35");
        shape(INK, 0, "M164 39 Q171 33 177 38 L170 48 Z M210 37 L217 41 L215 47 Z");
        g.setFill(TEAL);
        g.fillOval(181, 38, 4, 3);
        g.fillOval(154, 49, 5, 3);
        g.fillOval(129, 59, 4, 4);
        g.fillOval(162, 31, 4, 3);
        hatch(121, 67, 6, 2.4, 9);
        hatch(192, 38, 5, 3.3, 5);
        shape(SHADE, 0, "M123 56 Q134 67 153 49 Q146 62 133 62 Z");
        shape(LIGHT, 0, "M125 54 Q134 63 146 55 Q135 64 125 54");
        shape(INK, 0, "M127 53 Q131 24 147 31 L154 41 Q140 65 127 53");
        shape(IRIS, 1.8, "M132 50 Q132 32 146 35 Q152 48 140 53 Q134 55 132 50");
        g.setFill(INK);
        g.fillOval(141 - 3 * turn, 37 + 2 * phase, 7, 13);
        g.setFill(PAPER);
        g.fillOval(137, 37, 5, 5);
        g.fillOval(142, 46, 2.1, 2.1);
        shape(LIGHT, 0, "M124 47 Q130 23 144 28 Q131 31 124 47");
        shape(INK, 0, "M121 45 Q127 25 147 29 L139 25 Q126 26 121 45");
        shape(MINT, 0, "M155 51 Q188 39 217 46 Q190 42 155 53");
        double opening = 0.52 + 0.57 * turn;
        if (prey != null)
        {
            // Le fauci scattano al contatto. Il rigonfiamento scorre dalla guancia al collo.
            double close = SeaHunt.ease((age + 0.035) / 0.185);
            opening = opening * (1 - close) + 0.16 * close;
            if (age > 0.06 && age < 0.46)
            {
                double u = (age - 0.06) / 0.4;
                double r = 17 * Math.sin(Math.PI * u);
                g.setFill(TEAL);
                g.fillOval(156 - 40*u - r, 72 - r, 2*r, 2*r);
                g.setFill(SKIN);
                g.fillOval(156 - 40*u - r, 72 - r, 1.55*r, 1.28*r);
            }
        }
        mouth(opening, prey, age);
    }

    // La mandibola si abbassa al culmine del salto e si richiude prima di immergersi.
    private void mouth(double opening, SeaHunt prey, double age)
    {
        g.save();
        g.translate(0, 51);
        g.scale(1, opening);
        g.translate(0, -51);
        shape(DARK, 4.5, "M136 90 Q138 54 220 50 L228 92 Q213 133 151 108 L135 97 Z");
        shape(SKIN, 0, "M140 93 Q192 123 225 91 Q205 129 143 101 Z");
        shape(THROAT, 4, "M138 89 Q142 58 221 52 Q216 67 225 80 Q230 103 196 106 Q153 105 138 89");
        shape(INK, 0, "M151 86 Q156 65 204 63 L196 89 Z");
        shape(GUM, 0, "M143 88 Q155 60 218 56 Q162 70 160 85 L219 83 L216 65 Q244 114 167 100 Z");
        shape(TONGUE, 2, "M151 92 C156 75 171 74 181 78 Q212 71 215 100 Q190 112 151 92");
        shape(PINK, 0, "M159 86 Q168 75 180 81 L170 82 Z M189 81 Q203 77 207 89 Z");
        shape(GUM, 0, "M178 79 Q187 82 188 94 L182 85 Z M153 89 Q182 104 213 96 Q188 115 153 89");
        shape(PAPER, 0, "M161 84 Q166 79 174 81 L167 82 Z M199 84 L206 88 L203 84 Z");
        if (prey != null) prey.drawHull(g, age);
        shape(IVORY, 2.4, "M147 73 L154 69 L154 82 Z M157 66 L165 63 L165 76 Z M169 61 L179 58 L177 80 Z M183 58 L191 56 L190 70 Z M195 56 L204 54 L203 70 Z M208 54 L218 53 L214 75 Z");
        shape(IVORY, 2.4, "M144 92 L144 82 L153 96 Z M155 97 L155 84 L163 100 Z M168 102 L166 80 L177 104 Z M182 105 L184 91 L191 105 Z M197 105 L202 82 L206 104 Z M212 102 L216 87 L219 98 Z M221 95 L224 81 L225 89 Z");
        shape(ENAMEL, 0, "M171 62 L177 60 L175 65 Z M210 55 L216 54 L215 60 Z M168 88 L174 102 L170 101 Z M202 90 L204 102 L201 103 Z");
        shape(LIGHT, 0, "M149 102 Q177 113 205 109 Q186 118 149 102");
        g.restore();
    }

    // Ruota il prossimo elemento intorno al suo punto di attacco.
    private void pivot(double x, double y, double angle)
    {
        g.save();
        g.translate(x, y);
        g.rotate(angle);
        g.translate(-x, -y);
    }

    private void shape(Paint fill, double outline, String path)
    {
        g.beginPath();
        g.appendSVGPath(path);
        g.setFill(fill);
        g.fill();
        if (outline > 0)
        {
            g.setLineWidth(outline);
            g.stroke();
        }
    }
}
