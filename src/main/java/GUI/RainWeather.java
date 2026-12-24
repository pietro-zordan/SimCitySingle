package GUI;

// Il temporale usa il tempo del paesaggio. La strada resta bagnata dopo le ultime gocce.
final class RainWeather
{
    static final double DURATION = 36;
    private static final double DRYING = 9;
    private static final Frame FULL = new Frame(1, 1, 1, 0);
    record Frame(double drops, double wet, double clouds, double rainbow) { }
    static final Frame CLEAR = new Frame(0, 0, 0, 0);
    private double start = Double.NaN;
    private double stop = Double.NaN;
    private Frame initial = CLEAR;
    private Frame stopping = CLEAR;

    void suspend()
    {
        start = Double.NaN;
        stop = Double.NaN;
    }

    void toggle(double seconds)
    {
        Frame current = update(seconds);
        if (!Double.isNaN(start) && Double.isNaN(stop) && seconds - start < DURATION - DRYING)
        {
            stopping = current;
            stop = seconds;
        }
        else
        {
            initial = current;
            start = seconds;
            stop = Double.NaN;
        }
    }

    Frame update(double seconds)
    {
        if (Double.isNaN(start))
        {
            return CLEAR;
        }
        double elapsed = seconds - start;
        if (!Double.isNaN(stop))
        {
            return clearing(stopping, seconds - stop);
        }
        if (elapsed >= DURATION - DRYING)
        {
            return clearing(FULL, elapsed - (DURATION - DRYING));
        }

        double clouds = smooth(elapsed / 2.8);
        double drops = smooth(elapsed / 3.5);
        double wet = smooth(elapsed / 6);
        return new Frame(initial.drops() + (1 - initial.drops()) * drops,
                initial.wet() + (1 - initial.wet()) * wet,
                initial.clouds() + (1 - initial.clouds()) * clouds, initial.rainbow() * (1 - clouds));
    }

    private Frame clearing(Frame peak, double time)
    {
        if (time >= DRYING)
        {
            suspend();
            return CLEAR;
        }
        double arc = Math.max(peak.rainbow(), peak.wet() * smooth((time - 2) / 2))
                * smooth((DRYING - time) / 3);
        return new Frame(peak.drops() * smooth(1 - time / 2.5), peak.wet() * smooth(1 - time / DRYING),
                peak.clouds() * smooth(1 - time / 5), arc);
    }

    private static double smooth(double value)
    {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
