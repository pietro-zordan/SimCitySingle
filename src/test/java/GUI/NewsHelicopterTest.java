package GUI;

import Events.EventType;
import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewsHelicopterTest
{
    @Test
    void cityCoverageOnlyDrawsForFiresAndEarthquakes()
    {
        Random random = mock(Random.class);
        when(random.nextInt(3)).thenReturn(0, 1, 2);
        when(random.nextBoolean()).thenReturn(true, false);
        assertTrue(NewsHelicopter.selected(EventType.FIRE, random));
        assertFalse(NewsHelicopter.selected(EventType.FIRE, random));
        assertFalse(NewsHelicopter.selected(EventType.FIRE, random));
        assertTrue(NewsHelicopter.selected(EventType.EARTHQUAKE, random));
        assertFalse(NewsHelicopter.selected(EventType.EARTHQUAKE, random));
        for (var event : EventType.values())
            if (event != EventType.FIRE && event != EventType.EARTHQUAKE)
                assertFalse(NewsHelicopter.selected(event, random));
        assertFalse(NewsHelicopter.selected(null, random));
    }

    @Test
    void dodgeDependsOnVisibleSizeAndOnlyAppliesDuringJump()
    {
        assertFalse(NewsHelicopter.tooClose(25, 1, 1, false));
        assertTrue(NewsHelicopter.tooClose(105, 1, 1, true));
        assertFalse(NewsHelicopter.tooClose(105, 0.5, 0.5, true));
        assertFalse(NewsHelicopter.tooClose(190, 1, 1, true));
    }
}
