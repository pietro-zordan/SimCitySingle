package audio;

import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import java.net.URL;
import java.util.EnumMap;
import java.util.Random;
import audio.DaytimeSounds.Cue;
import audio.DaytimeSounds.Setting;

public class SoundManager
{

    private final ClipPlayback clips = new ClipPlayback();
    private final AudioClip homeSound;
    private final AudioClip restartSound;
    private final AudioClip newGameSound;
    private final AudioClip achievementsMenuSound;
    private final EnumMap<Ambience, MediaPlayer> ambience = new EnumMap<>(Ambience.class);
    private final DaytimeSounds daytime = new DaytimeSounds(new Random());
    private final EnumMap<Setting, MediaPlayer> dayPlayers = new EnumMap<>(Setting.class);
    private final EnumMap<Cue, AudioClip> dayClips = new EnumMap<>(Cue.class);
    private AudioClip currentCue;
    private final MediaPlayer snowBells;
    private double snowIntensity;
    private final AudioClip thunder;
    private final AudioClip wetTires;
    private final MediaPlayer rainPlayer;
    private double rainIntensity;
    private final MediaPlayer seaTheme;
    private final MediaPlayer monsterTheme;
    private final AudioClip seaBreach;
    private final AudioClip seaPlunge;
    private boolean atSea;
    private Ambience activeAmbience;
    private double lastSeaTime;
    private final AudioClip achievementSound;
    private final AudioClip tickAdvanceSound;
    private final AudioClip blackoutSound;
    private final AudioClip ufoPowerdownSound;
    private final AudioClip ufoHowlSound;
    private final AudioClip insuranceRebuildSound;
    private final AudioClip demolitionSound;
    private final AudioClip placementSound;
    private final AudioClip gridExpansionSound;
    private final AudioClip missileSound;
    private final MediaPlayer fireSiren;
    private final MediaPlayer fireHose;
    private final MediaPlayer firePlayer;
    private final MediaPlayer fireCracklePlayer;
    private final AudioClip missileGridImpactSound;
    private final AudioClip missileShieldImpactSound;
    private final MediaPlayer tsunamiPlayer;
    private final AudioClip nuclearExplosionSound;
    private final AudioClip economicBoomSound;
    private final AudioClip hackerAttackSound;
    private final AudioClip energyCrisisSound;
    private final AudioClip mailNotificationSound;
    private final AudioClip parchmentSound;
    private final AudioClip mailDockSound;
    private final AudioClip saveGameSound;
    private final AudioClip resumeGameSound;
    private final AudioClip loadGameSound;
    private final AudioClip earthquakeSound;
    private final AudioClip defeatSound;


