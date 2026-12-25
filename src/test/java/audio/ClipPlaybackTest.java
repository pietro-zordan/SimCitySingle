package audio;

import javafx.scene.media.AudioClip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClipPlaybackTest
{
    private final ClipPlayback audio = new ClipPlayback();
    private final AudioClip sound = mock(AudioClip.class);

    @AfterEach
    void close() { audio.close(); }

    @Test
    void idleClipsNeverNeedAStop()
    {
        audio.restart(sound);
        verify(sound, timeout(2000)).play();
        verify(sound, never()).stop();
    }

    @Test
    void repeatedPlayDoesNotStopOrOverlapAnActiveClip()
    {
        when(sound.isPlaying()).thenReturn(true);
        for (int i = 0; i < 100; i++) audio.play(sound);
        verify(sound, timeout(2000).atLeastOnce()).isPlaying();
        verify(sound, never()).stop();
        verify(sound, never()).play();
    }

    @Test
    void slowStopDoesNotBlockCallerAndLatestStopCancelsRestart() throws Exception
    {
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        when(sound.isPlaying()).thenReturn(true);
        doAnswer(call ->
        {
            started.countDown();
            release.await(3, TimeUnit.SECONDS);
            when(sound.isPlaying()).thenReturn(false);
            return null;
        }).when(sound).stop();

        try
        {
            audio.restart(sound);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 100; i++) audio.restart(sound);
            audio.stop(sound);
            assertFalse(audio.isPlaying(sound));
        }
        finally
        {
            release.countDown();
        }
        // Un secondo suono fa da barriera: il worker ha terminato il primo stop.
        AudioClip other = mock(AudioClip.class);
        audio.play(other);
        verify(other, timeout(2000)).play();
        verify(sound, never()).play();
    }

    @Test
    void slowPlayDoesNotBlockCaller() throws Exception
    {
        var release = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        doAnswer(call ->
        {
            started.countDown();
            release.await(3, TimeUnit.SECONDS);
            return null;
        }).when(sound).play();

        try
        {
            audio.play(sound);
            assertTrue(started.await(2, TimeUnit.SECONDS));
            assertTrue(audio.isPlaying(sound));
            audio.stop(sound);
            assertFalse(audio.isPlaying(sound));
        }
        finally
        {
            release.countDown();
        }
    }
}
