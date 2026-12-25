package audio;

import javafx.scene.media.AudioClip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClipPlaybackTest
{
    private final LinkedBlockingQueue<Runnable> finished = new LinkedBlockingQueue<>();
    private final ClipPlayback audio = new ClipPlayback(finished::add);
    private final AudioClip sound = mock(AudioClip.class);

    @AfterEach
    void close() { audio.close(); }

    @Test
    void idleClipsNeverNeedAStop()
    {
        audio.stop(sound);
        audio.restart(sound);
        verify(sound, never()).stop();
        verify(sound).play();
    }

    @Test
    void slowStopDoesNotBlockTheCallerAndOnlyTheLastRequestCounts() throws Exception
    {
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        when(sound.isPlaying()).thenReturn(true);
        doAnswer(call ->
        {
            started.countDown();
            release.await(3, TimeUnit.SECONDS);
            return null;
        }).when(sound).stop();

        try
        {
            audio.restart(sound);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 100; i++) audio.restart(sound);
            audio.stop(sound);
            assertTrue(finished.isEmpty());
        }
        finally
        {
            release.countDown();
        }
        var completion = finished.poll(2, TimeUnit.SECONDS);
        assertNotNull(completion);
        completion.run();
        verify(sound).stop();
        verify(sound, never()).play();
    }

    @Test
    void restartWaitsForTheOldPlaybackToStop() throws Exception
    {
        when(sound.isPlaying()).thenReturn(true);
        audio.restart(sound);
        var completion = finished.poll(2, TimeUnit.SECONDS);
        assertNotNull(completion);
        verify(sound, never()).play();
        completion.run();
        verify(sound).play();
    }
}
