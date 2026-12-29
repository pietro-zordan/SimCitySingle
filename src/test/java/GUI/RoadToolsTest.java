package GUI;

import model.Road;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoadToolsTest
{
    @Test
    void congestionThresholdsFollowCapacity()
    {
        for (Road.Kind kind : Road.Kind.values())
        {
            int limit = kind.capacity * 4 / 5;
            assertEquals(RoadTools.GREEN, RoadTools.color(limit - 1, kind.capacity));
            assertEquals(RoadTools.AMBER, RoadTools.color(limit, kind.capacity));
            assertEquals(RoadTools.AMBER, RoadTools.color(kind.capacity, kind.capacity));
            assertEquals(RoadTools.RED, RoadTools.color(kind.capacity + 1, kind.capacity));
        }
    }
}
