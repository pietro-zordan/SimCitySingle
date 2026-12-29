package model;

import com.google.gson.Gson;
import controller.Controller;
import model.FootballMatch.Market;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;
import progress.Progress;
import static org.junit.jupiter.api.Assertions.*;

class FootballBetTest
{
    private Controller city()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 3, 4);
        grid.placeConstruction(new PowerPlant(), 2, 4);
        grid.placeConstruction(new Casino(), 3, 5);
        var stadium = new Stadium();
        stadium.restoreWork(5);
        grid.placeConstruction(stadium, 5, 5);
        Controller c = new Controller(grid, new StandardPolicy(), 100000, 850, 0);
        c.matchCalendar().update(20, true);
        return c;
    }

    @Test void invitationAtFirstLightStaysOpenUntilKickoffEvenAfterReload()
    {
        var c = city();
        double kickoff = c.matchCalendar().kickoff(1);
        c.matchCalendar().update(kickoff-200.01,true);
        assertFalse(c.updateFootball());
        c.matchCalendar().update(kickoff-200,true);
        assertTrue(c.updateFootball());
        assertEquals(1,c.matchCalendar().openRound());
        c = c.createProgress().restoreController();
        c.matchCalendar().update(kickoff-0.1,true);
        assertFalse(c.updateFootball());
        c.placeBet(1,Market.RESULT,1,100);
        c.matchCalendar().update(kickoff,true);
        assertEquals(-1,c.matchCalendar().openRound());
        var calendar = c.matchCalendar();
        assertThrows(IllegalStateException.class, () -> calendar.bet(
                new City(new Grid(), new StandardPolicy()),1,Market.RESULT,0,100));
    }

    @Test void allOddsMatchTheDistribution()
    {
        for (int r = 0; r < 3; r++)
        {
            var scores = new int[8];
            for (int i = 0; i < 100; i++) scores[FootballMatch.scoreForRoll(r,i).ordinal()]++;
            for (int i = 0; i < scores.length; i++)
            {
                assertTrue(scores[i] > 0);
                assertEquals(scores[i], FootballMatch.probability(r, Market.SCORE, i));
            }
        }
    }

    @Test void oneInvitationAndOneFullBudgetBetSettlesAfterReloadAndSkip()
    {
        for (Market market : Market.values())
        {
            var game = city();
            assertTrue(game.updateFootball());
            assertFalse(game.updateFootball());
            var match = game.matchCalendar().game();
            game.placeBet(0, market, match.score().pick(market), 100000);
            assertEquals(0, game.getBudget());
            long expected = game.matchCalendar().ticket().payout();
            Gson gson = new Gson();
            var restored = gson.fromJson(gson.toJson(game.createProgress()), Progress.class).restoreController();
            assertFalse(restored.updateFootball());
            restored.matchCalendar().update(180, true);
            assertEquals(match, restored.matchCalendar().game());
            restored.matchCalendar().skipMatch();
            assertTrue(restored.updateFootball());
            assertFalse(restored.updateFootball());
            assertEquals(expected, restored.getBudget());
        }
    }

    @Test void newDayRequiredAndNoBetsOnFriendliesOrAfterKickoff()
    {
        var c = city();
        assertFalse(c.matchCalendar().startFriendly(false));
        c.placeBet(0, Market.RESULT, 0, 100);
        assertThrows(IllegalStateException.class, () -> c.placeBet(0, Market.GOALS, 1, 200));
        c.matchCalendar().startFriendly(true);
        c.matchCalendar().update(70,true);
        c.updateFootball();
        assertNotNull(c.matchCalendar().ticket());
        c.matchCalendar().update(219,true);
        c.updateFootball();
        assertNull(c.matchCalendar().ticket());
        assertThrows(IllegalStateException.class, () -> c.placeBet(0, Market.GOALS, 1, 200));
        assertEquals(-1, c.matchCalendar().openRound());
        c.matchCalendar().update(2100,true);
        assertEquals(1, c.matchCalendar().openRound());
        assertTrue(c.updateFootball());
    }

    @Test void losingTheStadiumRefundsExactlyOnce()
    {
        var c = city();
        assertThrows(IllegalArgumentException.class, () -> c.placeBet(0, Market.GOALS, 0, 100001));
        c.placeBet(0, Market.GOALS, 0, 500);
        c.removeConstruction(5,5);
        assertTrue(c.updateFootball());
        assertFalse(c.updateFootball());
        assertEquals(100000,c.getBudget());
        var saved = c.createProgress().restoreController().matchCalendar();
        assertEquals(0, saved.firstKickoff());
        assertEquals(1, saved.stadiumGeneration());
        assertEquals(0, saved.refundedRound());
        var city = new City(new Grid(), new StandardPolicy());
        saved.update(100, true);
        saved.bet(city, 0, Market.RESULT, 0, 100);
        assertEquals(0, saved.ticket().round());
    }

    @Test void stadiumDestroyedDuringTheMatchRefundsAndCancelsTheRound()
    {
        var c = city();
        c.placeBet(0, Market.RESULT, 0, 500);
        double kickoff = c.matchCalendar().kickoff(0);
        c.matchCalendar().update(kickoff + 10, true);
        c.removeConstruction(5, 5);
        assertTrue(c.updateFootball());
        assertEquals(100000, c.getBudget());
        assertNull(c.matchCalendar().ticket());
        assertEquals(-1, c.matchCalendar().matchTime());
        var restored = c.createProgress().restoreController();
        assertFalse(restored.updateFootball());
        assertEquals(100000, restored.getBudget());
    }

    @Test void rebuiltStadiumStartsFreshWithoutReusingOldMailOrMatchRevenue()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 3, 4);
        grid.placeConstruction(new PowerPlant(), 2, 4);
        grid.placeConstruction(new Casino(), 3, 5);
        Stadium old = new Stadium();
        old.restoreWork(Stadium.BUILD_TICKS);
        grid.placeConstruction(old, 5, 5);
        Controller c = new Controller(grid, new StandardPolicy(), 500000, 850, 0);
        var calendar = c.matchCalendar();
        calendar.update(20, true);
        assertTrue(c.updateFootball());
        String oldInvitation = calendar.invitation(0);
        double kickoff = calendar.kickoff(0);
        calendar.update(kickoff + 1, true);
        assertEquals(Stadium.MATCH_REVENUE, c.claimMatchRevenue());
        calendar.skipMatch();
        c.removeConstruction(4, 4);
        assertTrue(c.updateFootball());
        assertEquals(0, calendar.firstKickoff());
        assertEquals(0, calendar.skippedRound());
        assertEquals(0, calendar.paidMatchRound());
        assertEquals(kickoff + 1, calendar.seconds());
        assertFalse(c.updateFootball());

        c.placeConstruction(ConstructionType.STADIUM, 5, 5);
        assertFalse(c.hasOpenStadium());
        assertFalse(c.updateFootball());
        ((Stadium) grid.stadiumCenter().getConstruction()).restoreWork(Stadium.BUILD_TICKS);
        calendar.update(kickoff + 2, true);
        assertTrue(calendar.kickoff(0) > kickoff);
        calendar.update(calendar.kickoff(0) - 1, true);
        assertTrue(c.updateFootball());
        assertNotEquals(oldInvitation, calendar.invitation(0));
        c.placeBet(0, Market.RESULT, 0, 500);
        var restored = c.createProgress().restoreController();
        assertEquals(calendar.invitation(0), restored.matchCalendar().invitation(0));
        assertEquals(500, restored.matchCalendar().ticket().stake());
        restored.matchCalendar().update(restored.matchCalendar().kickoff(0) + 1, true);
        assertEquals(Stadium.MATCH_REVENUE, restored.claimMatchRevenue());
        assertEquals(0, restored.claimMatchRevenue());
    }

    @Test void officialMatchRevenueIsPaidOnceAndSurvivesReload()
    {
        var c = city();
        assertEquals(0, c.claimMatchRevenue());
        assertTrue(c.matchCalendar().startFriendly(true));
        assertEquals(0, c.claimMatchRevenue());
        double kickoff = c.matchCalendar().kickoff(0);
        c.matchCalendar().update(kickoff + 1, true);
        assertEquals(Stadium.MATCH_REVENUE, c.claimMatchRevenue());
        assertEquals(100000 + Stadium.MATCH_REVENUE, c.getBudget());
        assertEquals(0, c.claimMatchRevenue());
        var restored = c.createProgress().restoreController();
        assertEquals(0, restored.claimMatchRevenue());
        assertEquals(c.getBudget(), restored.getBudget());
        restored.matchCalendar().update(restored.matchCalendar().kickoff(1) + 1, true);
        assertEquals(Stadium.MATCH_REVENUE, restored.claimMatchRevenue());
    }

    @Test void largeWinCannotTurnTheCityBudgetNegative()
    {
        var calendar = new MatchCalendar();
        var city = new City(new Grid(), new StandardPolicy(), 1000000000);
        calendar.update(20, true);
        calendar.bet(city, 0, Market.SCORE, calendar.game().score().ordinal(), city.getBudget());
        calendar.update(230, true);
        assertNotNull(calendar.settle(city, true, 850));
        assertEquals(Integer.MAX_VALUE, city.getBudget());
        city.updateBudget(10000);
        assertEquals(Integer.MAX_VALUE, city.getBudget());
    }
}
