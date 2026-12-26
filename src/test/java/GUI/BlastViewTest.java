package GUI;

import model.ExplosionInfo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlastViewTest
{
    @Test
    void missileKeepsOriginalImpactTimingAndCannotMoveTheMap()
    {
        var blast = new BlastView(new ExplosionInfo(3, 5, 1), 220, 700);
        assertFalse(blast.isManaged());
        assertTrue(blast.isMouseTransparent());
        var rings = new ArrayList<Integer>();
        blast.advance(0, rings::add);
        blast.advance(219.0 / 700, rings::add);
        assertEquals(List.of(0), rings);
        blast.advance(220.0 / 700, rings::add);
        assertEquals(List.of(0, 1), rings);
        blast.advance(1, rings::add);
        assertEquals(List.of(0, 1), rings);
        assertEquals(0, blast.getOpacity());
    }

    @Test
    void missedFramesRevealEachNuclearRingExactlyOnceEvenOutsideTheViewport()
    {
        var blast = new BlastView(new ExplosionInfo(0, 0, 4, true), 360, 2160);
        var rings = new ArrayList<Integer>();
        blast.advance(0.1, rings::add);
        assertEquals(List.of(0), rings);
        blast.advance(0.51, rings::add);
        blast.advance(0.51, rings::add);
        assertEquals(List.of(0, 1, 2, 3), rings);
        blast.setVisible(false);
        blast.advance(1, rings::add);
        assertEquals(List.of(0, 1, 2, 3, 4), rings);
        assertEquals(0, blast.getOpacity());
    }
}
