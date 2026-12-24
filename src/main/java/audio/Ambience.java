package audio;

import util.DayCycle;

// Le tracce si dissolvono con gli stessi pesi usati per i colori del cielo.
enum Ambience
{
    DAWN("ambient_dawn.wav", DayCycle.Phase.DAWN, 0.34),
    DAY("ambient_day.wav", DayCycle.Phase.DAY, 0.26),
    DUSK("ambient_dusk.wav", DayCycle.Phase.DUSK, 0.26),
    NIGHT("ambient_night.wav", DayCycle.Phase.NIGHT, 0.18);

    final String file;
    final double volume;
    private final DayCycle.Phase phase;

    Ambience(String file, DayCycle.Phase phase, double volume)
    {
        this.file = file;
        this.phase = phase;
        this.volume = volume;
    }

    // Al massimo due ambienti contemporanei; la somma dei pesi rimane sempre 1.
    double gain(double seconds, double period)
    {
        return DayCycle.blend(seconds, period).weight(phase);
    }
}
