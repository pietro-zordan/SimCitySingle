package util;

// Unico orologio della giornata: colori, astri e audio leggono la stessa fase.
public final class DayCycle
{
    public static final double SECONDS = 300;
    // 30 secondi di prima luce e altri 45 per arrivare al giorno pieno.
    public static final double DAWN_START = 0;
    public static final double DAWN = 0.10;
    public static final double DAY = 0.25;
    public static final double LATE_DAY = 0.50;
    public static final double SUNSET = 0.64;
    public static final double NIGHT = 0.77;

    private static final double SUN_RISE = DAWN - 0.025;
    private static final double SUN_SET = SUNSET + 0.045;
    private static final double MOON_RISE = SUN_SET + 0.015;
    private static final double MOON_SET = SUN_RISE - 0.01;
    private static final double ASTRO_FADE = 0.025;

    public enum Phase { NIGHT, DAWN, DAY, DUSK }

    private static final double[] TIMES = {DAWN_START, DAWN, DAY, LATE_DAY, SUNSET, NIGHT, 1};
    private static final Phase[] PHASES = {Phase.NIGHT, Phase.DAWN, Phase.DAY,
            Phase.DAY, Phase.DUSK, Phase.NIGHT, Phase.NIGHT};

    public record Blend(Phase from, Phase to, double progress)
    {
        public double weight(Phase phase)
        {
            if (from == to)
            {
                return from == phase ? 1 : 0;
            }
            double weight = 0;
            if (from == phase)
            {
                weight += 1 - progress;
            }
            if (to == phase)
            {
                weight += progress;
            }
            return weight;
        }
    }

    // Altezza, visibilità e frazione del giro già percorsa nel cielo.
    public record Celestial(double height, double visibility, double progress) { }

    private DayCycle() { }

    public static double fraction(double seconds, double period)
    {
        // Il primo fotogramma coincide con l'alba. Il tempo trascorso resta a zero
        // per le dissolvenze audio e i timer degli eventi.
        double elapsed = seconds % period;
        if (elapsed < 0)
        {
            elapsed += period;
        }
        return (elapsed / period + DAWN) % 1;
    }

    public static Blend blend(double seconds, double period)
    {
        double time = fraction(seconds, period);
        for (int i = 1; i < TIMES.length; i++)
        {
            if (time <= TIMES[i])
            {
                double progress = (time - TIMES[i - 1]) / (TIMES[i] - TIMES[i - 1]);
                return new Blend(PHASES[i - 1], PHASES[i], smooth(progress));
            }
        }
        return new Blend(Phase.NIGHT, Phase.NIGHT, 0);
    }

    public static Celestial sun(double seconds)
    {
        return orbit(fraction(seconds, SECONDS), SUN_RISE, SUN_SET);
    }

    public static Celestial moon(double seconds)
    {
        double time = fraction(seconds, SECONDS);
        if (time < MOON_RISE)
        {
            time += 1;
        }
        return orbit(time, MOON_RISE, 1 + MOON_SET);
    }

    // Un solo arco per astro. La dissolvenza avviene solo vicino all'orizzonte.
    private static Celestial orbit(double time, double rise, double set)
    {
        if (time <= rise || time >= set)
        {
            return new Celestial(0, 0, 0);
        }
        double progress = (time - rise) / (set - rise);
        double height = Math.sin(Math.PI * progress);
        double visibility = smooth(Math.min(time - rise, set - time) / ASTRO_FADE);
        return new Celestial(height, visibility, progress);
    }

    private static double smooth(double value)
    {
        double p = Math.max(0, Math.min(1, value));
        return p * p * (3 - 2 * p);
    }
}
