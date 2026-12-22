package model;

import Events.EventType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AchievementCheckerTest
{
    // Verifica che il piazzamento di una centrale nucleare sblocchi il relativo obiettivo.
    @Test
    void nuclearPlantPlacementUnlocksAchievement()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        checker.onConstructionPlaced(ConstructionType.NUCLEAR_PLANT);

        assertTrue(manager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT));
    }

    // Verifica che una costruzione diversa non sblocchi l'obiettivo della centrale nucleare.
    @Test
    void otherConstructionDoesNotUnlockNuclearAchievement()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        checker.onConstructionPlaced(ConstructionType.ROAD);

        assertFalse(manager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT));
    }

    // Verifica lo sblocco dell'obiettivo al raggiungimento di mille abitanti.
    @Test
    void thousandInhabitantsUnlocksAchievement()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        City city = mock(City.class);
        Grid grid = mock(Grid.class);
        Simulation simulation = mock(Simulation.class);

        when(city.getGlobalPopulation()).thenReturn(1000);

        checker.checkState(city, grid, simulation);

        assertTrue(manager.isUnlocked(Achievement.FIRST_1000_INHABITANTS));
    }

    // Verifica che l'obiettivo della popolazione rimanga bloccato sotto la soglia.
    @Test
    void populationBelowThresholdDoesNotUnlockAchievement()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        City city = mock(City.class);
        Grid grid = mock(Grid.class);
        Simulation simulation = mock(Simulation.class);

        when(city.getGlobalPopulation()).thenReturn(999);

        checker.checkState(city, grid, simulation);

        assertFalse(manager.isUnlocked(Achievement.FIRST_1000_INHABITANTS));
    }

    // Verifica lo sblocco dell'obiettivo Metropolis dopo l'espansione.
    @Test
    void expandedGridUnlocksMetropolis()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        checker.checkMetropolis(new Grid(30, 30));

        assertTrue(manager.isUnlocked(Achievement.METROPOLIS));
    }

    // Verifica che accettare l'invito alla loggia sblocchi l'obiettivo Illuminated.
    @Test
    void acceptingFreemasonryUnlocksIlluminated()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        checker.onFreemasonryChoice(FreemasonryChoice.ACCEPTED);

        assertTrue(manager.isUnlocked(Achievement.ILLUMINATED));
    }

    // Verifica che rifiutare l'invito non sblocchi Illuminated.
    @Test
    void decliningFreemasonryDoesNotUnlockIlluminated()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        checker.onFreemasonryChoice(FreemasonryChoice.DECLINED);

        assertFalse(manager.isUnlocked(Achievement.ILLUMINATED));
    }



    // Verifica lo sblocco dell'obiettivo Not Today dopo l'intercettazione di un missile.
    @Test
    void interceptedMissileUnlocksNotToday()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        City city = mock(City.class);
        Grid grid = mock(Grid.class);
        Simulation simulation = mock(Simulation.class);

        when(grid.getConstructions()).thenReturn(List.of());

        when(simulation.getActiveEventType()).thenReturn(EventType.MISSILE_ATTACK);

        when(simulation.isActiveMissileIntercepted()).thenReturn(true);

        checker.checkState(city, grid, simulation);

        assertTrue(manager.isUnlocked(Achievement.NOT_TODAY));
    }

    // Verifica lo sblocco di Power Through dopo una crisi energetica superata.
    @Test
    void survivingEnergyCrisisUnlocksPowerThrough()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        City city = mock(City.class);
        Grid grid = mock(Grid.class);
        Simulation simulation = mock(Simulation.class);

        Residential residential = new Residential();

        when(grid.getConstructions()).thenReturn(List.of(residential));

        when(simulation.getActiveEventType()).thenReturn(EventType.ENERGY_CRISIS, EventType.ENERGY_CRISIS, null);

        checker.checkState(city, grid, simulation);

        checker.checkState(city, grid, simulation);

        checker.checkState(city, grid, simulation);

        assertTrue(manager.isUnlocked(Achievement.POWER_THROUGH));
    }

    // Verifica che una residenza rimasta senza abitanti impedisca lo sblocco di Power Through.
    @Test
    void residentialReachingZeroDuringEnergyCrisisBlocksPowerThrough()
    {
        AchievementManager manager = new AchievementManager();

        AchievementChecker checker = new AchievementChecker(manager);

        City city = mock(City.class);
        Grid grid = mock(Grid.class);
        Simulation simulation = mock(Simulation.class);

        Residential residential = new Residential();

        when(grid.getConstructions()).thenReturn(List.of(residential));

        when(simulation.getActiveEventType()).thenReturn(EventType.ENERGY_CRISIS, null);

        checker.checkState(city, grid, simulation);

        residential.decreasePopulationBy(residential.getPopulation());

        checker.checkState(city, grid, simulation);

        assertFalse(manager.isUnlocked(Achievement.POWER_THROUGH));
    }


}
