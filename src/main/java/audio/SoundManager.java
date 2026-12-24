package audio;

import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;
import java.net.URL;
import java.util.EnumMap;

public class SoundManager
{

    private final AudioClip homeSound;
    private final AudioClip restartSound;
    private final AudioClip newGameSound;
    private final AudioClip achievementsMenuSound;
    private final EnumMap<Ambience, MediaPlayer> ambience = new EnumMap<>(Ambience.class);
    private final MediaPlayer snowBells;
    private double snowIntensity;
    private final MediaPlayer seaTheme;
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
            MediaPlayer player = loadPlayer(phase.file);
            player.setCycleCount(MediaPlayer.INDEFINITE);
            player.setVolume(0);
            ambience.put(phase, player);
        }
        snowBells = loadPlayer("snow_bells.wav");
        seaTheme = loadPlayer("sea_theme.wav");
        seaTheme.setCycleCount(MediaPlayer.INDEFINITE);
        seaTheme.setVolume(0.35);
        seaBreach = loadClip("sea_breach.wav");
        seaPlunge = loadClip("sea_plunge.wav");
        achievementSound = loadClip("achievement.wav");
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

    // Riproduce il suono dello sblocco di un obiettivo.
    public void playAchievementSound()
    {
        achievementSound.stop();
        achievementSound.play(0.25);
    }

    // Riproduce il suono dell'avanzamento del tick senza sovrapporne copie.
    public void playTickAdvanceSound()
    {
        // Durante i clic rapidi lasciamo finire il suono senza bloccare JavaFX con stop().
        if (!tickAdvanceSound.isPlaying())
        {
            tickAdvanceSound.play();
        }
    }

    // Riavvia il suono del blackout.
    public void playBlackoutSound()
    {
        blackoutSound.stop();
        blackoutSound.play();
    }

    /** Accompagna il graduale spegnimento della schermata dell'avvistamento. */
    public void playUfoPowerdownSound()
    {
        ufoPowerdownSound.stop();
        ufoPowerdownSound.play();
    }

    /** Avvia l'ululato dell'UFO insieme al suo movimento sulla griglia. */
    public void playUfoHowlSound()
    {
        ufoHowlSound.stop();
        ufoHowlSound.play();
    }

    /** Interrompe i due suoni se la partita termina durante la scena. */
    public void stopUfoEncounterSounds()
    {
        ufoPowerdownSound.stop();
        ufoHowlSound.stop();
    }

    // Riproduce il suono della ricostruzione assicurativa.
    public void playInsuranceRebuildSound()
    {
        insuranceRebuildSound.stop();
        insuranceRebuildSound.play();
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
        gridExpansionSound.stop();
        gridExpansionSound.play();
    }

    // Riproduce il suono del missile in volo.
    public void playMissileSound()
    {
        missileSound.play();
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
        missileGridImpactSound.stop();
        blackoutSound.stop();
        nuclearExplosionSound.stop();
        nuclearExplosionSound.play();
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
        mailNotificationSound.stop();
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
        mailDockSound.stop();
        mailDockSound.play();
    }

    // Simula lo scatto di una fotocamera quando il salvataggio termina correttamente.
    public void playSaveGameSound()
    {
        saveGameSound.stop();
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
    public void startSea()
    {
        setSnowIntensity(0);
        atSea = true;
        silenceAmbience();
        seaTheme.play();
    }

    public void stopSea()
    {
        atSea = false;
        seaTheme.stop();
        seaBreach.stop();
        seaPlunge.stop();
        // La traccia corretta riparte dal prossimo aggiornamento dell'orologio.
    }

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
        snowBells.setVolume(intensity * 0.33);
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
        boolean changed = selected != activeAmbience;
        if (changed)
        {
            silenceAmbience();
            activeAmbience = selected;
        }
        if (selected != null)
        {
            MediaPlayer player = ambience.get(selected);
            double intro = Math.max(0, Math.min(1, (seconds - lastSeaTime) / 0.8));
            double volume = intro * selected.volume * gain * (1 - 0.8 * snowIntensity);
            player.setVolume(volume);
            // play() è asincrono: richiedilo una sola volta per cambio di fase.
            if (changed)
            {
                player.play();
            }
        }
    }

    private void silenceAmbience()
    {
        for (MediaPlayer player : ambience.values())
        {
            player.setVolume(0);
            player.stop();
        }
        activeAmbience = null;
    }

    public void stopAmbience()
    {
        setSnowIntensity(0);
        lastSeaTime = 0;
        silenceAmbience();
    }

    public void disposeAmbience()
    {
        snowBells.dispose();
        seaTheme.dispose();
        ambience.values().forEach(MediaPlayer::dispose);
    }

    // Interrompe gli effetti sonori della partita.
    public void stopGameplaySounds()
    {
        achievementSound.stop();
        tickAdvanceSound.stop();
        blackoutSound.stop();
        stopUfoEncounterSounds();
        insuranceRebuildSound.stop();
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
        earthquakeSound.stop();
        earthquakeSound.play();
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
