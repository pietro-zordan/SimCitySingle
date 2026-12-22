package model;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public class AchievementManager {

    private final Set<Achievement> unlockedAchievements;
    private final Queue<Achievement> newlyUnlockedAchievements;

    // Inizializza gli insiemi degli obiettivi sbloccati e delle notifiche ancora da mostrare.
    public AchievementManager()
    {
        unlockedAchievements = new HashSet<>();

        //achievements appena sbloccati che la GUI deve ancora mostrare
        newlyUnlockedAchievements = new ArrayDeque<>();
    }

    /* Ricostruisce il manager partendo dagli achievement
       letti dal file di persistenza. */
    public AchievementManager(Set<Achievement> unlockedAchievements)
    {
        this();

        if (unlockedAchievements != null)
        {
            this.unlockedAchievements.addAll(unlockedAchievements);
        }
    }

    // Sblocca l'obiettivo indicato e lo accoda alle nuove notifiche se non era già sbloccato.
    public boolean unlock(Achievement achievement)
    {
        if (achievement == null)
        {
            throw new IllegalArgumentException("Achievement cannot be null");
        }

        boolean unlocked = unlockedAchievements.add(achievement);

        if (unlocked)
        {
            newlyUnlockedAchievements.add(achievement);
        }

        return unlocked;
    }

    //recupera achievement da mostrare
    public Achievement consumeNewlyUnlockedAchievement()
    {
        return newlyUnlockedAchievements.poll();
    }

    // Verifica se l'obiettivo è già stato sbloccato.
    public boolean isUnlocked(Achievement achievement)
    {
        return unlockedAchievements.contains(achievement);
    }

    // Restituisce una copia degli obiettivi sbloccati.
    public Set<Achievement> getUnlockedAchievements()
    {
        return new HashSet<>(unlockedAchievements);
    }

    // Azzera gli obiettivi sbloccati e le notifiche in attesa.
    public void reset()
    {
        unlockedAchievements.clear();
    }


}
