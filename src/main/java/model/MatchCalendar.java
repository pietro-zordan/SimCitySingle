package model;

import util.DayCycle;

// Il calendario usa il tempo di gioco, indipendente da Next Tick e dal tempo passato nel menu.
public final class MatchCalendar
{
    static final double EVENING = (DayCycle.SUNSET - DayCycle.DAWN) * DayCycle.SECONDS + 8;
    static final double WEEK = 7 * DayCycle.SECONDS;
    public static final double DURATION = 48;
    private double seconds;
    private double firstKickoff;
    private double friendlyStart;
    private int friendlies;
    private static final double EVENING_HOLD = DURATION + 16;

    public double seconds() { return seconds; }
    public double firstKickoff() { return firstKickoff; }

    public double friendlyStart() { return friendlyStart; }
    public int friendlies() { return friendlies; }

    public void restore(double elapsed, double kickoff, double friendly, int count)
    {
        seconds = Double.isFinite(elapsed) && elapsed > 0 ? elapsed : 0;
        firstKickoff = Double.isFinite(kickoff) && kickoff >= EVENING ? kickoff : 0;
        if (count > 0 && friendly >= 0 && friendly <= seconds)
        {
            friendlies = count;
            friendlyStart = friendly;
        }
    }

    // Il primo stadio finito fissa la serata per tutta la città, anche se se ne costruiscono altri.
    public void update(double time, boolean stadiumOpen)
    {
        seconds = time;
        if (firstKickoff == 0 && stadiumOpen)
        {
            firstKickoff = time - time % DayCycle.SECONDS + EVENING;
            if (firstKickoff < time) firstKickoff += DayCycle.SECONDS;
        }
    }

    // L'amichevole non tocca la data di apertura né la cadenza delle partite ufficiali.
    public boolean startFriendly(boolean stadiumOpen)
    {
        if (!stadiumOpen || matchTime() >= 0) return false;
        friendlyStart = seconds;
        friendlies++;
        return true;
    }

    private boolean friendlyEvening()
    {
        if (friendlies == 0 || seconds - friendlyStart >= EVENING_HOLD) return false;
        // Il calcio d'inizio ufficiale ha la precedenza anche se l'amichevole è partita da poco.
        return firstKickoff == 0 || seconds < firstKickoff || seconds - (seconds - firstKickoff) % WEEK < friendlyStart;
    }

    public boolean friendlyActive() { return friendlyEvening() && seconds - friendlyStart < DURATION; }

    // Solo astri, colori e sottofondo passano alla sera. Il meteo e gli altri timer continuano.
    public double skyTime()
    {
        if (!friendlyEvening()) return seconds;
        double age = seconds - friendlyStart;
        double t = Math.min(1, Math.min(age / 1.4, (EVENING_HOLD - age) / 2.5));
        return seconds + (EVENING - friendlyStart % DayCycle.SECONDS) * t * t * (3 - 2 * t);
    }

    // -1 fra due partite. Caricando a gara iniziata si riparte dalla stessa azione.
    public double matchTime()
    {
        if (friendlyActive()) return seconds - friendlyStart;
        if (firstKickoff == 0 || seconds < firstKickoff) return -1;
        double elapsed = (seconds - firstKickoff) % WEEK;
        return elapsed < DURATION ? elapsed : -1;
    }

    public double sinceWhistle()
    {
        if (friendlyEvening()) return seconds - friendlyStart - DURATION;
        if (firstKickoff == 0 || seconds < firstKickoff) return -1;
        return (seconds - firstKickoff) % WEEK - DURATION;
    }

    public int fixture()
    {
        if (friendlyEvening()) return friendlies - 1;
        return firstKickoff == 0 ? 0 : (int) ((seconds - firstKickoff) / WEEK);
    }

    public String status()
    {
        if (friendlyActive()) return "Amichevole in corso";
        if (matchTime() >= 0) return "Partita in corso";
        if (firstKickoff == 0) return "Partita ogni 7 giorni";
        double next = firstKickoff;
        if (seconds > next) next += WEEK * Math.ceil((seconds - next) / WEEK);
        long days = (long) (next / DayCycle.SECONDS) - (long) (seconds / DayCycle.SECONDS);
        if (days == 0) return "Partita stasera";
        if (days == 1) return "Partita domani sera";
        return "Partita fra " + days + " giorni";
    }
}
