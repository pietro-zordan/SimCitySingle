package audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

// Un'unica uscita per musica ed effetti. Nessun comando audio nativo sul thread JavaFX.
final class ClipPlayback implements AutoCloseable
{
    static final int RATE = 44100;
    private static final long BLOCK_NANOS = 10_000_000L;
    private static final long RETRY_NANOS = 1_000_000_000L;
    private final float[] stereo = new float[2 * RATE / 100]; // 10 ms
    private final byte[] bytes = new byte[stereo.length * 2];
    private final List<AudioTrack> tracks = new ArrayList<>();
    private final Output output;
    private final Thread worker = new Thread(this::stream, "simcity-audio");
    private final AtomicBoolean reconnect = new AtomicBoolean();
    private volatile boolean closed;
    private volatile long silentUntil = System.nanoTime();
    private float gain = 1;

    interface Output
    {
        SourceDataLine create() throws LineUnavailableException;
    }

    ClipPlayback() { this(() -> AudioSystem.getSourceDataLine(AudioOutput.FORMAT)); }

    ClipPlayback(Output output)
    {
        this.output = output;
        worker.setDaemon(true);
    }

    // Tutte le tracce vengono registrate prima di avviare il mixer.
    AudioTrack load(URL url)
    {
        try (var stream = AudioSystem.getAudioInputStream(url))
        {
            AudioFormat format = stream.getFormat();
            int channels = format.getChannels();
            if (!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding()) || format.isBigEndian()
                    || format.getSampleSizeInBits() != 16 || channels < 1 || channels > 2
                    || format.getFrameSize() != channels * 2 || format.getSampleRate() <= 0)
            {
                throw new IllegalArgumentException("Expected 16-bit PCM WAV: " + url);
            }
            byte[] data = stream.readAllBytes();
            if (data.length == 0) throw new IllegalArgumentException("Empty audio: " + url);
            short[] samples = new short[data.length / 2];
            ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
            AudioTrack track = new AudioTrack(samples, channels, format.getSampleRate());
            tracks.add(track);
            return track;
        }
        catch (IOException | UnsupportedAudioFileException error)
        {
            throw new IllegalStateException("Cannot load audio: " + url, error);
        }
    }

    // Rumore del rotore, sintetizzato una sola volta prima dell'avvio del mixer.
    AudioTrack rotor()
    {
        int rate = 22050;
        short[] samples = new short[2 * rate];
        var random = new java.util.Random(75);
        double wind = 0;
        for (int i = 0; i < samples.length; i++)
        {
            double t = 2 * Math.PI * i / rate;
            double blade = 16 * t + 0.12 * Math.sin(2.5 * t);
            double beat = Math.pow(0.5 + 0.5 * Math.cos(blade), 4);
            wind = 0.84 * wind + 0.16 * (2 * random.nextDouble() - 1);
            double thump = Math.sin(82 * t + 0.4 * Math.sin(blade)) + 0.5 * Math.sin(129 * t);
            double turbine = Math.sin(421 * t + 1.3 * Math.sin(t));
            double sample = (0.25 + 0.75 * beat) * (0.38 * thump + 0.32 * wind) + 0.038 * turbine;
            samples[i] = (short) (30000 * sample);
        }
        AudioTrack track = new AudioTrack(samples, 1, rate);
        track.setLooping(true);
        track.setVolume(0);
        tracks.add(track);
        return track;
    }

    void start() { worker.start(); }

    // La richiesta dell'utente non deve mai attendere la chiusura del dispositivo.
    void reconnect() { reconnect.set(true); }

    // Le tracce continuano ad avanzare anche nel breve silenzio prima del boato.
    void quietFor(int millis)
    {
        silentUntil = System.nanoTime() + millis * 1_000_000L;
    }

    // Raccorda il volume in un blocco di 10 ms senza scatti tra i canali.
    void applyVolume(float[] samples, long now)
    {
        float target = now - silentUntil < 0 ? 0 : 1;
        if (gain == 1 && target == 1) return;
        for (int i = 0; i < samples.length; i += 2)
        {
            float level = gain + (target - gain) * (i + 2) / samples.length;
            samples[i] *= level;
            samples[i + 1] *= level;
        }
        gain = target;
    }

    private void mix()
    {
        Arrays.fill(stereo, 0);
        for (AudioTrack track : tracks) track.mix(stereo);
        applyVolume(stereo, System.nanoTime());
        for (int i = 0; i < stereo.length; i++)
        {
            int value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(stereo[i])));
            bytes[i * 2] = (byte) value;
            bytes[i * 2 + 1] = (byte) (value >> 8);
        }
    }

    // Il tempo delle tracce avanza anche quando la linea è bloccata o scollegata.
    private void stream()
    {
        AudioOutput active = null;
        List<AudioOutput> retiring = new ArrayList<>(2);
        long next = System.nanoTime();
        long retry = next;
        boolean reported = false;
        try
        {
            while (!closed)
            {
                long now = System.nanoTime();
                if (now < next)
                {
                    LockSupport.parkNanos(next - now);
                    continue;
                }

                retiring.removeIf(line -> !line.isAlive());
                if (reconnect.getAndSet(false))
                {
                    if (active != null)
                    {
                        active.retire();
                        retiring.add(active);
                        active = null;
                    }
                    retry = now;
                }
                else if (active != null)
                {
                    String problem = active.problem(now);
                    if (problem != null)
                    {
                        if (!reported)
                        {
                            System.getLogger(ClipPlayback.class.getName()).log(System.Logger.Level.WARNING,
                                    "Audio unavailable, retrying: " + problem);
                            reported = true;
                        }
                        retry = active.timedOut() ? now : now + RETRY_NANOS;
                        active.retire();
                        retiring.add(active);
                        active = null;
                    }
                    else if (reported && active.hasPlayed())
                    {
                        System.getLogger(ClipPlayback.class.getName()).log(System.Logger.Level.INFO,
                                "Audio playback resumed");
                        reported = false;
                    }
                }

                // Con due chiamate native ancora sospese si aspetta il rilascio
                // di almeno una, senza creare altri thread né accodare suoni.
                if (active == null && retiring.size() < 2 && now >= retry)
                {
                    active = new AudioOutput(output, bytes.length);
                }
                mix();
                if (active != null) active.offer(bytes);
                next = Math.max(next + BLOCK_NANOS, System.nanoTime() - 2 * BLOCK_NANOS);
            }
        }
        finally
        {
            if (active != null) active.retire();
        }
    }

    @Override
    public void close()
    {
        closed = true;
        LockSupport.unpark(worker);
        for (AudioTrack track : tracks) track.stop();
    }
}
