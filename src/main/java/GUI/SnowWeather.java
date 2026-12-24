package GUI;

// La neve parte solo su richiesta del giocatore e non consuma un tick.
final class SnowWeather
{
    static final double DURATION = 26;
    static final Frame CLEAR = new Frame(0, 0, 0);
    record Frame(double flakes, double cover, double clouds) { }

    private double start = Double.NaN;

    // Durante il mare o il blackout si annulla l'evento senza programmarne un altro.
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
            return CLEAR;
        }
        double elapsed = seconds - start;
        if (elapsed >= DURATION)
        {
            start = Double.NaN;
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
