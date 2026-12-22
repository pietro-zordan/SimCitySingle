package model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmploymentPlacementTest
{
    // Verifica che il commercio richieda almeno trenta disoccupati.
    @Test
    void commercialRequiresThirtyUnemployedCitizens()
    {
        Commercial commercial = new Commercial();

        assertFalse(commercial.isPlacementAllowed(0, 29));
        assertTrue(commercial.isPlacementAllowed(0, 30));
    }

    // Verifica che l'industria non possa essere piazzata al raggiungimento del limite di inquinamento.
    @Test
    void industrialCannotBePlacedWhenPollutionLimitIsReached()
    {
        Industrial industrial = new Industrial();

        assertTrue(industrial.isPlacementAllowed(1999, 100));
        assertFalse(industrial.isPlacementAllowed(2000, 100));
    }

    // Verifica che l'industria richieda almeno cento disoccupati.
    @Test
    void industrialRequiresOneHundredUnemployedCitizens()
    {
        Industrial industrial = new Industrial();

        assertFalse(industrial.isPlacementAllowed(0, 99));
        assertTrue(industrial.isPlacementAllowed(0, 100));
    }
}
