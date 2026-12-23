package GUI;

/* Invasione nemica temporaneamente disattivata.

import Events.EnemyInvasion;
import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

class InvasionAnimationTest
{
    @Test
    void explosionStartsExactlyWhenTheReactorDisappears()
    {
        Grid grid = new Grid();
        grid.restoreConstruction(new NuclearPlant(), 8, 8);
        grid.restoreConstruction(new Park(), 19, 19);
        EnemyInvasion invasion = new EnemyInvasion(new City(grid, new StandardPolicy()), grid);
        invasion.start();
        var plan = invasion.getPlan();
        var animation = new InvasionAnimation(plan, 31, 31);
        var blast = plan.blasts().get(0);
        var reactor = animation.attacks()[blast.targetIndex()];
        double start = reactor.destruction();

        assertEquals(1, reactor.opacity(reactor.arrival()));
        assertTrue(reactor.opacity(start - 1) < 1);
        assertTrue(reactor.opacity(start - 1) > 0);
        assertEquals(0, reactor.opacity(start), 0.00001);
        assertEquals(start, animation.deathTime(new EnemyInvasion.Position(8.5, 8.5)));
        assertTrue(animation.deathTime(new EnemyInvasion.Position(10.5, 9.5)) > start);
        assertTrue(Double.isInfinite(animation.deathTime(new EnemyInvasion.Position(18, 19))));

        List<Integer> rings = new ArrayList<>();
        List<String> sounds = new ArrayList<>();
        BiConsumer<ExplosionInfo, Integer> showRing = (info, radius) ->
        {
            assertSame(blast.explosion(), info);
            rings.add(radius);
        };
        Runnable audio = () -> sounds.add("boom");
        animation.advanceExplosions(start - 0.01, showRing, audio);
        assertTrue(rings.isEmpty());
        assertTrue(sounds.isEmpty());
        animation.advanceExplosions(start, showRing, audio);
        assertEquals(List.of(0), rings);
        assertEquals(1, sounds.size());
        animation.advanceExplosions(animation.duration(), showRing, audio);
        animation.advanceExplosions(animation.duration(), showRing, audio);
        assertEquals(1, sounds.size());
        assertEquals(List.of(0, 1, 2, 3, 4), rings);
    }
}
*/
