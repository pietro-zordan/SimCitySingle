package audio;

import java.util.concurrent.atomic.AtomicReference;

// I campioni restano in memoria. JavaFX cambia soltanto la riproduzione corrente.
final class AudioTrack
{
    private final short[] samples;
    private final int channels;
    private final int frames;
    private final double step;
    private final AtomicReference<Playback> current = new AtomicReference<>();
    private volatile double volume = 1;
    private boolean looping;

    private static final class Playback
    {
        final double left, right, speed;
        double position; // Solo il mixer fa avanzare la traccia.

        Playback(double gain, double balance, double speed)
        {
            left = gain * Math.min(1, 1 - balance);
            right = gain * Math.min(1, 1 + balance);
            this.speed = speed;
        }
    }

    AudioTrack(short[] samples, int channels, double sampleRate)
    {
        this.samples = samples;
        this.channels = channels;
        frames = samples.length / channels;
        step = sampleRate / ClipPlayback.RATE;
    }

    void setLooping(boolean looping) { this.looping = looping; }
    void setVolume(double volume) { this.volume = volume; }
    double getVolume() { return volume; }
    boolean isPlaying() { return current.get() != null; }
    void stop() { current.set(null); }
    void restart() { current.set(new Playback(1, 0, step)); }
    void play() { play(1); }
    void play(double gain) { play(gain, 0, 1); }

    void play(double gain, double balance, double speed)
    {
        current.compareAndSet(null, new Playback(gain, balance, speed * step));
    }

    // Somma una porzione della traccia all'uscita stereo. L'interpolazione consente
    // di usare anche i WAV a 22,05 o 48 kHz e di cambiare la velocità del tuono.
    void mix(float[] output)
    {
        Playback playing = current.get();
        if (playing == null) return;
        double gain = volume;
        for (int i = 0; i < output.length; i += 2)
        {
            int frame = (int) playing.position;
            double fraction = playing.position - frame;
            int a = frame * channels;
            int b = a + channels;
            if (b == samples.length) b = looping ? 0 : a;
            output[i] += interpolate(a, b, fraction) * gain * playing.left;
            output[i + 1] += interpolate(a + channels - 1, b + channels - 1, fraction) * gain * playing.right;
            playing.position += playing.speed;
            if (playing.position >= frames)
            {
                if (!looping)
                {
                    // Uno stop o un riavvio richiesto nel frattempo ha la precedenza.
                    current.compareAndSet(playing, null);
                    return;
                }
                playing.position %= frames;
            }
        }
    }

    private double interpolate(int a, int b, double fraction)
    {
        return samples[a] + (samples[b] - samples[a]) * fraction;
    }
}