    // Carica le risorse audio utilizzate durante la partita.
    public SoundManager()
    {
        homeSound = loadClip("menu_home.wav");
        restartSound = loadClip("menu_restart.wav");
        newGameSound = loadClip("menu_new_game.wav");
        achievementsMenuSound = loadClip("menu_achievements.wav");
        for (Ambience phase : Ambience.values())
        {
            ambience.put(phase, loadLoop(phase.file));
        }
        dayPlayers.put(Setting.STREET, ambience.get(Ambience.DAY));
        dayPlayers.put(Setting.PLAZA, loadLoop(Setting.PLAZA.file));
        dayPlayers.put(Setting.PARK, loadLoop(Setting.PARK.file));
        for (Cue cue : Cue.values())
        {
            dayClips.put(cue, loadClip(cue.file));
        }
        thunder = loadClip("thunder.wav");
        wetTires = loadClip("wet_tires.wav");
        rainPlayer = loadLoop("city_rain.wav");
        snowBells = loadPlayer("snow_bells.wav");
        seaTheme = loadPlayer("sea_theme.wav");
        seaTheme.setCycleCount(MediaPlayer.INDEFINITE);
        seaTheme.setVolume(0.35);
        monsterTheme = loadPlayer("sea_monster.wav");
        monsterTheme.setVolume(0.45);
        seaBreach = loadClip("sea_breach.wav");
        seaPlunge = loadClip("sea_plunge.wav");
        achievementSound = loadClip("achievement.wav");
        achievementSound.setVolume(0.25);
        tickAdvanceSound = loadClip("tick_advance.wav");
        blackoutSound = loadClip("blackout.wav");
        ufoPowerdownSound = loadClip("ufo_powerdown.wav");
        ufoHowlSound = loadClip("ufo_howl.wav");
        insuranceRebuildSound = loadClip("insurance_rebuild.wav");
        demolitionSound = loadClip("demolition.wav");
        placementSound = loadClip("placement.wav");
        gridExpansionSound = loadClip("grid_expansion.wav");
        missileSound = loadClip("missile_flyby.wav");
        missileGridImpactSound = loadClip("missile_grid_impact.wav");
        missileShieldImpactSound = loadClip("missile_shield_impact.wav");
        tsunamiPlayer = loadPlayer("tsunami_wave.wav");
        nuclearExplosionSound = loadClip("nuclear_explosion.wav");
        economicBoomSound = loadClip("economic_boom.wav");
        hackerAttackSound = loadClip("hacker_intrusion.wav");
        energyCrisisSound = loadClip("energy_crisis_alarm.wav");
        mailNotificationSound = loadClip("mail_notification.wav");
        parchmentSound = loadClip("parchment.wav");
        mailDockSound = loadClip("mail_dock.wav");
        saveGameSound = loadClip("save_game_camera.wav");
        earthquakeSound = loadClip("earthquake_rumble.wav");
        earthquakeSound.setVolume(1.0);
        resumeGameSound = loadClip("resume_game.wav");
        loadGameSound = loadClip("load_game.wav");
        defeatSound = loadClip("defeat.wav");
        fireSiren = loadLoop("fire_siren.wav");
        fireHose = loadLoop("fire_hose.wav");
        firePlayer = loadPlayer("fire_roar.wav");
        fireCracklePlayer = loadPlayer("fire.wav");
        firePlayer.setCycleCount(MediaPlayer.INDEFINITE);
        fireCracklePlayer.setCycleCount(MediaPlayer.INDEFINITE);

        // Il crackle originale resta come secondo livello,
        // più basso, per rendere l'incendio più vivo.
        fireCracklePlayer.setVolume(0.55);

        // Il tick deve restare percepibile senza diventare fastidioso
        // quando Next Turn viene premuto rapidamente.
        tickAdvanceSound.setVolume(0.72);

        // I suoni dell'interfaccia restano presenti ma non coprono gli eventi di gioco.
        mailNotificationSound.setVolume(0.68);
        mailDockSound.setVolume(0.52);
        saveGameSound.setVolume(0.78);
        resumeGameSound.setVolume(0.75);
        loadGameSound.setVolume(0.78);
        defeatSound.setVolume(0.85);
    }

    // Carica un breve effetto sonoro dalle risorse del gioco.
    private AudioClip loadClip(String fileName)
    {
        URL url = getClass().getResource("/music-effects/" + fileName);

        if (url == null)
        {
            throw new IllegalStateException("Sound not found: " + fileName);
        }

        return new AudioClip(url.toExternalForm());
    }

    // Carica un riproduttore per un effetto sonoro di maggiore durata.
    private MediaPlayer loadPlayer(String fileName)
    {
        URL url = getClass().getResource("/music-effects/" + fileName);

        if (url == null)
        {
            throw new IllegalStateException("Sound not found: " + fileName);
        }

        return new MediaPlayer(new Media(url.toExternalForm()));
    }

    private MediaPlayer loadLoop(String file)
    {
        MediaPlayer player = loadPlayer(file);
        player.setCycleCount(MediaPlayer.INDEFINITE);
        player.setVolume(0);
        return player;
    }

    // Riproduce il suono dello sblocco di un obiettivo.
    public void playAchievementSound()
    {
        clips.play(achievementSound);
    }

    // Riproduce il suono dell'avanzamento del tick senza sovrapporne copie.
    public void playTickAdvanceSound()
    {
        clips.play(tickAdvanceSound);
    }

    // Riavvia il suono del blackout.
    public void playBlackoutSound()
    {
        clips.restart(blackoutSound);
    }

