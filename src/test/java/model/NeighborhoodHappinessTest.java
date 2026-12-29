package model;

import Events.EconomicBoom;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import static org.junit.jupiter.api.Assertions.*;

class NeighborhoodHappinessTest
{
    private final Grid grid = new Grid(30, 30);
    private final PowerPlant plant = new PowerPlant();

    private void place(int row, int column, Construction building)
    {
        grid.getCell(row, column).placeConstruction(building);
        if (building.requiresPower()) building.connectToPowerPlant(plant);
    }

    private void street(int row, int length)
    {
        for (int col = 0; col < length; col++) place(row, col, new Road());
    }

    @Test
    void shortAndLongCommutesUseRoadTilesAndRespectCutoffs()
    {
        street(28, 13);
        place(29, 0, new Residential());
        City city = new City(grid, new StandardPolicy());
        for (int distance : new int[]{1, 5, 6, 12, 13})
        {
            place(27, distance - 1, new Commercial());
            city.refreshStatistics();
            var bonus = city.getNeighborhoodHappiness();
            assertEquals(distance <= 12 ? 10 : 0, bonus.workAccess());
            assertEquals(distance <= 5 ? 20 : 0, bonus.shortCommute());
            grid.getCell(27, distance - 1).removeConstruction();
        }
    }

    @Test
    void destroyedRoadAndBlackoutsRemoveBonusUntilServiceReturns()
    {
        street(2, 5);
        place(1, 0, new Residential());
        var shop = new Commercial();
        place(1, 4, shop);
        City city = new City(grid, new StandardPolicy());
        assertEquals(180, city.getGlobalHappiness());
        assertTrue(grid.destroyRoad(2, 2));
        city.refreshStatistics();
        assertEquals(0, city.getNeighborhoodHappiness().total());
        place(2, 2, new Road());
        shop.disconnectFromPowerPlant();
        city.refreshStatistics();
        assertEquals(0, city.getGlobalHappiness());
        shop.connectToPowerPlant(plant);
        city.refreshStatistics();
        assertEquals(180, city.getGlobalHappiness());
        plant.suspend();
        city.refreshStatistics();
        assertEquals(0, city.getNeighborhoodHappiness().total());
    }

    @Test
    void oneShopOnlyHasThirtyJobsAndClosestHomesHavePriority()
    {
        street(5, 10);
        place(4, 0, new Residential());
        for (int col = 7; col <= 9; col++) place(4, col, new Residential());
        place(6, 9, new Commercial());
        City city = new City(grid, new StandardPolicy());
        assertEquals(30, city.getNeighborhoodHappiness().workAccess());
        assertEquals(60, city.getNeighborhoodHappiness().shortCommute());
        place(6, 0, new Industrial());
        city.refreshStatistics();
        assertEquals(40, city.getNeighborhoodHappiness().workAccess());
        assertEquals(80, city.getNeighborhoodHappiness().shortCommute());
    }

    @Test
    void servicesCountOncePerTypeAndHomeWithinEightRoadTiles()
    {
        street(1, 9);
        place(0, 0, new Residential());
        place(0, 1, new FireStation());
        place(0, 2, new FireStation());
        place(0, 8, new PoliceStation());
        City city = new City(grid, new StandardPolicy());
        assertEquals(10, city.getGlobalHappiness());
        var police = new PoliceStation();
        place(0, 7, police);
        city.refreshStatistics();
        assertEquals(20, city.getGlobalHappiness());
        police.disconnectFromPowerPlant();
        city.refreshStatistics();
        assertEquals(10, city.getGlobalHappiness());
    }

    @Test
    void boomBonusIsTemporaryCappedAndDoesNotErasePenalties()
    {
        street(1, 12);
        for (int col = 0; col < 12; col++)
        {
            var home = new Residential();
            home.restoreState(50, 1, 1, 0, 0);
            place(0, col, home);
            place(2, col, new Industrial());
        }
        City city = new City(grid, new StandardPolicy());
        city.decreaseGlobalHappiness(60000);
        int before = city.getGlobalHappiness();
        var event = new EconomicBoom(city, grid);
        event.start();
        city.refreshStatistics();
        assertEquals(before + 500, city.getGlobalHappiness());
        event.end();
        assertEquals(before, city.getGlobalHappiness());
    }

    @Test
    void loadingCityDoesNotDuplicateNeighborhoodBonus() throws java.io.IOException
    {
        var city = new progress.ProgressManager().loadGame("city-tsunami.json");
        var restored = city.createProgress().restoreController();
        assertTrue(city.getNeighborhoodHappiness().total() > 0);
        assertEquals(city.getNeighborhoodHappiness(), restored.getNeighborhoodHappiness());
        assertEquals(city.getHappiness(), restored.getHappiness());
    }
}
