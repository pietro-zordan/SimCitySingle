package model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StadiumBlastTest
{
    private final Grid grid = new Grid();

    private void build(int work)
    {
        Stadium stadium = new Stadium();
        stadium.restoreWork(work);
        grid.restoreConstruction(stadium, 10, 10);
    }

    @Test void cornerInLastRingBringsDownAllNineSections()
    {
        build(5);
        grid.restoreConstruction(new NuclearPlant(), 5, 5);
        grid.removeConstruction(5,5);
        assertEquals(0, grid.getOccupiedCellCount());
        var blast = grid.consumeExplosions().get(0);
        assertEquals(new ExplosionInfo.StadiumHit(10,10,5,4), blast.stadiumHit());
    }

    @Test void waveOneCellShortLeavesStadiumIntact()
    {
        build(5);
        grid.restoreConstruction(new NuclearPlant(), 10, 16);
        grid.removeConstruction(10,16);
        assertTrue(grid.hasStadium());
        assertNull(grid.consumeExplosions().get(0).stadiumHit());
    }

    @Test void contactIsClosestEdgeEvenWhenIterationStartsOnFarSide()
    {
        build(3);
        grid.restoreConstruction(new NuclearPlant(), 13, 10);
        grid.removeConstruction(13,10);
        assertEquals(new ExplosionInfo.StadiumHit(10,10,3,2),
                grid.consumeExplosions().get(0).stadiumHit());
    }

    @Test void chainOnlyShowsCollapseForThePlantThatRemovedTheStadium()
    {
        build(5);
        grid.restoreConstruction(new NuclearPlant(), 8, 6);
        grid.restoreConstruction(new NuclearPlant(), 7, 8);
        grid.removeConstruction(8,6);
        var blasts = grid.consumeExplosions();
        assertEquals(2, blasts.size());
        assertNull(blasts.get(0).stadiumHit());
        assertEquals(new ExplosionInfo.StadiumHit(10,10,5,2), blasts.get(1).stadiumHit());
        assertTrue(grid.consumeExplosions().isEmpty());
    }
}
