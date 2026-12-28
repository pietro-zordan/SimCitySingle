package GUI;

import model.FootballMatch;
import model.MatchCalendar;
import model.Stadium;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FootballResultTest
{
    @Test
    void fireworksAgreeWithFinalScoreAgainstEveryOpponent()
    {
        String[] names = {"LAballers", "MilanFottBall", "TokyoPlayers"};
        for (int team = 0; team < names.length; team++)
        {
            int wins = 0, draws = 0, losses = 0;
            for (int i = team; i < 9; i += 3)
            {
                var game = FootballMatch.at(i);
                assertEquals(names[team], game.opponent());
                int total = MatchArt.goals(MatchCalendar.DURATION, i);
                int home = game.homeGoals(total);
                int away = total - home;
                assertEquals(home > away, game.homeWins());
                if (home > away) wins++;
                else if (home == away) draws++;
                else losses++;
            }
            assertEquals(1, wins);
            assertEquals(1, draws);
            assertEquals(1, losses);
        }
    }

    @Test
    void onlyCompleteMatchesHaveAFinalScore()
    {
        var match = new StadiumMatch();
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                match.updateCell(new StreetTraffic.Cell(r, c), 31*c, 31*r, new Stadium.Section(r, c, 5));
        match.advance(-1, 0, true, null);
        assertFalse(match.finished());
        match.advance(47.9, 0, true, null);
        assertFalse(match.finished());
        match.advance(-1, 0, true, null);
        assertTrue(match.finished());
        match.advance(43, 1, true, null);
        match.updateCell(new StreetTraffic.Cell(1, 1), 31, 31, null);
        match.advance(-1, 1, true, null);
        assertFalse(match.finished());
    }

    @Test
    void cityGoesDarkBeforeFirstBurstAndRecoversEvenIfTheShowIsInterrupted()
    {
        double dimming = DayNightView.advanceDimming(0, true, 0.425);
        assertEquals(0.5, dimming, 1e-9);
        assertEquals(0, DayNightView.advanceDimming(dimming, false, 0.7));
        dimming = DayNightView.advanceDimming(dimming, true, 0.45);
        assertEquals(1, dimming);
        assertEquals(1, DayNightView.advanceDimming(dimming, true, 10));
        assertEquals(0.5, DayNightView.advanceDimming(dimming, false, 0.625), 1e-9);
        assertEquals(0, DayNightView.advanceDimming(dimming, false, 1.25));
    }

    @Test
    void manualFireworksDoNotRequireAMatchAndDoNotReplayOnOverlappingVictory()
    {
        assertEquals(-1, MatchDisplay.fireworksTime(10, Double.NEGATIVE_INFINITY, -1));
        assertEquals(2, MatchDisplay.fireworksTime(12, 10, -1));
        assertEquals(9, MatchDisplay.fireworksTime(19, 10, 1));
        assertEquals(-1, MatchDisplay.fireworksTime(10 + VictoryFireworks.DURATION, 10, -1));
        assertEquals(-1, MatchDisplay.fireworksTime(22, 10, 4));
        assertEquals(1, MatchDisplay.fireworksTime(40, 10, 1));
    }
}
