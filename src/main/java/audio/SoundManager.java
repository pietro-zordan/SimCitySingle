package audio;

import java.net.URL;
import java.util.EnumMap;
import java.util.Random;
import audio.DaytimeSounds.Cue;
import audio.DaytimeSounds.Setting;

public class SoundManager
{

    private final ClipPlayback clips = new ClipPlayback();
    private final AudioTrack homeSound;
    private final AudioTrack restartSound;
    private final AudioTrack newGameSound;
    private final AudioTrack achievementsMenuSound;
    private final EnumMap<Ambience, AudioTrack> ambience = new EnumMap<>(Ambience.class);
    private final DaytimeSounds daytime = new DaytimeSounds(new Random());
    private final EnumMap<Setting, AudioTrack> dayPlayers = new EnumMap<>(Setting.class);
    private final EnumMap<Cue, AudioTrack> dayClips = new EnumMap<>(Cue.class);
    private AudioTrack currentCue;
    private final AudioTrack snowBells;
    private double snowIntensity;
    private final AudioTrack thunder;
    private final AudioTrack wetTires;
    private final AudioTrack cough;
    private double nextCough = Double.NaN;
    private final AudioTrack rainPlayer;
    private double rainIntensity;
    private final AudioTrack seaTheme;
    private final AudioTrack monsterTheme;
    public enum Vessel { CARGO, SAIL, SPEEDBOAT, YACHT }
    private final EnumMap<Vessel, AudioTrack> bites = new EnumMap<>(Vessel.class);
    private final AudioTrack kickoff, fullTime, shieldCharge, linerHorn, cargoPaid;
    private final AudioTrack stadiumWave;
    private final AudioTrack fireworks;
    private final AudioTrack seaBubbles;
    private final AudioTrack seaBreach;
    private final AudioTrack seaPlunge;
    private boolean atSea;
    private Ambience activeAmbience;
    private double lastSeaTime;
    private final AudioTrack achievementSound;
    private final AudioTrack tickAdvanceSound;
    private final AudioTrack blackoutSound;
    private final AudioTrack ufoPowerdownSound;
    private final AudioTrack ufoHowlSound;
    private final AudioTrack workTruck, buildingLanding;
    private final AudioTrack demolitionSound;
    private final AudioTrack placementSound;
    private final AudioTrack gridExpansionSound;
    private final AudioTrack missileSound;
    private final AudioTrack newsRotor;
    private final AudioTrack policeSiren;
    private final AudioTrack fireSiren;
    private final AudioTrack fireHose;
    private final AudioTrack firePlayer;
    private final AudioTrack fireCracklePlayer;
    private final AudioTrack missileGridImpactSound;
    private final AudioTrack missileShieldImpactSound;
    private final AudioTrack tsunamiPlayer;
    private final AudioTrack nuclearExplosionSound;
    private final AudioTrack economicBoomSound;
    private final AudioTrack hackerAttackSound;
    private final AudioTrack energyCrisisSound;
    private final AudioTrack mailNotificationSound;
    private final AudioTrack parchmentSound;
    private final AudioTrack mailDockSound;
    private final AudioTrack saveGameSound;
    private final AudioTrack resumeGameSound;
    private final AudioTrack loadGameSound;
    private final AudioTrack earthquakeSound;
    private final AudioTrack defeatSound;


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
        cough = loadClip("smog_cough.wav");
        rainPlayer = loadLoop("city_rain.wav");
        snowBells = loadClip("snow_bells.wav");
        seaTheme = loadClip("sea_theme.wav");
        seaTheme.setLooping(true);
        seaTheme.setVolume(0.35);
        monsterTheme = loadClip("sea_monster.wav");
        monsterTheme.setVolume(0.45);
        bites.put(Vessel.CARGO, loadClip("bite_cargo.wav"));
        bites.put(Vessel.SAIL, loadClip("bite_sail.wav"));
        bites.put(Vessel.SPEEDBOAT, loadClip("bite_speed.wav"));
        bites.put(Vessel.YACHT, loadClip("bite_yacht.wav"));
        kickoff = loadClip("kickoff.wav");
        fullTime = loadClip("full_time.wav");
        shieldCharge = loadClip("shield_charge.wav");
        linerHorn = loadClip("liner_horn.wav");
        cargoPaid = loadClip("cargo_paid.wav");
        stadiumWave = loadClip("stadium_wave.wav");
        fireworks = loadClip("victory.wav");
        seaBubbles = loadClip("sea_bubbles.wav");
        seaBreach = loadClip("sea_breach.wav");
        seaPlunge = loadClip("sea_plunge.wav");
        achievementSound = loadClip("achievement.wav");
        achievementSound.setVolume(0.25);
        tickAdvanceSound = loadClip("tick_advance.wav");
        blackoutSound = loadClip("blackout.wav");
        ufoPowerdownSound = loadClip("ufo_powerdown.wav");
        ufoHowlSound = loadClip("ufo_howl.wav");
        workTruck = loadClip("site_truck.wav");
        buildingLanding = loadClip("site_land.wav");
        demolitionSound = loadClip("demolition.wav");
        placementSound = loadClip("placement.wav");
        gridExpansionSound = loadClip("grid_expansion.wav");
        missileSound = loadClip("missile_flyby.wav");
        missileGridImpactSound = loadClip("missile_grid_impact.wav");
        missileShieldImpactSound = loadClip("missile_shield_impact.wav");
        tsunamiPlayer = loadClip("tsunami_wave.wav");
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
        newsRotor = clips.rotor();
        policeSiren = loadClip("police_siren.wav");
        policeSiren.setLooping(true);
        fireSiren = loadLoop("fire_siren.wav");
        fireHose = loadLoop("fire_hose.wav");
        firePlayer = loadClip("fire_roar.wav");
        fireCracklePlayer = loadClip("fire.wav");
        firePlayer.setLooping(true);
        fireCracklePlayer.setLooping(true);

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
        clips.start();
    }

    private AudioTrack loadClip(String fileName)
    {
        URL url = getClass().getResource("/music-effects/" + fileName);
        if (url == null) throw new IllegalStateException("Sound not found: " + fileName);
        return clips.load(url);
    }

    private AudioTrack loadLoop(String file)
    {
        AudioTrack player = loadClip(file);
        player.setLooping(true);
        player.setVolume(0);
        return player;
    }

    // Riproduce il suono dello sblocco di un obiettivo.
    public void playAchievementSound()
    {
        achievementSound.play();
    }

    // Riproduce il suono dell'avanzamento del tick senza sovrapporne copie.
    public void playTickAdvanceSound()
    {
        tickAdvanceSound.restart();
    }

    // Riavvia il suono del blackout.
    public void playBlackoutSound()
    {
        blackoutSound.restart();
    }

    /** Accompagna il graduale spegnimento della schermata dell'avvistamento. */
    public void playUfoPowerdownSound()
    {
        ufoPowerdownSound.restart();
    }

    /** Avvia l'ululato dell'UFO insieme al suo movimento sulla griglia. */
    public void playUfoHowlSound()
    {
        ufoHowlSound.restart();
    }

    /** Interrompe i due suoni se la partita termina durante la scena. */
    public void stopUfoEncounterSounds()
    {
        ufoPowerdownSound.stop();
        ufoHowlSound.stop();
    }

    // Il mixer mantiene una sola voce per tipo, anche se le gru lavorano insieme.
    private boolean siteAudible()
    {
        return !atSea && !tsunamiPlayer.isPlaying() && !nuclearExplosionSound.isPlaying()
                && !earthquakeSound.isPlaying() && !missileSound.isPlaying();
    }

    public void playWorkTruck(double balance)
    {
        if (siteAudible()) workTruck.play(0.38, balance, 1);
    }

    public void playBuildingLanding(double balance)
    {
        if (siteAudible()) buildingLanding.play(0.55, balance, 1);
    }

    private void stopSite()
    {
        workTruck.stop();
        buildingLanding.stop();
    }

    // Riproduce il suono della demolizione.
    public void playDemolitionSound()
    {
        demolitionSound.play();
    }

    // Riproduce il suono del piazzamento.
    public void playPlacementSound()
    {
        placementSound.play();
    }

    // Riproduce il suono dell'espansione senza sovrapporlo a quello del piazzamento.
    public void playGridExpansionSound()
    {
        // Evita che il normale suono di piazzamento si sovrapponga
        // al cue speciale dell'espansione.
        placementSound.stop();
        gridExpansionSound.play();
    }

    // Riproduce il suono del missile in volo.
    public void playMissileSound()
    {
        policeSiren.stop();
        missileSound.play();
    }

    // Una sola traccia per l'intero inseguimento, interrotta appena la volante scompare.
    public void setPoliceChase(double intensity, double balance)
    {
        if (intensity <= 0 || atSea || fireSiren.getVolume() > 0 || fireHose.getVolume() > 0
                || firePlayer.isPlaying() || nuclearExplosionSound.isPlaying() || missileSound.isPlaying())
        {
            if (policeSiren.isPlaying()) policeSiren.stop();
            return;
        }
        changeVolume(policeSiren, intensity);
        if (!policeSiren.isPlaying()) policeSiren.play(0.19, balance, 1);
    }

    public void setNewsRotor(double proximity)
    {
        setLoopVolume(newsRotor, 0.19 * proximity);
    }

    // La sirena sfuma all'arrivo. L'acqua segue i getti disegnati sulla griglia.
    public void setFireBrigade(double siren, boolean water)
    {
        if ((siren > 0 || water) && (atSea || nuclearExplosionSound.isPlaying()))
        {
            siren = 0;
            water = false;
        }
        if (siren > 0 || water) policeSiren.stop();
        setLoopVolume(fireSiren, 0.21 * siren);
        setLoopVolume(fireHose, water ? 0.32 : 0);
    }

    // Aggiorna il volume senza riavviare la traccia a ogni fotogramma.
    private void setLoopVolume(AudioTrack player, double volume)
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

    private static void changeVolume(AudioTrack player, double volume)
    {
        double rounded = quantizeVolume(volume);
        if (player.getVolume() != rounded) player.setVolume(rounded);
    }

    // Avvia i due effetti sonori dell'incendio.
    public void playFireSound()
    {
        policeSiren.stop();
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
        missileGridImpactSound.play();
    }

    // Riproduce il suono dell'impatto contro lo scudo.
    public void playMissileShieldImpactSound()
    {
        missileShieldImpactSound.play();
    }

    // Avvia il suono dello tsunami dall'inizio.
    public void playTsunamiSound()
    {
        stopSite();
        tsunamiPlayer.setVolume(1.0);
        tsunamiPlayer.restart();
    }

    // Interrompe il suono dello tsunami e riporta il riproduttore all'inizio.
    public void stopTsunamiSound()
    {
        tsunamiPlayer.stop();
    }

    public void quietBeforeBlast(int millis) { clips.quietFor(millis); }

    // Riproduce il boato nucleare interrompendo l'eventuale suono dell'impatto.
    public void playNuclearExplosionSound()
    {
        // Se la causa è un missile, il boato nucleare deve dominare
        // l'eventuale coda del normale suono di impatto.
        missileGridImpactSound.stop();
        blackoutSound.stop();
        nuclearExplosionSound.restart();
    }

    // Abbassa temporaneamente il volume degli eventi prolungati durante un'esplosione nucleare.
    public void duckLongEventSoundsForNuclearExplosion()
    {
        policeSiren.stop();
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
        economicBoomSound.play();
    }

    // Riproduce il suono dell'attacco hacker.
    public void playHackerAttackSound()
    {
        hackerAttackSound.play();
    }

    // Riproduce il suono della crisi energetica.
    public void playEnergyCrisisSound()
    {
        energyCrisisSound.play();
    }

    // Riproduce un breve campanello quando arriva una nuova lettera.
    public void playMailNotificationSound()
    {
        mailNotificationSound.play();
    }

    // La pergamena si srotola in un secondo, insieme all'apertura dell'invito.
    public void playParchmentSound()
    {
        parchmentSound.play(0.70);
    }

    // Accompagna la casella mentre si richiude nell'angolo.
    public void playMailDockSound()
    {
        mailDockSound.play();
    }

    // Simula lo scatto di una fotocamera quando il salvataggio termina correttamente.
    public void playSaveGameSound()
    {
        saveGameSound.play();
    }

    // Accompagna il ritorno alla partita in corso dal menu.
    public void playResumeGameSound()
    {
        resumeGameSound.play();
    }

    // Segnala il clic per caricare la partita salvata.
    public void playLoadGameSound()
    {
        loadGameSound.play();
    }

    public void playHomeSound()
    {
        homeSound.play(0.60);
    }

    public void playRestartSound()
    {
        restartSound.play(0.72);
    }

    public void playNewGameSound()
    {
        newGameSound.play(0.55);
    }

    public void playAchievementsMenuSound()
    {
        achievementsMenuSound.play(0.55);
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
        stopStadiumWave();
        linerHorn.stop();
        cargoPaid.stop();
        fireworks.stop();
        // Il meteo della città continua anche durante l'incontro.
        policeSiren.stop();
        stopSite();
        updateSmog(0, 0);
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
        seaBreach.stop();
        seaPlunge.stop();
        for (AudioTrack bite : bites.values()) bite.stop();
        // La traccia corretta riparte dal prossimo aggiornamento dell'orologio.
    }

    public void playStadiumWave(double pitch)
    {
        if (siteAudible()) stadiumWave.play(0.43, 0, pitch);
    }

    public void stopStadiumWave()
    {
        stadiumWave.stop();
        kickoff.stop();
        fullTime.stop();
    }

    public void playKickoff() { if (siteAudible()) kickoff.play(0.37); }
    public void playFullTime() { if (siteAudible()) fullTime.play(0.37); }
    public void playCruiseHorn() { if (!atSea) linerHorn.play(0.51); }
    public void playCargoPaid() { cargoPaid.play(0.56); }
    public void playShieldCharge()
    {
        shieldCharge.stop();
        shieldCharge.play(0.58);
    }

    public void playBite(Vessel vessel, double balance)
    {
        bites.get(vessel).play(0.69, balance, 1);
    }

    public void playFirework(double pan, double speed)
    {
        if (!siteAudible()) return;
        fireworks.stop();
        fireworks.play(0.55, pan, speed);
    }

    public void stopFireworks() { fireworks.stop(); }

    public void playSeaBubbles(double balance)
    {
        seaBubbles.play(0.68, balance, 1);
    }

    public void stopSeaBubbles() { seaBubbles.stop(); }

    public void playSeaBreach()
    {
        seaBreach.play(0.64);
    }

    public void playSeaPlunge(boolean acrobatic)
    {
        seaPlunge.play(acrobatic ? 0.62 : 0.48);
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
        if (!eventAudible() && !thunder.isPlaying())
        {
            thunder.play(0.68 * strength, balance, 0.86 + 0.20 * strength);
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
            thunder.stop();
            wetTires.stop();
            rainPlayer.stop();
        }
        else if (rainIntensity == 0)
        {
            rainPlayer.play();
        }
        rainIntensity = intensity;
    }

    // Usa il tempo del paesaggio e lascia spazio alle sirene e agli altri suoni della città.
    public void updateSmog(double time, double intensity)
    {
        if (atSea || intensity <= 0)
        {
            if (cough.isPlaying()) cough.stop();
            nextCough = Double.NaN;
            return;
        }
        var random = java.util.concurrent.ThreadLocalRandom.current();
        if (Double.isNaN(nextCough)) nextCough = time + random.nextDouble(3, 7);
        if (time < nextCough || eventAudible() || cough.isPlaying()
                || (currentCue != null && currentCue.isPlaying())) return;
        cough.play(0.13 + 0.13 * intensity, random.nextDouble(-0.65, 0.65), random.nextDouble(0.90, 1.08));
        nextCough = time + random.nextDouble(18, 32) - intensity * 8;
    }

    // Un passaggio discreto, solo con pioggia e senza coprire altri effetti.
    public void playWetTires(double balance)
    {
        if (!atSea && rainIntensity > 0.5 && !eventAudible() && !wetTires.isPlaying())
        {
            wetTires.play(0.22 * rainIntensity, balance, 1);
        }
    }

    public void setCityPopulation(int population)
    {
        daytime.setPopulation(population);
    }

    // Controlla gli effetti effettivamente in riproduzione, anche se il tick è già cambiato.
    private boolean eventAudible()
    {
        return policeSiren.isPlaying() || fireSiren.getVolume() > 0 || fireHose.getVolume() > 0
                || firePlayer.isPlaying()
                || fireCracklePlayer.isPlaying()
                || tsunamiPlayer.isPlaying()
                || earthquakeSound.isPlaying() || nuclearExplosionSound.isPlaying()
                || missileSound.isPlaying() || missileGridImpactSound.isPlaying()
                || missileShieldImpactSound.isPlaying() || energyCrisisSound.isPlaying()
                || economicBoomSound.isPlaying() || hackerAttackSound.isPlaying()
                || blackoutSound.isPlaying() || ufoPowerdownSound.isPlaying() || ufoHowlSound.isPlaying()
                || workTruck.isPlaying() || buildingLanding.isPlaying()
                || gridExpansionSound.isPlaying()
                || achievementSound.isPlaying() || mailNotificationSound.isPlaying()
                || parchmentSound.isPlaying() || saveGameSound.isPlaying();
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
        if (currentCue != null && !currentCue.isPlaying())
        {
            currentCue = null;
        }
        if (currentCue == null)
        {
            Cue cue = daytime.nextCue(seconds, period);
            if (cue != null)
            {
                currentCue = dayClips.get(cue);
                currentCue.play(cue.volume);
            }
        }
        double gain = daytime.backgroundGain(seconds);
        return currentCue == null ? gain : gain * 0.48;
    }

    private void stopDayCue()
    {
        if (currentCue != null)
        {
            currentCue.stop();
            currentCue = null;
        }
    }

    // Usa il tempo del paesaggio. Al massimo un riproduttore ambientale alla volta.
    public void updateAmbience(double seconds, double period)
    {
        updateAmbience(seconds, period, seconds);
    }

    public void updateAmbience(double seconds, double period, double skyTime)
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
            double phaseGain = phase.gain(skyTime, period);
            if (phaseGain > 0)
            {
                selected = phase;
                gain = phaseGain;
                break;
            }
        }

        // Ferma prima la vecchia traccia, anche se il timer ha saltato un fotogramma.
        AudioTrack player = ambience.get(selected);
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
            AudioTrack player = ambience.get(activeAmbience);
            player.setVolume(0);
            player.stop();
        }
        activeAmbience = null;
    }

    public void stopAmbience()
    {
        stopStadiumWave();
        linerHorn.stop();
        cargoPaid.stop();
        fireworks.stop();
        policeSiren.stop();
        setFireBrigade(0, false);
        setSnowIntensity(0);
        setRainIntensity(0);
        thunder.stop();
        updateSmog(0, 0);
        lastSeaTime = 0;
        daytime.reset();
        silenceAmbience();
    }

    // Riapre solo l'uscita audio. Musica ed effetti mantengono la loro posizione.
    public void reconnectAudio()
    {
        clips.reconnect();
    }

    public void disposeAmbience()
    {
        clips.close();
    }

    // Interrompe gli effetti sonori della partita.
    public void stopGameplaySounds()
    {
        setNewsRotor(0);
        policeSiren.stop();
        stopStadiumWave();
        linerHorn.stop();
        cargoPaid.stop();
        fireworks.stop();
        shieldCharge.stop();
        stopSeaBubbles();
        if (atSea) stopSea();
        achievementSound.stop();
        tickAdvanceSound.stop();
        blackoutSound.stop();
        stopUfoEncounterSounds();
        stopSite();
        demolitionSound.stop();
        placementSound.stop();
        gridExpansionSound.stop();
        missileSound.stop();
        stopFireSound();
        missileGridImpactSound.stop();
        missileShieldImpactSound.stop();
        tsunamiPlayer.stop();
        nuclearExplosionSound.stop();
        economicBoomSound.stop();
        hackerAttackSound.stop();
        energyCrisisSound.stop();
        mailNotificationSound.stop();
        parchmentSound.stop();
        mailDockSound.stop();
        saveGameSound.stop();
        resumeGameSound.stop();
        loadGameSound.stop();
        stopEarthquakeSound();
    }

    // Riavvia il suono del terremoto.
    public void playEarthquakeSound()
    {
        earthquakeSound.restart();
    }

    // Interrompe il suono del terremoto.
    public void stopEarthquakeSound()
    {
        earthquakeSound.stop();
    }

    // Accompagna la comparsa della schermata di sconfitta.
    public void playDefeatSound()
    {
        defeatSound.play();
    }

    // Ferma la coda del suono se il giocatore esce o ricomincia subito.
    public void stopDefeatSound()
    {
        defeatSound.stop();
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
