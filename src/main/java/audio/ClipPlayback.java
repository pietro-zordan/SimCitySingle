package audio;

import javafx.application.Platform;
import javafx.scene.media.AudioClip;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// AudioClip.stop() può attendere il motore audio per diversi secondi.
// Il thread grafico conserva solo l'ultimo comando per ciascun suono.
final class ClipPlayback
{
    private final Executor onFinished;
    private final Map<AudioClip, Boolean> pending = new HashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(action ->
    {
        Thread thread = new Thread(action, "simcity-audio");
        thread.setDaemon(true);
        return thread;
    });

    ClipPlayback() { this(Platform::runLater); }

    ClipPlayback(Executor onFinished) { this.onFinished = onFinished; }

    void stop(AudioClip clip) { request(clip, false); }
    void restart(AudioClip clip) { request(clip, true); }

    private void request(AudioClip clip, boolean replay)
    {
        if (worker.isShutdown()) return;
        if (pending.containsKey(clip))
        {
            pending.put(clip, replay);
            return;
        }
        if (!clip.isPlaying())
        {
            if (replay) clip.play();
            return;
        }

        pending.put(clip, replay);
        worker.execute(() ->
        {
            try
            {
                clip.stop();
            }
            finally
            {
                onFinished.execute(() ->
                {
                    if (Boolean.TRUE.equals(pending.remove(clip))) clip.play();
                });
            }
        });
    }

    void close()
    {
        pending.clear();
        worker.shutdown();
    }
}