    /** Accompagna il graduale spegnimento della schermata dell'avvistamento. */
    public void playUfoPowerdownSound()
    {
        clips.restart(ufoPowerdownSound);
    }

    /** Avvia l'ululato dell'UFO insieme al suo movimento sulla griglia. */
    public void playUfoHowlSound()
    {
        clips.restart(ufoHowlSound);
    }

    /** Interrompe i due suoni se la partita termina durante la scena. */
    public void stopUfoEncounterSounds()
    {
        clips.stop(ufoPowerdownSound);
        clips.stop(ufoHowlSound);
    }

    // Riproduce il suono della ricostruzione assicurativa.
    public void playInsuranceRebuildSound()
    {
        clips.play(insuranceRebuildSound);
    }

    // Riproduce il suono della demolizione.
    public void playDemolitionSound()
    {
        clips.play(demolitionSound);
    }

    // Riproduce il suono del piazzamento.
    public void playPlacementSound()
    {
        clips.play(placementSound);
    }

    // Riproduce il suono dell'espansione senza sovrapporlo a quello del piazzamento.
    public void playGridExpansionSound()
    {
        // Evita che il normale suono di piazzamento si sovrapponga
        // al cue speciale dell'espansione.
        clips.stop(placementSound);
        clips.play(gridExpansionSound);
    }

    // Riproduce il suono del missile in volo.
    public void playMissileSound()
    {
        clips.play(missileSound);
    }

    // La sirena sfuma all'arrivo. L'acqua segue i getti disegnati sulla griglia.
    public void setFireBrigade(double siren, boolean water)
    {
        if ((siren > 0 || water) && (atSea || clips.isPlaying(nuclearExplosionSound)))
        {
            siren = 0;
            water = false;
        }
        setLoopVolume(fireSiren, 0.21 * siren);
        setLoopVolume(fireHose, water ? 0.32 : 0);
    }

    // Aggiorna il volume senza riavviare la traccia a ogni fotogramma.
    private void setLoopVolume(MediaPlayer player, double volume)
    {
        volume = quantizeVolume(volume);
        double previous = player.getVolume();
        if (previous == volume) return;
        player.setVolume(volume);
        if (volume == 0) player.stop();
        else if (previous == 0) player.play();
    }

    // Evita centinaia di aggiornamenti del mixer per variazioni impercettibili.
    private static double quantizeVolume(double volume)
    {
        return Math.round(volume * 100) / 100.0;
    }

    private static void changeVolume(MediaPlayer player, double volume)
    {
        double rounded = quantizeVolume(volume);
        if (player.getVolume() != rounded) player.setVolume(rounded);
    }

    // Avvia i due effetti sonori dell'incendio.
    public void playFireSound()
    {
        firePlayer.setVolume(1.0);
        fireCracklePlayer.setVolume(0.55);

        firePlayer.play();
        fireCracklePlayer.play();
    }

    // Interrompe entrambi gli effetti sonori dell'incendio.
    public void stopFireSound()
    {
        setFireBrigade(0, false);
        firePlayer.stop();
        fireCracklePlayer.stop();
    }

    // Riproduce il suono dell'impatto del missile sulla griglia.
    public void playMissileGridImpactSound()
    {
        clips.play(missileGridImpactSound);
    }

    // Riproduce il suono dell'impatto contro lo scudo.
    public void playMissileShieldImpactSound()
    {
        clips.play(missileShieldImpactSound);
    }

    // Avvia il suono dello tsunami dall'inizio.
    public void playTsunamiSound()
    {
        // Riporta esplicitamente il player all'inizio: in questo modo
        // anche due tsunami ravvicinati fanno partire entrambi il suono.
        tsunamiPlayer.stop();
        tsunamiPlayer.seek(Duration.ZERO);
        tsunamiPlayer.setVolume(1.0);
        tsunamiPlayer.play();
    }

    // Interrompe il suono dello tsunami e riporta il riproduttore all'inizio.
    public void stopTsunamiSound()
    {
        tsunamiPlayer.stop();
        tsunamiPlayer.seek(Duration.ZERO);
    }

