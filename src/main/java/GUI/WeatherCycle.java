package GUI;

import java.util.Random;

// Un solo evento alla volta. I comandi manuali rinviano il prossimo sorteggio.
final class WeatherCycle
{
    enum Type { CLEAR, RAIN, STORM, SNOW, FOG }
    record Strike(long seed, double time, double x, double y, double distance)
    {
        boolean canIgnite() { return Math.floorMod(seed, 4) == 0; }
        double thunderTime() { return time + distance / 343; }
        double strength() { return 1.0 - (distance - 300) / 1600; }
    }

    private final Random random;
    private final RainWeather shower = new RainWeather();
    private final SnowWeather snowfall = new SnowWeather();
    private Type type = Type.CLEAR;
    private Type previous = Type.CLEAR;
    private double nextEvent;
    private double start;
    private double fogStop = Double.NaN;
    private double fogPeak;
    private Strike[] strikes = new Strike[0];
    private int nextThunder;
    private Strike manual;
    private boolean thunderPending;
    private boolean clearing;
    private double storm;
    private double fog;
    private RainWeather.Frame rain = RainWeather.CLEAR;
    private SnowWeather.Frame snow = SnowWeather.CLEAR;

    WeatherCycle(Random random)
    {
        this.random = random;
        nextEvent = random.nextDouble(35, 65);
    }

    Type type() { return type; }
    double storm() { return storm; }
    double fog() { return fog; }
    RainWeather.Frame rain() { return rain; }
    SnowWeather.Frame snow() { return snow; }

    private Type choose()
    {
        Type choice;
        do
        {
            int roll = random.nextInt(100);
            if (roll < 35) choice = Type.RAIN;
            else if (roll < 60) choice = Type.STORM;
            else if (roll < 85) choice = Type.FOG;
            else choice = Type.SNOW;
        }
        while (choice == previous);
        return choice;
    }

    void suspend(double time)
    {
        manual = null;
        thunderPending = false;
        clearWeather(time);
    }

    private void clearWeather(double time)
    {
        if (type != Type.CLEAR)
        {
            previous = type;
            type = Type.CLEAR;
            shower.suspend();
            snowfall.suspend();
            rain = RainWeather.CLEAR;
            snow = SnowWeather.CLEAR;
            strikes = new Strike[0];
            nextThunder = 0;
            fog = storm = 0;
            fogStop = Double.NaN;
            clearing = false;
        }
        nextEvent = time + random.nextDouble(45, 95);
    }

    void toggle(Type requested, double time)
    {
        if (type == requested && !clearing && requested != Type.CLEAR)
        {
            clearing = true;
            if (type == Type.SNOW) snowfall.toggle(time);
            else if (type == Type.FOG)
            {
                fogStop = time;
                fogPeak = fog;
            }
            else shower.toggle(time);
            return;
        }
        clearWeather(time);
        start = time;
        type = requested;
        if (type == Type.SNOW) snowfall.toggle(time);
        if (type == Type.RAIN || type == Type.STORM) shower.toggle(time);
        if (type == Type.STORM)
        {
            // Le scariche sono distanziate anche per lasciare esaurire il tuono precedente.
            strikes = new Strike[3];
            boolean left = random.nextBoolean();
            for (int i = 0; i < strikes.length; i++)
            {
                double x = random.nextDouble(0.23, 0.47);
                strikes[i] = new Strike(random.nextLong(), time + 4 + 8.5 * i + random.nextDouble(1.3),
                        left ? x : 1 - x, random.nextDouble(0.48, 0.73), random.nextDouble(300, 920));
                left = !left;
            }
        }
    }

    void update(double time)
    {
        if (type == Type.CLEAR && time >= nextEvent) toggle(choose(), time);
        double elapsed = time - start;
        if (type == Type.RAIN || type == Type.STORM)
        {
            rain = shower.update(time);
            if (type == Type.STORM) storm = rain.clouds();
            if (elapsed >= RainWeather.DURATION - RainWeather.DRYING) clearing = true;
            if (rain == RainWeather.CLEAR) clearWeather(time);
        }
        else if (type == Type.SNOW)
        {
            snow = snowfall.update(time);
            if (elapsed >= SnowWeather.DURATION - SnowWeather.STOP_DURATION) clearing = true;
            if (snow == SnowWeather.CLEAR) clearWeather(time);
        }
        else if (type == Type.FOG)
        {
            if (elapsed >= 27) clearing = true;
            fog = smooth(elapsed / 7) * smooth((36 - elapsed) / 9);
            if (!Double.isNaN(fogStop)) fog = Math.min(fog, fogPeak * smooth(1 - (time - fogStop) / 5));
            if (clearing && fog == 0) clearWeather(time);
        }
    }

    private double smooth(double value)
    {
        double x = Math.max(0, Math.min(1, value));
        return x * x * (3 - 2 * x);
    }

    // Una scarica singola non modifica la sequenza del temporale né la durata del meteo.
    void strikeAt(double time, double x, double y)
    {
        if (manualFlash(time) != null) return;
        manual = new Strike(random.nextLong(), time, x, y, random.nextDouble(300, 370));
        thunderPending = true;
    }

    Strike manualFlash(double time)
    {
        if (manual == null || time < manual.time || time >= manual.time + 1.1) return null;
        return manual;
    }

    // Il bagliore è soltanto visivo. Non anticipa il fulmine, il tuono o il danno.
    Strike charging(double time)
    {
        if (clearing) return null;
        for (Strike strike : strikes)
        {
            double remaining = strike.time - time;
            if (remaining > 0 && remaining < 0.75) return strike;
        }
        return null;
    }

    Strike flash(double time)
    {
        if (clearing) return null;
        for (Strike strike : strikes)
        {
            double age = time - strike.time;
            if (age >= 0 && age < 1.1) return strike;
        }
        return null;
    }

    // Nessuna coda di tuoni arretrati quando si torna da una pausa.
    Strike thunder(double time)
    {
        if (thunderPending && time >= manual.thunderTime())
        {
            thunderPending = false;
            if (time - manual.thunderTime() < 0.5) return manual;
        }
        while (!clearing && nextThunder < strikes.length && time >= strikes[nextThunder].thunderTime())
        {
            Strike strike = strikes[nextThunder++];
            if (time - strike.thunderTime() < 0.5) return strike;
        }
        return null;
    }
}
