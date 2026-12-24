package GUI;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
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
    private final GraphicsContext g;

    SeaMonster(GraphicsContext graphics)
    {
        g = graphics;
    }

    // Il centro del disegno coincide con il punto della traiettoria calcolato per il salto.
    void draw(double phase)
    {
        g.save();
        g.translate(-120, -70);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setStroke(INK);
        double kick = Math.sin(phase * Math.PI * 3);
        double flap = Math.sin(phase * Math.PI * 4);
        tail(kick);
        leg(86, 62, 0.78, -16 * kick);
        pivot(174, 28, 8 * flap);
        shape(SKIN, 4, "M166 25 Q227 -6 237 29 Q216 17 173 38 Z");
        shape(TEAL, 0, "M177 29 Q216 11 231 25 Q210 22 177 35 Z");
        g.restore();

        shape(TEAL, 4, "M64 57 Q76 24 118 26 Q147 10 182 27 L150 98 Q89 97 64 57 Z");
        shape(DARK, 0, "M74 59 Q94 80 135 66 L148 95 Q89 94 74 59");
        shape(SKIN, 0, "M74 44 Q100 17 150 26 L116 35 Q98 34 74 44");
        for (int i = 0; i < 4; i++)
        {
            pivot(86 + 15 * i, 31 - i * 2, i * 7 - 15);
            g.translate(86 + 15 * i, 31 - i * 2);
            shape(SKIN, 3, "M-5 0 Q-14 -14 -6 -11 Q-3 -18 1 -11 Q9 -13 3 0 Z");
            g.restore();
        }
        leg(104, 69, 1, 13 * kick);
        head();
        pivot(115, 34, 7 * flap);
        shape(TEAL, 4, "M124 31 Q107 27 76 9 Q28 12 3 35 Q40 17 71 21 Q94 37 120 39");
        shape(LIGHT, 0, "M14 28 Q33 14 75 11 L110 29 L72 16 Q37 17 14 28");
        shape(DARK, 0, "M69 19 L111 34 L89 29 Z");
        g.restore();
        g.restore();
    }

    private void tail(double kick)
    {
        pivot(78, 50, 20 * kick);
        shape(TEAL, 4, "M91 33 Q77 30 64 42 L54 39 L55 49 L41 48 L43 58 L31 61 L34 70 L23 77 L28 83 L24 102 Q43 65 88 64 Z");
        shape(SKIN, 0, "M29 87 Q43 49 81 42 L79 50 Q47 55 29 87");
        shape(LIGHT, 0, "M35 74 Q52 50 68 50 Q52 55 35 74");
        g.restore();
    }

    // Zampe palmate con tre dita e ombra sotto la coscia.
    private void leg(double x, double y, double size, double angle)
    {
        g.save();
        g.translate(x, y);
        g.scale(size, size);
        g.rotate(angle);
        shape(TEAL, 4, "M9 -26 Q-18 -14 -11 8 L-3 19 L-2 43 L-14 54 Q-19 62 -10 59 L0 54 L4 64 Q10 69 11 59 L10 54 L23 58 Q32 54 21 50 L8 43 L5 17 Q18 -9 9 -26");
        shape(SKIN, 0, "M6 -22 Q-16 -4 -4 10 Q-5 -3 9 -8 Z M0 20 L2 46 L-11 56 L5 49 Z");
        shape(LIGHT, 0, "M-9 -6 Q-9 -16 6 -19 L-4 -9 Z");
        shape(DARK, 0, "M-4 3 L9 -4 L8 2 Z M-3 10 L7 6 L5 11 Z M0 17 L5 14 L3 28 Z");
        g.restore();
    }

    private void head()
    {
        shape(SKIN, 5, "M114 44 Q118 22 149 18 L144 9 Q146 3 151 9 Q159 1 159 10 L156 17 Q219 13 224 54 L211 73 L143 98 Q104 91 114 44 Z");
        shape(TEAL, 0, "M115 53 Q121 38 139 35 L158 47 Q201 37 218 46 L163 77 L140 96 Q108 85 115 53");
        shape(DARK, 0, "M116 69 L129 60 L122 74 L132 69 L127 85 L141 78 L139 95 Q118 87 116 69");
        shape(LIGHT, 0, "M153 23 Q187 14 211 35 Q181 23 162 30 Z M182 32 L203 35 L188 37 Z");
        shape(INK, 0, "M164 39 Q171 33 177 38 L170 48 Z M210 37 L217 41 L215 47 Z");
        g.setFill(TEAL);
        g.fillOval(181, 38, 4, 3);
        g.fillOval(154, 49, 5, 3);
        g.fillOval(129, 59, 4, 4);
        g.fillOval(162, 31, 4, 3);
        shape(INK, 0, "M127 53 Q131 24 147 31 L154 41 Q140 65 127 53");
        shape(GOLD, 2, "M132 50 Q132 32 146 35 Q152 48 140 53 Q134 55 132 50");
        g.setFill(INK);
        g.fillOval(139, 37, 7, 13);
        g.setFill(IVORY);
        g.fillOval(137, 37, 5, 5);
        shape(LIGHT, 0, "M124 47 Q130 23 144 28 Q131 31 124 47");
        mouth();
    }

    // Le due file di denti sfalsate lasciano visibile la lingua.
    private void mouth()
    {
        shape(DARK, 5, "M136 90 Q138 54 220 50 L228 92 Q213 133 151 108 L135 97 Z");
        shape(SKIN, 0, "M140 93 Q192 123 225 91 Q205 129 143 101 Z");
        shape(THROAT, 4, "M138 89 Q142 58 221 52 Q216 67 225 80 Q230 103 196 106 Q153 105 138 89");
        shape(GUM, 0, "M143 88 Q155 60 218 56 Q162 70 160 85 L219 83 L216 65 Q244 114 167 100 Z");
        shape(TONGUE, 2, "M151 92 C156 75 171 74 181 78 Q212 71 215 100 Q190 112 151 92");
        shape(PINK, 0, "M159 86 Q168 75 180 81 L170 82 Z M189 81 Q203 77 207 89 Z");
        shape(GUM, 0, "M178 79 Q187 82 188 94 L182 85 Z");
        shape(IVORY, 2.4, "M147 73 L154 69 L154 82 Z M157 66 L165 63 L165 76 Z M169 61 L179 58 L177 80 Z M183 58 L191 56 L190 70 Z M195 56 L204 54 L203 70 Z M208 54 L218 53 L214 75 Z");
        shape(IVORY, 2.4, "M144 92 L144 82 L153 96 Z M155 97 L155 84 L163 100 Z M168 102 L166 80 L177 104 Z M182 105 L184 91 L191 105 Z M197 105 L202 82 L206 104 Z M212 102 L216 87 L219 98 Z M221 95 L224 81 L225 89 Z");
        shape(LIGHT, 0, "M149 102 Q177 113 205 109 Q186 118 149 102");
    }

    // Ruota il prossimo elemento intorno al suo punto di attacco.
    private void pivot(double x, double y, double angle)
    {
        g.save();
        g.translate(x, y);
        g.rotate(angle);
        g.translate(-x, -y);
    }

    private void shape(Color fill, double outline, String path)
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
