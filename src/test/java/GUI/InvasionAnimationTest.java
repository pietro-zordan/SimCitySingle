package GUI;

import Events.EnemyInvasion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InvasionAnimationTest
{
    @Test
    void eachBuildingFadesOnlyAfterItsGroupArrives()
    {
        var plan = new EnemyInvasion.Plan(0, 0, List.of(
                new EnemyInvasion.Target(1, 2), new EnemyInvasion.Target(19, 19)));
        var animation = new InvasionAnimation(plan, 619, 619, 31, 31, 30);
        var first = animation.attacks()[0];
        var last = animation.attacks()[1];

        assertEquals(1, first.opacity(first.arrival()));
        assertTrue(first.opacity(first.arrival() + 1) < 1);
        assertTrue(first.opacity(first.arrival() + 1) > 0);
        assertEquals(0, first.opacity(last.arrival()));
        assertEquals(1, last.opacity(last.arrival()));
        assertEquals(0, last.opacity(animation.duration()));
    }
}
