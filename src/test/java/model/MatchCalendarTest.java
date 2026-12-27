package model;

import com.google.gson.Gson;
import controller.Controller;
import org.junit.jupiter.api.Test;
import progress.Progress;
import util.DayCycle;

import static org.junit.jupiter.api.Assertions.*;

class MatchCalendarTest
{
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
        Controller controller = new Controller();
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
}