    // Riproduce il boato nucleare interrompendo l'eventuale suono dell'impatto.
    public void playNuclearExplosionSound()
    {
        // Se la causa è un missile, il boato nucleare deve dominare
        // l'eventuale coda del normale suono di impatto.
        clips.stop(missileGridImpactSound);
        clips.stop(blackoutSound);
        clips.restart(nuclearExplosionSound);
    }

    // Abbassa temporaneamente il volume degli eventi prolungati durante un'esplosione nucleare.
    public void duckLongEventSoundsForNuclearExplosion()
    {
        // MediaPlayer applica il volume anche alla riproduzione già in corso.
        tsunamiPlayer.setVolume(0.24);
        firePlayer.setVolume(0.24);
        fireCracklePlayer.setVolume(0.14);
    }

    // Ripristina il volume degli effetti prolungati dopo l'esplosione nucleare.
    public void restoreLongEventSoundsAfterNuclearExplosion()
    {
        tsunamiPlayer.setVolume(1.0);
        firePlayer.setVolume(1.0);
        fireCracklePlayer.setVolume(0.55);
    }

    // Riproduce il suono del boom economico.
    public void playEconomicBoomSound()
    {
        clips.play(economicBoomSound);
    }

    // Riproduce il suono dell'attacco hacker.
    public void playHackerAttackSound()
    {
        clips.play(hackerAttackSound);
    }

    // Riproduce il suono della crisi energetica.
    public void playEnergyCrisisSound()
    {
        clips.play(energyCrisisSound);
    }

    // Riproduce un breve campanello quando arriva una nuova lettera.
    public void playMailNotificationSound()
    {
        clips.play(mailNotificationSound);
    }

    // La pergamena si srotola in un secondo, insieme all'apertura dell'invito.
    public void playParchmentSound()
    {
        clips.play(parchmentSound, 0.70);
    }

    // Accompagna la casella mentre si richiude nell'angolo.
    public void playMailDockSound()
    {
        clips.play(mailDockSound);
    }

    // Simula lo scatto di una fotocamera quando il salvataggio termina correttamente.
    public void playSaveGameSound()
    {
        clips.play(saveGameSound);
    }

    // Accompagna il ritorno alla partita in corso dal menu.
    public void playResumeGameSound()
    {
        clips.play(resumeGameSound);
    }

    // Segnala il clic per caricare la partita salvata.
    public void playLoadGameSound()
    {
        clips.play(loadGameSound);
    }

    public void playHomeSound()
    {
        clips.play(homeSound, 0.60);
    }

    public void playRestartSound()
    {
        clips.play(restartSound, 0.72);
    }

    public void playNewGameSound()
    {
        clips.play(newGameSound, 0.55);
    }

    public void playAchievementsMenuSound()
    {
        clips.play(achievementsMenuSound, 0.55);
    }

    // L'orologio del cielo continua anche mentre la musica del mare ha la precedenza.
    public void startSea() { startSea(false); }

    public void startSea(boolean encounter)
    {
        if (atSea)
        {
            seaTheme.stop();
            monsterTheme.stop();
        }
        setSnowIntensity(0);
        setRainIntensity(0);
        clips.stop(thunder);
        atSea = true;
        setFireBrigade(0, false);
        silenceAmbience();
        if (encounter) monsterTheme.play();
        else seaTheme.play();
    }

    public void stopSea()
    {
        atSea = false;
        seaTheme.stop();
        monsterTheme.stop();
        clips.stop(seaBreach);
        clips.stop(seaPlunge);
        // La traccia corretta riparte dal prossimo aggiornamento dell'orologio.
    }

    public void playSeaBreach()
    {
        clips.play(seaBreach, 0.64);
    }

    public void playSeaPlunge(boolean acrobatic)
    {
        clips.play(seaPlunge, acrobatic ? 0.62 : 0.48);
    }

    // I campanelli sfumano con i fiocchi mentre il sottofondo della giornata si attenua.
    public void setSnowIntensity(double intensity)
    {
        if (snowIntensity == intensity)
        {
            return;
        }
        changeVolume(snowBells, intensity * 0.33);
        if (intensity == 0)
        {
            snowBells.stop();
        }
        else if (snowIntensity == 0)
        {
            snowBells.play();
        }
        snowIntensity = intensity;
    }

