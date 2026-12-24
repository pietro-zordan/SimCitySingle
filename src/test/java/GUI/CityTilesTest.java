package GUI;

import org.junit.jupiter.api.Test;

import static GUI.CityTiles.RoadShape.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CityTilesTest
{
    @Test
    void classifiesAllSixteenRoadConnections()
    {
        CityTiles.RoadShape[] expected = {
                ISOLATED, DEAD_END, DEAD_END, CURVE,
                DEAD_END, STRAIGHT, CURVE, T_JUNCTION,
                DEAD_END, CURVE, STRAIGHT, T_JUNCTION,
                CURVE, T_JUNCTION, T_JUNCTION, CROSSROADS
        };
        for (int mask = 0; mask < 16; mask++)
        {
            assertEquals(expected[mask], CityTiles.roadShape(
                    (mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0));
        }
    }
}
