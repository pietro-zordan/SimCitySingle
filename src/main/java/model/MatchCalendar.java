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

    public double seconds() { return seconds; }
    public double firstKickoff() { return firstKickoff; }

    public void restore(double elapsed, double kickoff)
    {
        seconds = Double.isFinite(elapsed) && elapsed > 0 ? elapsed : 0;
        firstKickoff = Double.isFinite(kickoff) && kickoff >= EVENING ? kickoff : 0;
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

    // -1 fra due partite. Caricando a gara iniziata si riparte dalla stessa azione.
    public double matchTime()
    {
        if (firstKickoff == 0 || seconds < firstKickoff) return -1;
        double elapsed = (seconds - firstKickoff) % WEEK;
        return elapsed < DURATION ? elapsed : -1;
    }

    public int fixture()
    {
        return firstKickoff == 0 ? 0 : (int) ((seconds - firstKickoff) / WEEK);
    }

    public String status()
    {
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
