package GUI;

import util.DayCycle;
import java.util.SplittableRandom;

// Un sorteggio al giorno, indipendente dal numero di fotogrammi e dai clic su Next Tick.
final class CasinoEvents
{
    enum Event { CRUISE, VIP, CHASE }
    private long day = -1;
    private double cruiseAt, vipAt;
    private double previous = Double.NaN;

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
        }
        double last = previous;
        previous = now;
        if (last < cruiseAt && now >= cruiseAt && now - cruiseAt < 2) return Event.CRUISE;
        if (last < vipAt && now >= vipAt && now - vipAt < 2) return Event.VIP;
        return null;
    }
}
