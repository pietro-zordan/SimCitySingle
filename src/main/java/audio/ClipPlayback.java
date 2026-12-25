package audio;

import javafx.scene.media.AudioClip;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// Le operazioni native di AudioClip non devono mai bloccare il thread grafico.
final class ClipPlayback
{
    private enum Kind { PLAY, RESTART, STOP }
    private record Command(Kind kind, Runnable action) { }
    private final Map<AudioClip, Command> pending = new HashMap<>();
    private final Set<AudioClip> scheduled = new HashSet<>();
    private final Map<AudioClip, Long> active = new HashMap<>();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(action ->
    {
        Thread thread = new Thread(action, "simcity-audio");
        thread.setDaemon(true);
        return thread;
    });
    private boolean closed;

    ClipPlayback()
    {
        worker.scheduleWithFixedDelay(this::refreshStatus, 100, 100, TimeUnit.MILLISECONDS);
    }

    void play(AudioClip clip) { request(clip, new Command(Kind.PLAY, clip::play)); }
    void play(AudioClip clip, double volume) { request(clip, new Command(Kind.PLAY, () -> clip.play(volume))); }
    void play(AudioClip clip, double volume, double balance, double rate, double pan, int priority)
    {
        request(clip, new Command(Kind.PLAY, () -> clip.play(volume, balance, rate, pan, priority)));
    }
    void stop(AudioClip clip) { request(clip, new Command(Kind.STOP, null)); }
    void restart(AudioClip clip) { request(clip, new Command(Kind.RESTART, clip::play)); }

    // Al massimo un comando in attesa per suono, anche se arrivano centinaia di clic.
    private synchronized void request(AudioClip clip, Command command)
    {
        if (closed) return;
        pending.put(clip, command);
        if (scheduled.add(clip)) worker.execute(() -> drain(clip));
    }

    // Lo stato letto da JavaFX è una fotografia, non una chiamata al motore audio.
    synchronized boolean isPlaying(AudioClip clip)
    {
        Command command = pending.get(clip);
        if (command != null) return command.kind != Kind.STOP;
        return active.containsKey(clip);
    }

    private void drain(AudioClip clip)
    {
        Command command;
        synchronized (this)
        {
            command = pending.remove(clip);
        }
        try
        {
            if (command == null) return;
            boolean playing = clip.isPlaying();
            if (command.kind != Kind.PLAY && playing)
            {
                clip.stop();
                playing = false;
            }
            if (command.kind == Kind.STOP)
            {
                synchronized (this) { active.remove(clip); }
                return;
            }

            // Uno stop richiesto nel frattempo non deve essere seguito da un vecchio play.
            synchronized (this)
            {
                if (closed || pending.containsKey(clip)) return;
                active.put(clip, System.nanoTime() + 250_000_000L);
            }
            if (!playing) command.action.run();
        }
        catch (RuntimeException error)
        {
            synchronized (this) { active.remove(clip); }
            System.err.println("Unable to play audio: " + error);
        }
        finally
        {
            synchronized (this)
            {
                if (!closed && pending.containsKey(clip)) worker.execute(() -> drain(clip));
                else scheduled.remove(clip);
            }
        }
    }

    // Verifica soltanto le clip già avviate, a 10 Hz anziché a ogni fotogramma.
    private void refreshStatus()
    {
        Map<AudioClip, Long> snapshot;
        synchronized (this) { snapshot = new HashMap<>(active); }
        long now = System.nanoTime();
        for (var entry : snapshot.entrySet())
        {
            if (now < entry.getValue()) continue;
            try
            {
                if (entry.getKey().isPlaying()) continue;
            }
            catch (RuntimeException error)
            {
                System.err.println("Unable to read audio status: " + error);
            }
            synchronized (this) { active.remove(entry.getKey()); }
        }
    }

    synchronized void close()
    {
        if (closed) return;
        closed = true;
        pending.clear();
        worker.execute(() ->
        {
            Set<AudioClip> sounds;
            synchronized (this)
            {
                sounds = new HashSet<>(active.keySet());
                active.clear();
            }
            for (AudioClip sound : sounds)
            {
                try { if (sound.isPlaying()) sound.stop(); }
                catch (RuntimeException error) { System.err.println("Unable to stop audio: " + error); }
            }
        });
        worker.shutdown();
    }
}
