package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import progress.Progress;
import util.DayCycle;

import static org.junit.jupiter.api.Assertions.*;

class MatchCalendarTest
{
    // La stagione viene cancellata al caricamento se lo stadio non esiste più.
    private Controller cityWithStadium()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 3, 5);
        Stadium stadium = new Stadium();
        stadium.restoreWork(Stadium.BUILD_TICKS);
        grid.placeConstruction(stadium, 5, 5);
        return new Controller(grid, new policies.StandardPolicy(), 300000, 0, 0);
    }

    @Test
    void playsOnlyOnTheFirstAvailableEveningAndEverySevenDays()
    {
        MatchCalendar calendar = new MatchCalendar();
        calendar.update(MatchCalendar.EVENING, false);
        assertEquals(-1, calendar.matchTime());
        calendar.update(MatchCalendar.EVENING + 1, true);
        assertEquals("Partita domani sera", calendar.status());
        double start = DayCycle.SECONDS + MatchCalendar.EVENING;
        calendar.update(start, true);
        assertEquals(0, calendar.matchTime());
        calendar.update(start + MatchCalendar.DURATION, true);
        assertEquals(-1, calendar.matchTime());
        for (int day = 1; day < 7; day++)
        {
            calendar.update(start + day * DayCycle.SECONDS, true);
            assertEquals(-1, calendar.matchTime());
        }
        calendar.update(start + 7 * DayCycle.SECONDS, true);
        assertEquals(0, calendar.matchTime());
        assertEquals(1, calendar.fixture());
    }

    @Test
    void keepsTimeAndFixtureOnSaveAndSupportsOlderCities()
    {
        Controller controller = cityWithStadium();
        MatchCalendar calendar = controller.matchCalendar();
        calendar.update(5, true);
        calendar.update(MatchCalendar.EVENING + MatchCalendar.WEEK + 12.5, true);
        controller.updateOfOneTick();
        Gson gson = new Gson();
        var json = gson.toJsonTree(controller.createProgress()).getAsJsonObject();
        var restored = gson.fromJson(json, Progress.class).restoreController().matchCalendar();
        assertEquals(12.5, restored.matchTime());
        assertEquals(1, restored.fixture());
        json.remove("firstKickoff");
        json.remove("gameSeconds");
        var old = gson.fromJson(json, Progress.class).restoreController().matchCalendar();
        assertEquals(0, old.seconds());
        assertEquals(-1, old.matchTime());
    }

    @Test
    void friendlyChangesOnlyTheSkyAndSurvivesSaving()
    {
        Controller controller = cityWithStadium();
        var calendar = controller.matchCalendar();
        calendar.update(20, false);
        assertFalse(calendar.startFriendly(false));
        calendar.update(20, true);
        double kickoff = calendar.firstKickoff();
        assertTrue(calendar.startFriendly(true));
        calendar.update(23, true);
        assertFalse(calendar.startFriendly(true));
        assertEquals(MatchCalendar.EVENING + 3, calendar.skyTime());
        calendar = controller.createProgress().restoreController().matchCalendar();
        assertEquals(3, calendar.matchTime());
        assertEquals(23, calendar.seconds());
        calendar.update(90, true);
        assertEquals(90, calendar.skyTime());
        assertEquals(kickoff, calendar.firstKickoff());
        calendar.update(kickoff, true);
        assertEquals(0, calendar.matchTime());
        assertFalse(calendar.startFriendly(true));
        calendar.update(kickoff + 450, true);
        assertTrue(calendar.startFriendly(true));
        calendar.update(kickoff + MatchCalendar.WEEK, true);
        assertEquals(0, calendar.matchTime());
        assertEquals(1, calendar.fixture());
        assertFalse(calendar.friendlyActive());
    }

    @Test
    void officialKickoffKeepsPriority()
    {
        var calendar = new MatchCalendar();
        calendar.update(MatchCalendar.EVENING - 5, true);
        assertTrue(calendar.startFriendly(true));
        calendar.update(MatchCalendar.EVENING + 1, true);
        assertFalse(calendar.friendlyActive());
        assertEquals(1, calendar.matchTime());
    }

    @Test
    void skippingOfficialMatchPersistsWithoutShiftingTheNextOne()
    {
        Controller controller = cityWithStadium();
        var calendar = controller.matchCalendar();
        calendar.update(20, true);
        assertEquals("Partita stasera", calendar.status());
        calendar.update(MatchCalendar.EVENING, true);
        assertEquals("", calendar.status());
        calendar.skipMatch();
        assertEquals("Partita tra 7 giorni", calendar.status());
        calendar = controller.createProgress().restoreController().matchCalendar();
        calendar.update(MatchCalendar.EVENING + 15, true);
        assertEquals(-1, calendar.matchTime());
        calendar.update(MatchCalendar.EVENING + MatchCalendar.WEEK, true);
        assertEquals(0, calendar.matchTime());
    }

    @Test
    void leavingAFriendlyDoesNotSkipTheOfficialGame()
    {
        Controller controller = cityWithStadium();
        var calendar = controller.matchCalendar();
        calendar.update(20, true);
        assertTrue(calendar.startFriendly(true));
        calendar.update(36, true);
        calendar.skipMatch();
        calendar = controller.createProgress().restoreController().matchCalendar();
        assertEquals(-1, calendar.matchTime());
        assertEquals("Partita stasera", calendar.status());
        assertTrue(calendar.startFriendly(true));
        assertEquals(1, calendar.fixture());
        calendar.skipMatch();
        calendar.update(MatchCalendar.EVENING, true);
        assertEquals(0, calendar.matchTime());
    }
}