    // Il tuono arriva dal lato della scarica. Le scariche lontane sono più basse e più deboli.
    public void playThunder(double strength, double balance)
    {
        if (!atSea && !eventAudible() && !clips.isPlaying(thunder))
        {
            clips.play(thunder, 0.68 * strength, balance, 0.86 + 0.20 * strength, 0, 0);
        }
    }

    // La pioggia segue le gocce sullo schermo e sfuma prima che si asciughino le strade.
    public void setRainIntensity(double intensity)
    {
        if (rainIntensity == intensity)
        {
            return;
        }
        changeVolume(rainPlayer, intensity * 0.26);
        if (intensity == 0)
        {
            clips.stop(thunder);
            clips.stop(wetTires);
            rainPlayer.stop();
        }
        else if (rainIntensity == 0)
        {
            rainPlayer.play();
        }
        rainIntensity = intensity;
    }

    // Un passaggio discreto, solo con pioggia e senza coprire altri effetti.
    public void playWetTires(double balance)
    {
        if (!atSea && rainIntensity > 0.5 && !eventAudible() && !clips.isPlaying(wetTires))
        {
            clips.play(wetTires, 0.22 * rainIntensity, balance, 1, 0, 0);
        }
    }

    public void setCityPopulation(int population)
    {
        daytime.setPopulation(population);
    }

    // Controlla gli effetti effettivamente in riproduzione, anche se il tick è già cambiato.
    private boolean eventAudible()
    {
        return fireSiren.getVolume() > 0 || fireHose.getVolume() > 0
                || firePlayer.getStatus() == MediaPlayer.Status.PLAYING
                || fireCracklePlayer.getStatus() == MediaPlayer.Status.PLAYING
                || tsunamiPlayer.getStatus() == MediaPlayer.Status.PLAYING
                || clips.isPlaying(earthquakeSound) || clips.isPlaying(nuclearExplosionSound)
                || clips.isPlaying(missileSound) || clips.isPlaying(missileGridImpactSound)
                || clips.isPlaying(missileShieldImpactSound) || clips.isPlaying(energyCrisisSound)
                || clips.isPlaying(economicBoomSound) || clips.isPlaying(hackerAttackSound)
                || clips.isPlaying(blackoutSound) || clips.isPlaying(ufoPowerdownSound) || clips.isPlaying(ufoHowlSound)
                || clips.isPlaying(insuranceRebuildSound) || clips.isPlaying(gridExpansionSound)
                || clips.isPlaying(achievementSound) || clips.isPlaying(mailNotificationSound)
                || clips.isPlaying(parchmentSound) || clips.isPlaying(saveGameSound);
    }

    // Un dettaglio alla volta. Il fondo si abbassa per lasciarlo distinguere.
    private double updateDaytime(double seconds, double period)
    {
        // Il volume cala già con la pioggia. Evita un secondo abbassamento improvviso.
        if (rainIntensity > 0)
        {
            stopDayCue();
            return daytime.backgroundGain(seconds);
        }
        if (snowIntensity > 0 || eventAudible())
        {
            stopDayCue();
            daytime.pause(seconds);
        }
        if (currentCue != null && !clips.isPlaying(currentCue))
        {
            currentCue = null;
        }
        if (currentCue == null)
        {
            Cue cue = daytime.nextCue(seconds, period);
            if (cue != null)
            {
                currentCue = dayClips.get(cue);
                clips.play(currentCue, cue.volume);
            }
        }
        double gain = daytime.backgroundGain(seconds);
        return currentCue == null ? gain : gain * 0.48;
    }

    private void stopDayCue()
    {
        if (currentCue != null)
        {
            clips.stop(currentCue);
            currentCue = null;
        }
    }

