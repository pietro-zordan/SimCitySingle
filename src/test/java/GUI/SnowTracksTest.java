package GUI;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static GUI.StreetTraffic.*;

class SnowTracksTest
{
    private final SnowTracks tracks = new SnowTracks();
    private final Cell cell = new Cell(2, 4);
    private final Lane lane = new Lane(cell, Direction.EAST, Direction.SOUTH, 31, false);
    private final Vehicle car = new Vehicle(1, lane);

    private boolean drive(double time, double progress)
    {
        car.opacity = 1;
        car.progress = progress;
        car.position = lane.point(progress);
        return tracks.update(time, 1, List.of(car), null);
    }

    @Test
    void aTurnLeavesTracksThatFadeEvenAfterTheCarIsGone()
    {
        assertFalse(drive(0, 0));
        assertFalse(drive(0.1, 0));
        assertTrue(drive(0.2, 0.25));
        assertTrue(tracks.update(2, 1, List.of(), null));
        assertFalse(tracks.update(5, 1, List.of(), null));
    }

    @Test
    void noTracksAfterDemolitionMeltingOrJumpingBetweenPositions()
    {
        assertFalse(drive(0, 0));
        assertTrue(drive(0.2, 0.25));
        tracks.erase(cell);
        assertFalse(drive(0.4, 0.50));
        assertTrue(drive(0.6, 0.75));
        assertFalse(tracks.update(0.7, 0, List.of(car), null));
        assertFalse(drive(0.8, 0));
        assertFalse(drive(1, 1));
    }
}
