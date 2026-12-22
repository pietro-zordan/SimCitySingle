package progress;

import model.Achievement;
import model.AchievementManager;

import java.util.Set;

/* Rappresenta gli achievement sbloccati indipendentemente
   dal salvataggio della singola partita. */
public class AchievementProgress
{
    private Set<Achievement> unlockedAchievements;

    // Memorizza gli obiettivi sbloccati da conservare nel salvataggio.
    public AchievementProgress(Set<Achievement> unlockedAchievements)
    {
        this.unlockedAchievements = unlockedAchievements;
    }

    // Crea i dati da salvare a partire dal gestore degli obiettivi.
    public static AchievementProgress fromManager(AchievementManager achievementManager)
    {
        if (achievementManager == null)
        {
            throw new IllegalArgumentException("Achievement manager cannot be null");
        }

        return new AchievementProgress(achievementManager.getUnlockedAchievements());
    }

    // Ricrea il gestore usando gli obiettivi memorizzati.
    public AchievementManager restoreManager()
    {
        return new AchievementManager(unlockedAchievements);
    }
}
