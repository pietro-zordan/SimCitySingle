package audio;

import util.DayCycle;

// Ogni file contiene già i suoni caratteristici della sua fase. Non vanno sovrapposti.
enum Ambience
{
    DAWN("ambient_dawn.wav", DayCycle.Phase.DAWN, (DayCycle.DAWN_START + DayCycle.DAWN) / 2, 0.30),
    DAY("ambient_day.wav", DayCycle.Phase.DAY, (DayCycle.DAWN + DayCycle.DAY) / 2, 0.24),
    DUSK("ambient_dusk.wav", DayCycle.Phase.DUSK, (DayCycle.LATE_DAY + DayCycle.SUNSET) / 2, 0.26),
    NIGHT("ambient_night.wav", DayCycle.Phase.NIGHT, (DayCycle.SUNSET + DayCycle.NIGHT) / 2, 0.18);

    private static final Ambience[] PHASES = values();
    private static final double FADE_SECONDS = 0.8;
    final String file;
    final double volume;
    private final DayCycle.Phase phase;
    private final double start;

    Ambience(String file, DayCycle.Phase phase, double start, double volume)
    {
        this.file = file;
        this.phase = phase;
        this.start = start;
        this.volume = volume;
    }

    // Il cambio audio coincide con il cambio della fase predominante del cielo.
    // Prima si spegne completamente la vecchia traccia, poi si accende la nuova.
    double gain(double seconds, double period)
    {
        DayCycle.Blend blend = DayCycle.blend(seconds, period);
        DayCycle.Phase dominant = blend.progress() < 0.5 ? blend.from() : blend.to();
        if (phase != dominant)
        {
            return 0;
        }

        Ambience next = PHASES[(ordinal() + 1) % PHASES.length];
        double duration = (next.start - start + 1) % 1 * period;
        double elapsed = (DayCycle.fraction(seconds, period) - start + 1) % 1 * period;
        // Evita errori di arrotondamento esattamente sul confine fra due fasi.
        if (elapsed > duration)
        {
            return 0;
        }
        double fade = Math.min(FADE_SECONDS, duration / 2);
        return Math.max(0, Math.min(1, Math.min(elapsed, duration - elapsed) / fade));
    }
}
