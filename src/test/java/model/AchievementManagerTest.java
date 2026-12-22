package model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AchievementManagerTest
{
    // Verifica che uno stesso obiettivo venga sbloccato una sola volta.
    @Test
    void unlocksAchievementOnlyOnce()
    {
        AchievementManager manager = new AchievementManager();

        assertTrue(manager.unlock(Achievement.FIRST_NUCLEAR_PLANT));

        assertFalse(manager.unlock(Achievement.FIRST_NUCLEAR_PLANT));

        assertTrue(manager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT));
    }

    // Verifica il ripristino degli obiettivi precedentemente sbloccati.
    @Test
    void restoresUnlockedAchievements()
    {
        AchievementManager manager = new AchievementManager(Set.of(Achievement.FIRST_NUCLEAR_PLANT));

        assertTrue(manager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT));
    }

    // Verifica che il reset cancelli gli obiettivi.
    @Test
    void resetClearsAchievements()
    {
        AchievementManager manager = new AchievementManager();

        manager.unlock(Achievement.FIRST_NUCLEAR_PLANT);

        manager.reset();

        assertFalse(manager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT));
    }
}
