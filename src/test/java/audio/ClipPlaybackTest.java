package audio;

import org.junit.jupiter.api.Test;

import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClipPlaybackTest
{
    private final AudioTrack tick = new AudioTrack(new short[]{100, 200, 300}, 1, 44100);

    @Test
    void repeatedPlayDoesNotStackOrRestartTheSameSound()
    {
        tick.play();
        tick.mix(new float[2]);
        for (int i = 0; i < 100; i++) tick.play();
        float[] result = new float[6];
        tick.mix(result);
        assertArrayEquals(new float[]{200, 200, 300, 300, 0, 0}, result);
        assertFalse(tick.isPlaying());
    }

    @Test
    void restartAndStopOnlyAffectTheSelectedSound()
    {
        var music = new AudioTrack(new short[]{10, -20}, 2, 44100);
        music.setLooping(true);
        music.play();
        tick.play();
        tick.mix(new float[2]);
        for (int i = 0; i < 100; i++) tick.restart();
        float[] result = new float[2];
        tick.mix(result);
        music.mix(result);
        assertArrayEquals(new float[]{110, 80}, result);
        tick.stop();
        assertFalse(tick.isPlaying());
        assertTrue(music.isPlaying());
        music.setVolume(0.5);
        result = new float[2];
        tick.mix(result);
        music.mix(result);
        assertArrayEquals(new float[]{5, -10}, result);
    }

    @Test
    void halfRateMonoInterpolatesAndRespectsBalance()
    {
        var sound = new AudioTrack(new short[]{100, 200}, 1, 22050);
        sound.play(0.5, 1, 1);
        float[] result = new float[8];
        sound.mix(result);
        assertArrayEquals(new float[]{0, 50, 0, 75, 0, 100, 0, 100}, result);
        assertFalse(sound.isPlaying());
    }

    @Test
    void stopAndRestartDoNotWaitForDeviceIO() throws Exception
    {
        var line = mock(SourceDataLine.class);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(line.available()).thenReturn(8192);
        when(line.write(any(), anyInt(), anyInt())).thenAnswer(call ->
        {
            started.countDown();
            release.await(3, TimeUnit.SECONDS);
            return call.getArgument(2);
        });
        try (var audio = new ClipPlayback(() -> line))
        {
            var sound = audio.load(getClass().getResource("/music-effects/sea_monster.wav"));
            sound.play();
            audio.start();
            assertTrue(started.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 100; i++) sound.restart();
            sound.stop();
            assertFalse(sound.isPlaying());
            verify(line, never()).stop();
        }
        finally
        {
            release.countDown();
        }
        verify(line, timeout(2000)).close();
    }

    @Test
    void reconnectsAfterOutputFailureWithoutReplayingExpiredEffects() throws Exception
    {
        var broken = mock(SourceDataLine.class);
        var working = mock(SourceDataLine.class);
        when(broken.available()).thenThrow(new IllegalStateException("disconnected"));
        when(working.available()).thenReturn(8192);
        when(working.write(any(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        var device = mock(ClipPlayback.Output.class);
        when(device.create()).thenReturn(broken, working);
        try (var audio = new ClipPlayback(device))
        {
            var sound = audio.load(getClass().getResource("/music-effects/menu_home.wav"));
            sound.play();
            audio.start();
            verify(working, timeout(3500).atLeastOnce()).write(any(), anyInt(), anyInt());
            verify(broken).close();
            assertFalse(sound.isPlaying());
        }
    }
}
