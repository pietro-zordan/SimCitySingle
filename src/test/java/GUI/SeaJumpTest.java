package GUI;

import audio.SoundManager;
import javafx.geometry.BoundingBox;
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
}
