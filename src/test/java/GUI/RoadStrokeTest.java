package GUI;

import GUI.StreetTraffic.Cell;
import GUI.StreetTraffic.Direction;
import controller.Controller;
import model.ConstructionType;
import model.Grid;
import model.Product;
import model.Road;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static GUI.StreetTraffic.Direction.*;
import static model.Road.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class RoadStrokeTest
{
    private Controller build(Road.Kind kind, RoadStroke stroke)
    {
        assertNull(stroke.error());
        Grid grid = new Grid();
        Controller game = new Controller(grid, new StandardPolicy(), 100000, 0, 0);
        for (var strip : stroke.strips())
            game.placeRoad(kind, strip.row(), strip.column(), strip.axis());
        assertEquals(stroke.cells().size(), grid.getOccupiedCellCount());
        assertEquals(100000 - stroke.strips().size() * kind.price, game.getBudget());
        return game;
    }

    private StreetTraffic network(Controller game)
    {
        StreetTraffic traffic = new StreetTraffic(new Random(5));
        traffic.reset(31, 20, 20);
        for (int row = 0; row < 20; row++)
            for (int col = 0; col < 20; col++)
            {
                var state = game.getCellState(row, col);
                if (state.roadKind() != null) traffic.updateRoad(new Cell(row, col), true, state);
            }
        return traffic;
    }

    @Test
    void multipleTurnsCanBeRetracedAndRebuiltInOneDrag()
    {
        for (var kind : Road.Kind.values())
        {
            RoadStroke stroke = new RoadStroke(1, 1, kind.width());
            stroke.move(1, 9);
            stroke.move(8, 9);
            stroke.move(8, 2);
            stroke.move(8, 9);
            stroke.move(8, 15);
            stroke.move(16, 15);
            assertFalse(stroke.cells().contains(new RoadStroke.Point(8, 2)));
            Controller game = build(kind, stroke);
            if (kind.width() == 1) assertEquals(30, stroke.cells().size());
            else
            {
                assertNotNull(game.getCellState(1, 9).roadSection().bend());
                assertNotNull(game.getCellState(8, 9).roadSection().bend());
                assertNotNull(game.getCellState(8, 15).roadSection().bend());
            }
        }
    }

    @Test
    void overlappingMotorwayTurnsAreRejectedUntilThereIsRoom()
    {
        RoadStroke stroke = new RoadStroke(2, 1, 3);
        stroke.move(2, 8);
        stroke.move(4, 8);
        stroke.move(4, 15);
        assertNotNull(stroke.error());
        stroke.move(4, 8);
        stroke.move(8, 8);
        stroke.move(8, 15);
        build(MOTORWAY, stroke);
    }

    @Test
    void allCornersKeepEveryLaneContinuousInBothDirections()
    {
        for (var kind : List.of(SIX_LANES, EXPRESSWAY, MOTORWAY))
            for (var in : Direction.values())
                for (var out : Direction.values())
                {
                    if (in == out || in == out.opposite()) continue;
                    int w = kind.width();
                    RoadStroke stroke = new RoadStroke(8 - in.dy * 6, 8 - in.dx * 6, w);
                    stroke.move(8, 8);
                    stroke.move(8 + out.dy * 6, 8 + out.dx * 6);
                    StreetTraffic traffic = network(build(kind, stroke));
                    for (int i = 0; i < w; i++)
                    {
                        Cell first = new Cell(8 + (in.dy == 0 ? i : in.dy > 0 ? -1 : w),
                                8 + (in.dx == 0 ? i : in.dx > 0 ? -1 : w));
                        for (int track = 0; track < traffic.tracks(first); track++)
                        {
                            var previous = traffic.lane(first, in, in, track, track);
                            for (int j = 0; j < 2 * w; j++)
                            {
                                Cell here = previous.target;
                                assertTrue(traffic.connectedTo(previous.cell, here));
                                var sides = traffic.exits(here);
                                assertEquals(2, sides.size());
                                sides.remove(previous.out.opposite());
                                var next = traffic.lane(here, previous.out, sides.get(0), track, track);
                                assertEquals(0, next.a.distance(previous.d), 1e-6);
                                assertEquals(0, next.tangent(0).normalize().distance(previous.tangent(1).normalize()), 1e-6);
                                if (next.bend == null)
                                {
                                    assertEquals(out, next.out);
                                    break;
                                }
                                assertTrue(j < 2 * w - 1);
                                previous = next;
                            }
                        }
                    }
                }
    }

    @Test
    void truckReachesPortThroughTwoMotorwayBends()
    {
        var stroke = new RoadStroke(2, 2, 3);
        stroke.move(2, 9);
        stroke.move(12, 9);
        stroke.move(12, 16);
        StreetTraffic traffic = network(build(MOTORWAY, stroke));
        Cell port = new Cell(12, 17);
        traffic.updateBuilding(new Cell(2, 1), ConstructionType.COMMERCIAL, Product.GROCERIES);
        traffic.updateBuilding(port, ConstructionType.PORT);
        var truck = traffic.dispatchFreight(port, Set.of(Product.GROCERIES));
        assertNotNull(truck);
        var turns = new java.util.HashSet<Road.Bend>();
        for (int frame = 0; frame < 1800 && !truck.arrived; frame++)
        {
            var before = truck.position;
            traffic.advance(1.0 / 60, frame / 60.0, 0, 0, 0);
            if (truck.lane.bend != null) turns.add(truck.lane.bend);
            assertTrue(before.distance(truck.position) < 2);
        }
        assertEquals(2, turns.size());
        assertTrue(truck.arrived);
    }
}
