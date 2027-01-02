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
    void oneClickContinuesEitherEndFromAnyLane()
    {
        for (var kind : List.of(SIX_LANES, EXPRESSWAY, MOTORWAY))
        {
            Controller game = new Controller(new Grid(), new StandardPolicy(), 100000, 0, 0);
            game.placeRoad(kind, 6, 3, Road.Axis.VERTICAL);
            game.placeRoad(kind, 13, 10, Road.Axis.HORIZONTAL);
            for (int i = 0; i < kind.width(); i++)
            {
                for (int sign : new int[]{-1, 1})
                {
                    int r = 6 + sign * (i + 1), c = 10 + sign * (i + 1);
                    assertEquals(new Controller.RoadPlacement(r, 3, Road.Axis.VERTICAL),
                            game.roadPlacement(kind, r, 3 + i));
                    game.placeRoad(kind, r, 3 + i);
                    game.placeRoad(kind, 13 + i, c);
                    assertEquals(Road.Axis.VERTICAL, game.getCellState(r, 3 + i).roadSection().axis());
                    assertEquals(Road.Axis.HORIZONTAL, game.getCellState(13 + i, c).roadSection().axis());
                }
            }
        }
    }

    @Test
    void twoWayTrafficKeepsMovingOnAnExpresswayWithHousesAndAMotorwayExit()
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), 100000, 0, 0);
        for (int c = 6; c <= 18; c++) game.placeRoad(EXPRESSWAY, 3, c, Road.Axis.HORIZONTAL);
        for (int r = 5; r <= 10; r++) game.placeRoad(r < 8 ? EXPRESSWAY : MOTORWAY, r, 6, Road.Axis.VERTICAL);
        StreetTraffic traffic = new StreetTraffic(new Random(3));
        traffic.reset(31, 20, 20);
        for (int r = 0; r < 20; r++)
            for (int c = 0; c < 20; c++)
            {
                var state = game.getCellState(r, c);
                Cell cell = new Cell(r, c);
                if (state.roadKind() != null)
                {
                    traffic.updateRoad(cell, true, new Controller.CellState(false, ConstructionType.ROAD, false,
                            true, false, ConstructionType.ROAD, null, null, state.roadKind(), 375,
                            state.roadSection(), 0, 0, 0));
                }
                else if (r == 2 && c >= 6 && c <= 18 || c == 5 && r >= 3 && r < 11
                        || c == 8 && r >= 5 && r < 8 || r == 5 && c >= 9 && c <= 18 || c == 9 && r >= 8 && r < 11)
                    traffic.updateBuilding(cell, (r+c) % 2 == 0 ? ConstructionType.RESIDENTIAL : ConstructionType.INDUSTRIAL);
            }
        int completed = 0;
        var directions = new java.util.HashSet<Boolean>();
        for (int frame = 0; frame < 4000; frame++)
            for (var v : traffic.advance(0.05, 210 + frame * 0.05, 1600, 0.8, 0))
            {
                if (v.arrived && v.opacity == 1) completed++;
                assertTrue(v.waiting < 15);
                if (v.lane.bend == null) continue;
                assertFalse(v.starting || v.lastBlock);
                directions.add(v.lane.fromHorizontal);
                double radius = v.position.distance(8 * 31 - 0.5, 5 * 31 - 0.5);
                assertTrue(radius > 3 && radius < 59);
            }
        assertEquals(Set.of(true, false), directions);
        assertTrue(completed > 10);
    }

    @Test
    void movingTrafficFollowsTheWholeBendInsteadOfParkingAtTheFirstHouse()
    {
        for (Road.Kind kind : List.of(CLASSIC, FOUR_LANES))
        {
            var traffic = new StreetTraffic(new Random(5));
            traffic.reset(31, 20, 20);
            var road = new Controller.CellState(false, ConstructionType.ROAD, false, true, false,
                    ConstructionType.ROAD, null, null, kind, kind.capacity * 3 / 4);
            for (int c = 6; c <= 18; c++)
            {
                traffic.updateRoad(new Cell(3, c), true, road);
                traffic.updateBuilding(new Cell(2, c), ConstructionType.RESIDENTIAL);
                if (c > 6) traffic.updateBuilding(new Cell(4, c), ConstructionType.COMMERCIAL);
            }
            for (int r = 4; r <= 17; r++)
            {
                traffic.updateRoad(new Cell(r, 6), true, road);
                traffic.updateBuilding(new Cell(r, 5), ConstructionType.INDUSTRIAL);
            }
            var turned = new java.util.HashSet<StreetTraffic.Vehicle>();
            var directions = java.util.EnumSet.noneOf(Direction.class);
            for (int i = 0; i < 1800; i++)
            {
                var vehicles = traffic.advance(0.05, 210 + i * 0.05, 1600, 1, 0);
                for (var v : vehicles)
                {
                    if (v.lane.in != v.lane.out) turned.add(v);
                    if (!turned.contains(v)) continue;
                    if (v.lane.cell.equals(new Cell(4, 6)) || v.lane.cell.equals(new Cell(3, 7)))
                    {
                        assertFalse(v.lastBlock);
                        assertEquals(1, v.opacity);
                    }
                    if (v.id > StreetTraffic.MAX_CARS && (v.lane.cell.row() >= 9 || v.lane.cell.column() >= 12))
                        directions.add(v.lane.out);
                }
            }
            assertEquals(Set.of(EAST, SOUTH), directions);
        }
    }

    @Test
    void outerStripMergesIntoTheExpresswayAfterAMotorwayBend()
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), 100000, 0, 0);
        for (int c = 6; c <= 18; c++) game.placeRoad(MOTORWAY, 3, c, Road.Axis.HORIZONTAL);
        game.placeRoad(MOTORWAY, 6, 6, Road.Axis.VERTICAL);
        for (int r = 7; r <= 17; r++) game.placeRoad(EXPRESSWAY, r, 6, Road.Axis.VERTICAL);
        var traffic = network(game);
        var cars = traffic.advance(0, 0, 0, 1, 0);
        var lane = traffic.lane(new Cell(5, 9), WEST, WEST, 0, 0);
        var car = new StreetTraffic.Vehicle(0, lane);
        car.opacity = 1;
        cars.add(car);
        boolean turned = false;
        for (int frame = 0; frame < 900 && !car.arrived; frame++)
        {
            var before = car.position;
            assertTrue(traffic.advance(1.0 / 60, 200, 80, 1, 0).contains(car));
            if (car.lane.bend != null) turned = true;
            assertTrue(before.distance(car.position) < 1.5);
            assertEquals(1, car.opacity);
        }
        assertTrue(turned && car.arrived);
        assertEquals(17, car.lane.cell.row());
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
