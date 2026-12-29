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
    void preBlastSilenceFadesBothChannelsAndExpiresWithoutAResumeCommand()
    {
        var mixer = new ClipPlayback();
        long start = System.nanoTime();
        mixer.quietFor(140);
        float[] block = {8, 4, 8, 4};
        mixer.applyVolume(block, start);
        assertArrayEquals(new float[]{4, 2, 0, 0}, block);
        block = new float[]{8, 4, 8, 4};
        mixer.applyVolume(block, start + 60_000_000L);
        assertArrayEquals(new float[4], block);
        block = new float[]{8, 4, 8, 4};
        mixer.applyVolume(block, System.nanoTime() + 150_000_000L);
        assertArrayEquals(new float[]{4, 2, 8, 4}, block);
        block = new float[]{8, 4, 8, 4};
        mixer.applyVolume(block, System.nanoTime() + 160_000_000L);
        assertArrayEquals(new float[]{8, 4, 8, 4}, block);
    }

    @Test
    void rotorLoopsAndStopsWithoutOpeningAnAudioDevice()
    {
        var mixer = new ClipPlayback();
        AudioTrack rotor = mixer.rotor();
        assertFalse(rotor.isPlaying());
        rotor.setVolume(0.19);
        rotor.play();
        float[] samples = new float[ClipPlayback.RATE * 5];
        rotor.mix(samples);
        assertTrue(rotor.isPlaying());
        double peak = 0;
        for (float sample : samples) peak = Math.max(peak, Math.abs(sample));
        assertTrue(peak > 100 && peak < 6000);
        rotor.stop();
        float[] silence = new float[256];
        rotor.mix(silence);
        assertArrayEquals(new float[256], silence);
    }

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
        when(broken.write(any(), anyInt(), anyInt())).thenThrow(new IllegalStateException("disconnected"));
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

    @Test
    void stuckNativeWriteDoesNotFreezeOtherSoundsOrReplayOldClicks() throws Exception
    {
        var blocked = mock(SourceDataLine.class);
        var working = mock(SourceDataLine.class);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var heard = new CountDownLatch(1);
        when(blocked.write(any(), anyInt(), anyInt())).thenAnswer(call ->
        {
            started.countDown();
            // Simula un driver che ignora anche la richiesta di interruzione.
            while (release.getCount() > 0)
            {
                try { release.await(); }
                catch (InterruptedException ignored) { }
            }
            return call.getArgument(2);
        });
        when(working.write(any(), anyInt(), anyInt())).thenAnswer(call ->
        {
            for (byte sample : (byte[]) call.getArgument(0))
            {
                if (sample != 0)
                {
                    heard.countDown();
                    break;
                }
            }
            return call.getArgument(2);
        });
        var device = mock(ClipPlayback.Output.class);
        when(device.create()).thenReturn(blocked, working);
        try (var audio = new ClipPlayback(device))
        {
            var music = audio.load(getClass().getResource("/music-effects/sea_monster.wav"));
            var click = audio.load(getClass().getResource("/music-effects/menu_home.wav"));
            music.play();
            audio.start();
            assertTrue(started.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 200; i++) click.restart();
            assertTrue(heard.await(3, TimeUnit.SECONDS));
            assertFalse(click.isPlaying());
            assertTrue(music.isPlaying());
            verify(blocked, timeout(1000)).close();
        }
        finally
        {
            release.countDown();
        }
    }

    @Test
    void reconnectsIfWritesSucceedButThePlayheadStops() throws Exception
    {
        var silent = mock(SourceDataLine.class);
        var replacement = mock(SourceDataLine.class);
        when(silent.write(any(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        when(silent.getLongFramePosition()).thenReturn(441L);
        when(replacement.write(any(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        var device = mock(ClipPlayback.Output.class);
        when(device.create()).thenReturn(silent, replacement);
        try (var audio = new ClipPlayback(device))
        {
            audio.start();
            verify(replacement, timeout(3000).atLeastOnce()).write(any(), anyInt(), anyInt());
            verify(silent, timeout(1000)).close();
        }
    }

    @Test
    void manualReconnectKeepsTheMusicPlayingAndClosesBothLines() throws Exception
    {
        var original = mock(SourceDataLine.class);
        var replacement = mock(SourceDataLine.class);
        when(original.write(any(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        when(replacement.write(any(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        var device = mock(ClipPlayback.Output.class);
        when(device.create()).thenReturn(original, replacement);
        try (var audio = new ClipPlayback(device))
        {
            var music = audio.load(getClass().getResource("/music-effects/sea_monster.wav"));
            music.play();
            audio.start();
            verify(original, timeout(2000).atLeastOnce()).write(any(), anyInt(), anyInt());
            audio.reconnect();
            verify(replacement, timeout(2000).atLeastOnce()).write(any(), anyInt(), anyInt());
            verify(original, timeout(1000)).close();
            assertTrue(music.isPlaying());
        }
        verify(replacement, timeout(1000)).close();
    }
}
