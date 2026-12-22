package model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MissileDefenseTest
{
    // Verifica che la difesa assorba tre missili prima di disattivarsi.
    @Test
    void absorbsThreeMissilesThenStops()
    {
        MissileDefense defense = new MissileDefense();

        assertTrue(defense.purchase());

        assertTrue(defense.absorbMissile());
        assertTrue(defense.absorbMissile());
        assertTrue(defense.absorbMissile());

        assertEquals(0, defense.getHitsRemaining());

        assertFalse(defense.isActive());
        assertFalse(defense.absorbMissile());
    }

    // Verifica che una riparazione riattivi la difesa con resistenza esaurita.
    @Test
    void repairFromZeroReactivatesDefense()
    {
        MissileDefense defense = new MissileDefense();

        defense.purchase();
        defense.absorbMissile();
        defense.absorbMissile();
        defense.absorbMissile();

        assertTrue(defense.repairOneHit());
        assertEquals(1, defense.getHitsRemaining());
        assertTrue(defense.isActive());
    }

    // Verifica che la riparazione non superi la resistenza massima.
    @Test
    void cannotRepairBeyondMaximum()
    {
        MissileDefense defense = new MissileDefense();

        defense.purchase();

        assertFalse(defense.repairOneHit());
        assertEquals(MissileDefense.MAX_HITS, defense.getHitsRemaining());
    }
}
