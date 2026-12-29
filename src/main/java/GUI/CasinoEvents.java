package GUI;

import util.DayCycle;
import model.MatchCalendar;
import java.util.SplittableRandom;

// Un sorteggio al giorno, indipendente dal numero di fotogrammi e dai clic su Next Tick.
final class CasinoEvents
{
    enum Event { CRUISE, VIP, CHASE, KITTENS }
    private long day = -1;
    private double cruiseAt, vipAt, kittensAt;
    private double previous = Double.NaN;

    // Le partite ufficiali hanno la precedenza. Non si avvia uno spettacolo che le attraverserebbe.
    static boolean available(MatchCalendar calendar, boolean stadium, boolean cruising,
                             boolean vip, double duration)
    {
        if (cruising || vip) return false;
        if (!stadium) return true;
        if (calendar.matchTime() >= 0) return false;
        int round = calendar.openRound();
        return round < 0 || calendar.seconds() + duration <= calendar.kickoff(round);
    }

    Event due(double now, long season)
    {
        long today = (long) (now / DayCycle.SECONDS);
        if (today != day)
        {
            day = today;
            var random = new SplittableRandom(season ^ (day + 1) * 317921L);
            double start = day * DayCycle.SECONDS;
            cruiseAt = random.nextInt(3) == 0 ? start + random.nextDouble(24, 145) : -1;
            vipAt = random.nextInt(5) == 0 ? start + random.nextDouble(183, 238) : -1;
            kittensAt = random.nextInt(6) == 0 ? start + random.nextDouble(149, 176) : -1;
        }
        double last = previous;
        previous = now;
        if (last < cruiseAt && now >= cruiseAt && now - cruiseAt < 2) return Event.CRUISE;
        if (last < kittensAt && now >= kittensAt && now - kittensAt < 2) return Event.KITTENS;
        if (last < vipAt && now >= vipAt && now - vipAt < 2) return Event.VIP;
        return null;
    }
}
