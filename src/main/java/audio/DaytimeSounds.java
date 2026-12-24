package audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

// Usa lo stesso orologio del cielo. I tick cambiano la popolazione, mai la giornata.
final class DaytimeSounds
{
    enum Cue
    {
        STEPS("day_steps.wav", 0.46), BIKE("day_bike.wav", 0.31),
        DOVES("day_doves.wav", 0.24), FOUNTAIN("day_fountain.wav", 0.36),
        VOICES("day_square.wav", 0.29), TRAM("day_tram.wav", 0.28),
        CAR("day_car.wav", 0.30), CAFE("day_cafe.wav", 0.26);

        final String file;
        final double volume;

        Cue(String file, double volume)
        {
            this.file = file;
            this.volume = volume;
        }
    }

    enum Setting
    {
        PARK("day_park.wav", Cue.DOVES, Cue.STEPS, Cue.BIKE),
        PLAZA("day_plaza.wav", Cue.VOICES, Cue.BIKE, Cue.STEPS),
        STREET(Ambience.DAY.file, Cue.CAR, Cue.TRAM, Cue.BIKE);

        final String file;
        final List<Cue> typical;

        Setting(String file, Cue... typical)
        {
            this.file = file;
            this.typical = List.of(typical);
        }
    }

    private final Random random;
    private final List<Setting> settings = new ArrayList<>();
    private final List<Cue> remaining = new ArrayList<>();
    private final int cafeDay;
    private Setting setting;
    private int day = -1;
    private int played;
    private double density;
    private double nextSound;
    private double quietUntil;

    DaytimeSounds(Random random)
    {
        this.random = random;
        cafeDay = random.nextInt(3);
    }

    void setPopulation(int population)
    {
        density = Math.max(0, Math.min(1, population / 3000.0));
    }

    // Mescola i tre ambienti, evitando ripetizioni anche fra due terne.
    Setting select(double seconds, double period)
    {
        int today = (int) (seconds / period);
        if (today != day)
        {
            day = today;
            if (settings.isEmpty())
            {
                Collections.addAll(settings, Setting.values());
                Collections.shuffle(settings, random);
                if (settings.get(0) == setting)
                {
                    Collections.swap(settings, 0, 1);
                }
            }
            setting = settings.remove(0);
            played = 0;
            remaining.clear();
            Collections.addAll(remaining, Cue.values());
            // La fontana è già presente nel sottofondo della piazza.
            if (setting == Setting.PLAZA)
            {
                remaining.remove(Cue.FOUNTAIN);
            }
            remaining.remove(Cue.CAFE);
            nextSound = seconds + random.nextDouble(5, 10);
        }
        return setting;
    }

    // Lascia spazio agli eventi e non recupera i suoni saltati tutti insieme.
    void pause(double seconds)
    {
        quietUntil = seconds + 0.6;
        nextSound = Math.max(nextSound, seconds + 4);
    }

    double backgroundGain(double seconds)
    {
        return 0.22 + 0.78 * Math.max(0, Math.min(1, (seconds - quietUntil) / 1.5));
    }

    Cue nextCue(double seconds, double period)
    {
        // La clip più lunga dura 5,5 secondi. Deve finire prima del tramonto.
        if (seconds < nextSound || remaining.isEmpty() || Ambience.DAY.gain(seconds, period) < 1
                || Ambience.DAY.gain(seconds + 6, period) < 1)
        {
            return null;
        }

        // Nelle città grandi gli intervalli si accorciano e passano più veicoli.
        nextSound = seconds + random.nextDouble(20, 25) - density * 5;
        played++;
        // Solo una breve nota di posate a metà giornata, al massimo ogni tre giorni.
        if (day % 3 == cafeDay && played == 3)
        {
            return Cue.CAFE;
        }

        List<Cue> choices = new ArrayList<>(remaining);
        for (Cue cue : remaining)
        {
            if (setting.typical.contains(cue))
            {
                choices.add(cue);
                choices.add(cue);
            }
            if ((cue == Cue.CAR || cue == Cue.TRAM || cue == Cue.VOICES) && random.nextDouble() < density)
            {
                choices.add(cue);
                choices.add(cue);
            }
        }
        Cue cue = choices.get(random.nextInt(choices.size()));
        remaining.remove(cue);
        return cue;
    }

    void reset()
    {
        day = -1;
        quietUntil = 0;
        settings.clear();
    }
}
