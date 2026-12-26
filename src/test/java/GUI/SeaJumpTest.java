package GUI;

import audio.SoundManager;
import javafx.geometry.BoundingBox;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SeaJumpTest
{
    @Test
    void everyFifteenthJumpIsAcrobatic()
    {
        for (int jump = 1; jump <= 46; jump++)
        {
            boolean expected = jump == 15 || jump == 30 || jump == 45;
            assertEquals(expected, SeaJump.isAcrobatic(jump - 1));
        }
    }

    @Test
    void oneFullRollBetweenTakeoffAndLanding()
    {
        assertEquals(0, SeaJump.rollAngle(0.20));
        assertEquals(Math.PI, SeaJump.rollAngle(0.50), 1e-9);
        assertEquals(2 * Math.PI, SeaJump.rollAngle(0.80), 1e-9);
        for (int i = 1; i <= 100; i++)
        {
            assertTrue(SeaJump.rollAngle(i / 100.0) >= SeaJump.rollAngle((i - 1) / 100.0));
        }
    }

    @Test
    void splashSoundsFollowContactEvenWhenResizedOrRolling()
    {
        SoundManager audio = mock(SoundManager.class);
        SeaJump jump = new SeaJump(new Canvas(1400, 900).getGraphicsContext2D(), audio);
        var coast = new BoundingBox(421, 144, 558, 558);
        jump.draw(0.54, 1400, 900, coast);
        verifyNoInteractions(audio);
        jump.draw(0.56, 1400, 900, coast);
        jump.draw(0.56, 1400, 900, coast);
        jump.draw(1.40, 1400, 900, coast);
        verify(audio).playSeaBreach();
        verifyNoMoreInteractions(audio);
        jump.draw(2.10, 1400, 900, coast);
        jump.draw(2.10, 1400, 900, coast);
        verify(audio).playSeaPlunge(false);

        // Al quindicesimo salto il mostro è ancora in aria dopo 2,10 secondi.
        double roll = 14 * 3.35;
        jump.draw(roll + 0.6, 1400, 900, coast);
        jump.draw(roll + 2.10, 1400, 900, coast);
        verify(audio, times(2)).playSeaBreach();
        verifyNoMoreInteractions(audio);
        jump.draw(roll + 2.50, 1400, 900, coast);
        verify(audio).playSeaPlunge(true);
        verifyNoMoreInteractions(audio);
    }

    @Test
    void jumpUsesALocalCanvasThatFollowsTheWindowSize()
    {
        Canvas layer = new Canvas();
        var jump = new SeaJump(layer.getGraphicsContext2D(), mock(SoundManager.class));
        jump.draw(1.2, 1400, 900, new BoundingBox(421, 144, 558, 558));
        double width = layer.getWidth();
        double height = layer.getHeight();
        assertTrue(width > 0 && width < 700);
        assertTrue(height > 0 && height < 450);
        jump.draw(1.3, 1400, 900, new BoundingBox(421, 144, 558, 558));
        assertEquals(width, layer.getWidth());
        assertEquals(height, layer.getHeight());
        jump.draw(1.3, 700, 450, new BoundingBox(210.5, 72, 279, 279));
        assertEquals(width / 2, layer.getWidth(), 1);
        assertEquals(height / 2, layer.getHeight(), 1);
    }

    @Test
    void firstSplashStartsOnTheRipplesAndTravelsAwayFromTheCity()
    {
        var coast = new BoundingBox(456, 144, 565, 565);
        var layer = new Canvas();
        var jump = new SeaJump(layer.getGraphicsContext2D(), mock(SoundManager.class));
        for (var origin : new Point2D[]{new Point2D(370, 400), new Point2D(1090, 530),
                new Point2D(580, 105), new Point2D(900, 85)})
        {
            jump.reset();
            jump.opening(0.55, 1400, 900, coast, origin);
            boolean above = origin.getY() < coast.getMinY();
            double travel = above ? 420 : 238;
            double rise = above ? 112 : 175;
            double scale = layer.getWidth() / (travel + 300);
            double center = layer.getLayoutX() + layer.getWidth() / 2;
            double direction = origin.getX() < 700 ? -1 : 1;
            if (above) direction = -direction;
            // Le dimensioni del Canvas sono arrotondate al pixel superiore.
            assertEquals(origin.getX(), center - direction * 0.37 * travel * scale, 1);
            assertEquals(origin.getY(), layer.getLayoutY() + (rise + 138) * scale, 1.5);
        }
    }
}
