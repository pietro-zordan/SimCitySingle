package audio;

import util.DayCycle;

// La dissolvenza audio è centrata nel punto in cui il nuovo cielo diventa predominante.
enum Ambience
{
    DAWN("ambient_dawn.wav", DayCycle.DAWN / 2, 0.34),
    DAY("ambient_day.wav", (DayCycle.DAWN + DayCycle.DAY) / 2, 0.26),
    DUSK("ambient_dusk.wav", (DayCycle.LATE_DAY + DayCycle.SUNSET) / 2, 0.26),
    NIGHT("ambient_night.wav", (DayCycle.SUNSET + DayCycle.NIGHT) / 2, 0.18);

    private static final Ambience[] PHASES = values();
    private static final double FADE_SECONDS = 2;
    final String file;
    final double volume;
    private final double start;

    Ambience(String file, double start, double volume)
    {
        this.file = file;
        this.start = start;
        this.volume = volume;
    }

    // Seno e coseno mantengono costante la potenza durante la dissolvenza.
    // La notte continua senza interruzioni al passaggio per la mezzanotte.
    double gain(double seconds, double period)
    {
        Ambience next = PHASES[(ordinal() + 1) % PHASES.length];
        double duration = (next.start - start + 1) % 1 * period;
        double fade = Math.min(FADE_SECONDS, period * 0.1);
        double time = (seconds + period - start * period + fade / 2) % period;

        if (time < fade)
        {
            return Math.sin(Math.PI / 2 * time / fade);
        }
        if (time < duration)
        {
            return 1;
        }
        if (time < duration + fade)
        {
            return Math.cos(Math.PI / 2 * (time - duration) / fade);
        }
        return 0;
    }
}
