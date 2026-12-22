package util;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/*
 * Profiler facoltativo per confrontare le prestazioni durante una partita.
 * Si attiva con l'opzione JVM -Dsimcity.perf=true; non modifica il modello.
 */
public final class PerformanceMonitor
{
    private static final boolean ENABLED = Boolean.getBoolean("simcity.perf");
    private static final long REPORT_INTERVAL = 5_000_000_000L;
    private static final Map<String, Sample> samples = new LinkedHashMap<>();
    private static long firstPulse;
    private static long pulseCount;

    private static final class Sample
    {
        long count;
        long total;
        long maximum;
    }

    private PerformanceMonitor() { }

    // Indica se è stata richiesta la misurazione delle prestazioni.
    public static boolean isEnabled()
    {
        return ENABLED;
    }

    // Registra l'istante iniziale senza interrogare il timer quando il profiler è disattivato.
    public static long start()
    {
        return ENABLED ? System.nanoTime() : 0L;
    }

    // Aggiorna numero, durata totale e durata massima delle misurazioni di una fase.
    public static void end(String phase, long started)
    {
        if (!ENABLED)
        {
            return;
        }

        long elapsed = System.nanoTime() - started;
        synchronized (samples)
        {
            Sample sample = samples.computeIfAbsent(phase, key -> new Sample());
            sample.count++;
            sample.total += elapsed;
            sample.maximum = Math.max(sample.maximum, elapsed);
        }
    }

    // Azzera soltanto il conteggio degli impulsi grafici all'apertura di una nuova vista.
    public static void resetPulses()
    {
        firstPulse = 0;
        pulseCount = 0;
    }

    // Ogni cinque secondi stampa gli impulsi JavaFX e le misurazioni raccolte.
    // Gli impulsi non equivalgono necessariamente ai fotogrammi effettivamente presentati dalla GPU.
    public static void pulse(long now)
    {
        if (!ENABLED)
        {
            return;
        }

        if (firstPulse == 0)
        {
            firstPulse = now;
            return;
        }

        pulseCount++;
        long elapsed = now - firstPulse;
        if (elapsed < REPORT_INTERVAL)
        {
            return;
        }

        double pulsesPerSecond = pulseCount * 1_000_000_000.0 / elapsed;
        firstPulse = now;
        pulseCount = 0;

        Map<String, Sample> report;
        synchronized (samples)
        {
            report = new LinkedHashMap<>(samples);
            samples.clear();
        }

        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        System.out.printf(Locale.ROOT,
                "[SimCity performance] JavaFX pulses/s: %.1f | Heap JVM: %.1f / %.1f MiB (max %.1f MiB)%n",
                pulsesPerSecond, used / 1048576.0, runtime.totalMemory() / 1048576.0,
                runtime.maxMemory() / 1048576.0);

        for (Map.Entry<String, Sample> entry : report.entrySet())
        {
            Sample sample = entry.getValue();
            System.out.printf(Locale.ROOT, "  %s: media %.3f ms | max %.3f ms | campioni %d%n",
                    entry.getKey(), sample.total / (sample.count * 1_000_000.0),
                    sample.maximum / 1_000_000.0, sample.count);
        }
    }
}
