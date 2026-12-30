package GUI;

import model.ExplosionInfo;
import model.Grid;
import model.NuclearPlant;
import model.Stadium;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BlastChainTest
{
    private static ExplosionInfo plant(int row, int column)
    {
        return new ExplosionInfo(row, column, 4, true);
    }

    @Test void simultaneousNeighborsAndFurtherReactorsStartOnFirstContact()
    {
        var first = plant(4,20);
        var left = plant(4,19);
        var diagonal = plant(5,21);
        var end = plant(9,21);
        var distant = plant(18,34);
        var pending = new ArrayDeque<>(List.of(distant, end, diagonal, left));
        var chain = BlastChain.take(first, pending, 360);
        assertEquals(List.of(0,360,360,1800), chain.stream().map(BlastChain.Ignition::start).toList());
        assertSame(first, chain.get(0).hit());
        assertSame(end, chain.get(3).hit());
        assertEquals(4, chain.stream().map(BlastChain.Ignition::hit).distinct().count());
        assertEquals(List.of(distant), List.copyOf(pending));
    }

    @Test void denseDistrictDoesNotWaitForOneAnimationPerPlant()
    {
        Grid grid = new Grid(40,40);
        for (int r = 13; r <= 25; r++)
            if (r % 3 != 0)
                for (int c = 19; c <= 20; c++) grid.restoreConstruction(new NuclearPlant(), r, c);
        grid.removeConstruction(19,19);
        var pending = new ArrayDeque<>(grid.consumeExplosions());
        var chain = BlastChain.take(pending.remove(), pending, 360);
        assertEquals(18, chain.size());
        assertEquals(2160, chain.get(17).start());
        assertTrue(pending.isEmpty());
        assertTrue(grid.consumeExplosions().isEmpty());
        assertEquals(0, grid.getOccupiedCellCount());
    }

    @Test void firstWaveCollapsesStadiumEvenIfAnotherPlantRemovedItInTheModel()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new Stadium(),10,10);
        grid.restoreConstruction(new NuclearPlant(),8,6);
        grid.restoreConstruction(new NuclearPlant(),7,8);
        grid.removeConstruction(8,6);
        var pending = new ArrayDeque<>(grid.consumeExplosions());
        var chain = BlastChain.take(pending.remove(), pending, 360);
        assertNull(chain.get(0).hit().stadiumHit());
        var collapse = BlastChain.firstStadiumHit(chain,360);
        assertEquals(1080, collapse.start());
        assertEquals(6, collapse.hit().getColumn());
        assertEquals(3, collapse.hit().stadiumHit().ring());
        assertNull(chain.get(0).hit().stadiumHit());
    }

    @Test void offscreenSecondaryWaveRevealsAllRingsOnceAfterLag()
    {
        var view = new BlastView(plant(6,6),360,2160,true);
        var rings = new java.util.ArrayList<Integer>();
        view.setVisible(false);
        view.advance(0,rings::add);
        view.advance(1,rings::add);
        view.advance(1,rings::add);
        assertEquals(List.of(0,1,2,3,4), rings);
        assertEquals(0,view.getOpacity());
    }
}