    // Usa il tempo del paesaggio. Al massimo un riproduttore ambientale alla volta.
    public void updateAmbience(double seconds, double period)
    {
        if (atSea)
        {
            lastSeaTime = seconds;
            return;
        }

        Ambience selected = null;
        double gain = 0;
        for (Ambience phase : Ambience.values())
        {
            double phaseGain = phase.gain(seconds, period);
            if (phaseGain > 0)
            {
                selected = phase;
                gain = phaseGain;
                break;
            }
        }

        // Ferma prima la vecchia traccia, anche se il timer ha saltato un fotogramma.
        MediaPlayer player = ambience.get(selected);
        if (selected == Ambience.DAY)
        {
            player = dayPlayers.get(daytime.select(seconds, period));
        }
        boolean changed = selected != activeAmbience || player != ambience.get(selected);
        if (changed)
        {
            silenceAmbience();
            activeAmbience = selected;
            if (selected == Ambience.DAY)
            {
                ambience.put(Ambience.DAY, player);
            }
        }
        if (selected != null)
        {
            if (selected == Ambience.DAY)
            {
                gain *= updateDaytime(seconds, period);
            }
            double intro = Math.max(0, Math.min(1, (seconds - lastSeaTime) / 0.8));
            double volume = intro * selected.volume * gain * (1 - 0.8 * Math.max(snowIntensity, rainIntensity));
            changeVolume(player, volume);
            // play() è asincrono: richiedilo una sola volta per cambio di fase.
            if (changed)
            {
                player.play();
            }
        }
    }

    private void silenceAmbience()
    {
        stopDayCue();
        if (activeAmbience != null)
        {
            MediaPlayer player = ambience.get(activeAmbience);
            player.setVolume(0);
            player.stop();
        }
        activeAmbience = null;
    }

    public void stopAmbience()
    {
        setFireBrigade(0, false);
        setSnowIntensity(0);
        setRainIntensity(0);
        clips.stop(thunder);
        lastSeaTime = 0;
        daytime.reset();
        silenceAmbience();
    }

    public void disposeAmbience()
    {
        clips.stop(thunder);
        firePlayer.dispose();
        fireCracklePlayer.dispose();
        tsunamiPlayer.dispose();
        fireSiren.dispose();
        fireHose.dispose();
        rainPlayer.dispose();
        snowBells.dispose();
        seaTheme.dispose();
        monsterTheme.dispose();
        stopDayCue();
        ambience.remove(Ambience.DAY);
        dayPlayers.values().forEach(MediaPlayer::dispose);
        ambience.values().forEach(MediaPlayer::dispose);
        clips.close();
    }

    // Interrompe gli effetti sonori della partita.
    public void stopGameplaySounds()
    {
        clips.stop(achievementSound);
        clips.stop(tickAdvanceSound);
        clips.stop(blackoutSound);
        stopUfoEncounterSounds();
        clips.stop(insuranceRebuildSound);
        clips.stop(demolitionSound);
        clips.stop(placementSound);
        clips.stop(gridExpansionSound);
        clips.stop(missileSound);
        stopFireSound();
        clips.stop(missileGridImpactSound);
        clips.stop(missileShieldImpactSound);
        tsunamiPlayer.stop();
        clips.stop(nuclearExplosionSound);
        clips.stop(economicBoomSound);
        clips.stop(hackerAttackSound);
        clips.stop(energyCrisisSound);
        clips.stop(mailNotificationSound);
        clips.stop(parchmentSound);
        clips.stop(mailDockSound);
        clips.stop(saveGameSound);
        clips.stop(resumeGameSound);
        clips.stop(loadGameSound);
        stopEarthquakeSound();
    }

    // Riavvia il suono del terremoto.
    public void playEarthquakeSound()
    {
        clips.restart(earthquakeSound);
    }

    // Interrompe il suono del terremoto.
    public void stopEarthquakeSound()
    {
        clips.stop(earthquakeSound);
    }

    // Accompagna la comparsa della schermata di sconfitta.
    public void playDefeatSound()
    {
        clips.play(defeatSound);
    }

    // Ferma la coda del suono se il giocatore esce o ricomincia subito.
    public void stopDefeatSound()
    {
        clips.stop(defeatSound);
    }

    // Controlla che l'indirizzo della risorsa audio sia valido.
    public void urlChecker(URL url)
    {
        if (url == null)
        {
            throw new IllegalStateException("source not found");
        }
    }
}
