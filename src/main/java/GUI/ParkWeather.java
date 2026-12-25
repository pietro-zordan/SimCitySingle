package GUI;

import util.DayCycle;

// Usa l'orologio del paesaggio. La neve e le pozzanghere residue non sono pioggia.
final class ParkWeather
{
    private double lastRain;
    private double recoveryStart = Double.NaN;
    private double beforeRain;
    private double dryness;

    double update(double time, double drops)
    {
        if (drops > 0) lastRain = time;
        double dryTime = time - lastRain - 3 * DayCycle.SECONDS;
        if (dryTime >= 0)
        {
            dryness = Math.min(1, dryTime / 20);
            beforeRain = dryness;
            recoveryStart = Double.NaN;
        }
        else if (dryness > 0)
        {
            // Le chiome tornano verdi gradualmente, anche dopo un acquazzone breve.
            if (Double.isNaN(recoveryStart)) recoveryStart = time;
            dryness = beforeRain * Math.max(0, 1 - (time - recoveryStart) / 5);
        }
        return Math.round(dryness * 24) / 24.0;
    }
}
