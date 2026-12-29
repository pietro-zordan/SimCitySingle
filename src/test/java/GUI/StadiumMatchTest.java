package GUI;

import GUI.StreetTraffic.Cell;
import audio.SoundManager;
import model.Stadium;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StadiumMatchTest
{
    private static final model.FootballMatch win = new model.FootballMatch("LAballers", "HAH");
    private static final model.FootballMatch draw = new model.FootballMatch("TokyoPlayers", "HAh");
    private final StadiumMatch match = new StadiumMatch();
    private final SoundManager sound = mock(SoundManager.class);

    private void build(int start, int work)
    {
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                match.updateCell(new Cell(r, c + start), (c + start) * 31, r * 31, new Stadium.Section(r, c, work));
    }

    @Test
    void whistlesOnlyOnceAtKickoffAndAtNaturalFullTime()
    {
        build(0, 5);
        for (double t : new double[]{0, 0.1, 0.25, 47.8, -1, -1}) match.advance(t, win, true, sound);
        verify(sound).playKickoff();
        verify(sound).playFullTime();
        clearInvocations(sound);
        match.advance(27, draw, true, sound);
        match.cancel();
        match.advance(-1, draw, true, sound);
        verifyNoInteractions(sound);
    }

    @Test
    void zoomFollowsTheLiveFixtureUntilTheWhistle()
    {
        build(5, Stadium.BUILD_TICKS);
        assertFalse(match.playingAt(1,6));
        match.advance(3, win, true, sound);
        assertTrue(match.playingAt(1,6));
        assertFalse(match.playingAt(1,1));
        match.advance(-1, win, true, sound);
        assertFalse(match.playingAt(1,6));
    }

    @Test
    void requiresAllNineCompletedSections()
    {
        build(0, 4);
        assertFalse(match.hasOpenStadium());
        build(0, 5);
        assertTrue(match.hasOpenStadium());
        match.advance(3, win, true, sound);
        assertTrue(match.active());
        match.updateCell(new Cell(2, 1), 31, 62, null);
        match.advance(4, win, true, sound);
        assertFalse(match.active());
        verify(sound).stopStadiumWave();
    }

    @Test
    void oneCheerPerGoalAcrossAllStadiumsAndNoReplayAfterInterruption()
    {
        build(0, 5);
        build(5, 5);
        for (double t : new double[]{9.4, 9.51, 9.6, 25.55, 25.65, 41.6})
            match.advance(t, win, true, sound);
        match.advance(41.7, win, false, sound);
        match.advance(41.8, win, true, sound);
        match.advance(-1, win, true, sound);
        verify(sound, times(3)).playStadiumWave(anyDouble());
        assertFalse(match.active());
    }

    @Test
    void noCheerForASaveOrLoadingMidCelebration()
    {
        build(0, 5);
        match.advance(25.6, draw, true, sound);
        match.advance(41.4, draw, true, sound);
        match.advance(41.6, draw, true, sound);
        assertEquals(2, MatchArt.goals(41.6, draw));
        assertEquals(-1, MatchArt.sinceGoal(41.6, draw));
        verifyNoInteractions(sound);
    }
}
