package GUI;

// La neve parte solo su richiesta del giocatore e non consuma un tick.
final class SnowWeather
{
    static final double DURATION = 26;
    static final double STOP_DURATION = 6;
    static final Frame CLEAR = new Frame(0, 0, 0);
    record Frame(double flakes, double cover, double clouds) { }

    private double start = Double.NaN;
    private double stop = Double.NaN;
    private double stopDuration;
    private Frame initial = CLEAR;
    private Frame stopping = CLEAR;

    // Durante il mare o il blackout si annulla l'evento senza programmarne un altro.
    void suspend()
    {
        start = Double.NaN;
        stop = Double.NaN;
        initial = CLEAR;
        stopping = CLEAR;
    }

    // Lo stesso comando avvia la neve oppure anticipa il disgelo.
    void toggle(double seconds)
    {
        Frame current = update(seconds);
        if (!Double.isNaN(start) && Double.isNaN(stop))
        {
            stopping = current;
            stop = seconds;
            stopDuration = Math.min(STOP_DURATION, DURATION - (seconds - start));
        }
        else
        {
            start = seconds;
            stop = Double.NaN;
            initial = current;
        }
    }

    Frame update(double seconds)
    {
        if (Double.isNaN(start))
        {
            return CLEAR;
        }
        if (!Double.isNaN(stop))
        {
            double elapsed = seconds - stop;
            if (elapsed >= stopDuration)
            {
                suspend();
                return CLEAR;
            }
            // I fiocchi e i campanellini sfumano per primi; il manto si scioglie.
            return new Frame(
                    stopping.flakes() * smooth(1 - elapsed / Math.min(2, stopDuration)),
                    stopping.cover() * smooth(1 - elapsed / stopDuration),
                    stopping.clouds() * smooth(1 - elapsed / Math.min(4, stopDuration)));
        }

        double elapsed = seconds - start;
        if (elapsed >= DURATION)
        {
            suspend();
            return CLEAR;
        }

        // I tetti si imbiancano dopo i primi fiocchi e restano bianchi quando smette.
        // Se si riattiva durante il disgelo, si riparte dall'intensità presente.
        double flakes = (initial.flakes() + (1 - initial.flakes()) * smooth(elapsed / 3))
                * smooth((20 - elapsed) / 4);
        double cover = (initial.cover() + (1 - initial.cover()) * smooth((elapsed - 1) / 8))
                * smooth((DURATION - elapsed) / 6);
        double clouds = (initial.clouds() + (1 - initial.clouds()) * smooth(elapsed / 4))
                * smooth((DURATION - elapsed) / 8);
        return new Frame(flakes, cover, clouds);
    }

    private static double smooth(double value)
    {
        double t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
