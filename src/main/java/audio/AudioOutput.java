package audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

// Una sessione possiede una sola linea. Anche apertura e chiusura possono bloccarsi
// nel driver, quindi nessuna chiamata alla linea viene fatta dal mixer.
final class AudioOutput
{
    static final AudioFormat FORMAT = new AudioFormat(ClipPlayback.RATE, 16, 2, true, false);
    private static final long TIMEOUT = 1_000_000_000L;
    private static final int BUFFER_COUNT = 5;
    private final ArrayBlockingQueue<byte[]> free = new ArrayBlockingQueue<>(BUFFER_COUNT);
    private final ArrayBlockingQueue<byte[]> ready = new ArrayBlockingQueue<>(BUFFER_COUNT);
    private final Thread writer = new Thread(this::write, "simcity-audio-output");
    private final ClipPlayback.Output device;
    private final int blockSize;
    private final long started = System.nanoTime();
    private volatile long lastProgress = started;
    private volatile String failure;
    private volatile boolean retired;
    private volatile SourceDataLine opened;
    private final AtomicBoolean closing = new AtomicBoolean();
    private Thread closer;

    AudioOutput(ClipPlayback.Output device, int blockSize)
    {
        this.device = device;
        this.blockSize = blockSize;
        for (int i = 0; i < BUFFER_COUNT; i++) free.add(new byte[blockSize]);
        writer.setDaemon(true);
        writer.start();
    }

    // Al massimo 50 ms in attesa. Se manca spazio si scarta il blocco più vecchio.
    void offer(byte[] data)
    {
        byte[] buffer = free.poll();
        if (buffer == null) buffer = ready.poll();
        if (buffer == null) return;
        System.arraycopy(data, 0, buffer, 0, blockSize);
        ready.add(buffer);
    }

    private void write()
    {
        SourceDataLine line = null;
        try
        {
            line = device.create();
            if (retired) return;
            line.open(FORMAT, blockSize * 6);
            opened = line;
            // Parti con 30 ms di suono per assorbire brevi ritardi del sistema.
            while (!retired && ready.size() < 3) Thread.sleep(2);
            if (retired) return;
            line.start();
            long position = line.getLongFramePosition();
            long check = System.nanoTime();
            while (!retired)
            {
                byte[] data = ready.take();
                if (retired) return;
                int count = line.write(data, 0, blockSize);
                free.add(data);
                if (retired) return;
                if (count != blockSize) throw new LineUnavailableException("incomplete write");
                long now = System.nanoTime();
                // Alcuni dispositivi accettano i dati anche quando la riproduzione è ferma.
                if (now - check >= TIMEOUT / 4)
                {
                    long next = line.getLongFramePosition();
                    if (next != position || next == -1) lastProgress = now;
                    position = next;
                    check = now;
                }
            }
        }
        catch (InterruptedException stopped)
        {
            Thread.currentThread().interrupt();
        }
        catch (LineUnavailableException | RuntimeException error)
        {
            failure = error.toString();
        }
        finally
        {
            closeLine(line);
        }
    }

    private void closeLine(SourceDataLine line)
    {
        if (line == null || !closing.compareAndSet(false, true)) return;
        try { line.close(); }
        catch (RuntimeException ignored) { /* Dispositivo già scollegato. */ }
    }

    String problem(long now)
    {
        if (failure != null) return failure;
        if (!writer.isAlive()) return "audio thread stopped";
        if (now - lastProgress > TIMEOUT) return "device stopped advancing";
        return null;
    }

    boolean isAlive() { return writer.isAlive() || (closer != null && closer.isAlive()); }
    boolean hasPlayed() { return lastProgress != started; }
    boolean timedOut() { return failure == null && isAlive(); }

    void retire()
    {
        retired = true;
        writer.interrupt();
        // La chiusura può sbloccare una write nativa che ignora interrupt.
        if (opened != null && !closing.get())
        {
            closer = new Thread(() -> closeLine(opened), "simcity-audio-close");
            closer.setDaemon(true);
            closer.start();
        }
    }
}
