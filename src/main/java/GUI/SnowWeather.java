package GUI;

import java.util.Random;

// Il meteo ha un suo sorteggio e non consuma il turno di un evento della simulazione.
final class SnowWeather
{
    static final double DURATION = 26;
    static final Frame CLEAR = new Frame(0, 0, 0);
    record Frame(double flakes, double cover, double clouds) { }

    private final Random random;
    private double start;

    SnowWeather(Random random)
    {
        this.random = random;
        start = random.nextDouble(15, 35);
    }

    // Durante il mare o il blackout si annulla l'evento e si riparte con un nuovo intervallo.
    void suspend()
    {
        start = Double.NaN;
    }

    void preview(double seconds)
    {
        if (Double.isNaN(start) || seconds < start || seconds >= start + DURATION)
        {
            start = seconds;
        }
    }

    Frame update(double seconds)
    {
        if (Double.isNaN(start))
        {
            start = seconds + random.nextDouble(15, 35);
        }
        double elapsed = seconds - start;
        if (elapsed >= DURATION)
        {
            start = seconds + random.nextDouble(55, 115);
            return CLEAR;
        }
        if (elapsed <= 0)
        {
            return CLEAR;
        }

        // I tetti si imbiancano dopo i primi fiocchi e restano bianchi quando smette.
        double flakes = smooth(elapsed / 3) * smooth((20 - elapsed) / 4);
        double cover = smooth((elapsed - 1) / 8) * smooth((DURATION - elapsed) / 6);
        double clouds = smooth(elapsed / 4) * smooth((DURATION - elapsed) / 8);
        return new Frame(flakes, cover, clouds);
    }

    private static double smooth(double value)
    {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
