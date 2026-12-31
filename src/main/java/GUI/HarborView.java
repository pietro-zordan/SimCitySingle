package GUI;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;

import model.EnergyManager.Position;
import model.ExplosionInfo;
import model.PortTrade.Order;
import model.Product;
import java.util.Set;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.TreeMap;

// Ogni molo ha un posto di attracco e un posto in coda. Gli scafi si muovono fra due disegni del mare.
final class HarborView extends Pane
{
    enum Side { NORTH, EAST, SOUTH, WEST }

    // Coordinate lungo la costa e distanza dalla terra, espresse in pixel.
    record Berth(Side side, double x, double y, double unit)
    {
        double heading() { return side.ordinal() * 90; }

        double before(double w, double h)
        {
            return switch (side)
            {
                case NORTH -> x;
                case EAST -> y;
                case SOUTH -> w - x;
                case WEST -> h - y;
            };
        }

        double after(double w, double h)
        {
            return (side == Side.NORTH || side == Side.SOUTH ? w : h) - before(w, h);
        }
    }

    record Motion(double along, double offshore, double angle, double wake, boolean moored) { }

    private static final Color WOOD = Color.web("#b46c3c");
    private static final Color OAK = Color.web("#edb578");
    private static final Color ROPE = Color.web("#fff1bd");
    private static final Color INK = Color.web("#15364b");
    private static final Color RED = Color.web("#eb593c");
    private static final Color[] CONTAINERS = {RED, Color.web("#ffd16b"), Color.web("#40b7ac")};
    private static final double VISIT = 28;
    private final TreeMap<Integer, Pier> piers = new TreeMap<>();
    private final ArrayList<Ship> ships = new ArrayList<>();
    private final ArrayList<BoatWake> fading = new ArrayList<>();
    private final Map<Ship, Map<ExplosionInfo, Integer>> exposed = new HashMap<>();
    private Bounds island;
    private double seaWidth, seaHeight;
    private double width, height, step;
    private int previous = -1;
    private int visit;
    private double nextArrival;
    private CargoView market;
    private boolean routesChanged;
    private Pier reserved;
    private boolean sternClear;

    HarborView()
    {
        setManaged(false);
        setMouseTransparent(true);
    }

    void connect(CargoView market) { this.market = market; }

    private Pier cruiseTarget()
    {
        for (Pier pier : piers.values())
            if (pier.isVisible() && pier.dock != null) return pier;
        return null;
    }

    // Al massimo due mercantili davanti alla crociera. Il primo può essere appena
    // partito per il porto e il secondo deve ancora avanzare fino alla banchina.
    double cruiseDelay()
    {
        Pier target = cruiseTarget();
        if (target == null) return 0;
        if (!target.loaded && market != null) return 32;
        if (target.count == 0) return 0;
        return target.waiting == null ? 20 : 32;
    }

    // La prenotazione è solo grafica. Non aggiunge ordini né consuma arrivi commerciali.
    StreetTraffic.Cell reserveCruise()
    {
        if (reserved != null) return null;
        reserved = cruiseTarget();
        sternClear = false;
        return reserved == null ? null : new StreetTraffic.Cell(reserved.row, reserved.col);
    }

    // La prossima portacontainer può partire appena la poppa supera il molo.
    void clearChannel() { sternClear = true; }

    void releaseCruise() { reserved = null; }

    Berth cruiseDock(StreetTraffic.Cell cell)
    {
        if (cell == null || reserved == null || !reserved.isVisible()) return null;
        return cell.row() == reserved.row && cell.column() == reserved.col ? reserved.dock : null;
    }

    // Distanza in caselle tra il pontile e la prua della nave in attesa.
    double queueGap()
    {
        if (!reserved.loaded && market != null) return 3.2;
        if (reserved.count == 0) return 0;
        return reserved.waiting != null && !reserved.parallel ? 3.2 : 1.35;
    }

    boolean berthFree(double time)
    {
        if (reserved == null || reserved.first != null || (!reserved.loaded && market != null)) return false;
        // La vendita è già conclusa, ma la poppa può ancora essere davanti al pontile.
        for (Ship ship : ships)
        {
            if (ship.pier != reserved) continue;
            if (ship.pose(seaWidth, seaHeight, time).along < reserved.dock.unit) return false;
        }
        return true;
    }

    boolean hasPorts() { return !piers.isEmpty(); }

    void reset(double width, double height, double step)
    {
        this.width = width;
        this.height = height;
        this.step = step;
        reserved = null;
        piers.clear();
        ships.clear();
        exposed.clear();
        fading.clear();
        getChildren().clear();
        previous = -1;
        nextArrival = 0;
        if (market != null) market.hide();
    }

    void updateCell(int row, int col, boolean port)
    {
        routesChanged = true;
        int columns = (int) Math.round(width / step);
        int id = row * columns + col;
        if (port)
        {
            if (piers.containsKey(id)) return;
            Pier pier = new Pier(row, col);
            piers.put(id, pier);
            getChildren().add(0, pier);
        }
        else
        {
            Pier removed = piers.remove(id);
            if (removed == null) return;
            if (removed == reserved) reserved = null;
            getChildren().remove(removed);
            ships.removeIf(ship ->
            {
                if (ship.pier != removed) return false;
                if (ship.inTransit()) market.cancelFreight(ship.truck);
                getChildren().remove(ship.trail);
                // L'onda d'urto può raggiungere la nave un anello dopo aver distrutto il porto.
                if (!exposed.containsKey(ship)) getChildren().remove(ship);
                return true;
            });
            if (market != null) market.hide();
            if (piers.isEmpty())
            {
                getChildren().removeAll(fading);
                fading.clear();
                previous = -1;
                nextArrival = 0;
            }
        }

        // Calcola le distanze soltanto quando cambia la disposizione dei porti.
        for (var entry : piers.entrySet())
        {
            Pier pier = entry.getValue();
            int stride = pier.col == 0 || pier.col == columns - 1 ? columns : 1;
            pier.nearby = false;
            for (int i = 1; i <= 3; i++)
            {
                if (piers.containsKey(entry.getKey() - i * stride) || piers.containsKey(entry.getKey() + i * stride))
                {
                    pier.nearby = true;
                    break;
                }
            }
        }
    }

    // La costa vera deve essere visibile. Gli spigoli usano un solo pontile, rivolto di lato.
    static Berth berth(int row, int col, double width, double height, double step,
                       Bounds grid, Bounds view, double screenHeight)
    {
        double scale = grid.getWidth() / width;
        double unit = GridView.CELL_SIZE * scale;
        double x = grid.getMinX() + (col * step + GridView.CELL_SIZE / 2.0) * scale;
        double y = grid.getMinY() + (row * step + GridView.CELL_SIZE / 2.0) * scale;
        if (!view.contains(x, y)) return null;
        if (col == 0 && Math.abs(grid.getMinX() - view.getMinX()) < 0.1)
            return new Berth(Side.WEST, grid.getMinX(), y, unit);
        if (col == Math.round(width / step) - 1 && Math.abs(grid.getMaxX() - view.getMaxX()) < 0.1)
            return new Berth(Side.EAST, grid.getMaxX(), y, unit);
        if (row == 0 && Math.abs(grid.getMinY() - view.getMinY()) < 0.1)
            return new Berth(Side.NORTH, x, grid.getMinY(), Math.min(unit, grid.getMinY() * 0.94));
        if (row == Math.round(height / step) - 1 && Math.abs(grid.getMaxY() - view.getMaxY()) < 0.1)
            return new Berth(Side.SOUTH, x, grid.getMaxY(), Math.min(unit, (screenHeight - grid.getMaxY()) * 0.94));
        return null;
    }

    void draw(double w, double h, Bounds grid, Bounds view, double time, double lights, double snow)
    {
        if (piers.isEmpty()) return;
        island = grid;
        boolean resized = w != seaWidth || h != seaHeight;
        seaWidth = w;
        seaHeight = h;
        boolean ready = market == null || market.ready();
        for (Pier pier : piers.values())
        {
            Berth dock = berth(pier.row, pier.col, width, height, step, grid, view, h);
            pier.dock = dock;
            pier.setVisible(dock != null && dock.unit > 0);
            if (!pier.isVisible()) continue;
            // Tra moli ravvicinati la coda si dispone verso il largo.
            pier.parallel = pier.nearby || dock.before(w, h) < 2.7 * dock.unit;
            if (pier.parallel)
            {
                double space = switch (dock.side)
                {
                    case NORTH -> dock.y;
                    case EAST -> w - dock.x;
                    case SOUTH -> h - dock.y;
                    case WEST -> dock.x;
                };
                double unit = Math.min(dock.unit * 0.64, space / 2);
                pier.dock = new Berth(dock.side, dock.x, dock.y, unit);
            }
            pier.paint(lights, snow);
        }

        // L'ultima traccia si dissolve indipendentemente dalla nave successiva.
        for (int i = fading.size() - 1; i >= 0; i--)
        {
            var wake = fading.get(i);
            if (resized) wake.reset();
            else wake.fade(time);
            if (!wake.isVisible()) getChildren().remove(fading.remove(i));
        }

        advanceTrade(time);
        for (Ship ship : ships)
        {
            ship.setVisible(ship.pier.isVisible());
            if (resized || !ship.isVisible()) ship.trail.reset();
            if (!ship.isVisible()) continue;
            Motion pose = ship.pose(w, h, ship.pausedAt >= 0 ? ship.pausedAt : time);
            drawShip(ship, ship.pier.dock, pose, time, lights);
        }
        if (market != null) market.refresh(ships, time, ready);
    }

    // Arrivi, soste e consegne seguono l'orologio, non la porzione di mappa disegnata.
    void advanceTrade(double time)
    {
        if (piers.isEmpty()) return;
        boolean ready = market == null || market.ready();
        if (ready && market != null)
        {
            if (routesChanged)
            {
                // Il giocatore può riparare una strada durante la sosta, nello stesso tick.
                for (Ship ship : ships) ship.lastAttempt = -1;
                market.invalidateRoutes();
                routesChanged = false;
            }
            for (Pier pier : piers.values())
                if (!pier.loaded) restoreShips(pier, time);
        }

        // Il ritardo del camion è in tick. La sosta in secondi riparte solo quando può consegnare.
        for (Ship ship : ships)
            ship.pause(ship.moored && !ship.departed && (!ready || ship.inTransit() || ship.delay(market) > 0), time);
        if (ready)
        {
            advanceVisits(time);
            if (time >= nextArrival) schedule(time);
        }
        for (Ship ship : ships)
        {
            double now = ship.pausedAt >= 0 ? ship.pausedAt : time;
            double age = now - ship.started;
            ship.moored = !ship.queued && !ship.departed && ship.advanceAt < 0 && age >= 10 && age <= 18;
            if (!ready || !ship.moored || ship.order == null || ship.paid) continue;
            if (ship.inTransit())
            {
                if (market.driving(ship.truck)) continue;
                // La rete è stata interrotta o il mezzo è andato perso durante un evento.
                ship.truck = null;
                ship.lastAttempt = -1;
                market.invalidateRoutes();
            }
            if (ship.lastAttempt == market.tick()) continue;
            ship.lastAttempt = market.tick();
            if (ship.truck == null) dispatchTruck(ship);
            if (ship.truck == null) continue;
            if (ship.inTransit())
            {
                ship.pause(true, time);
                // L'arrivo può avvenire senza un nuovo tick.
                ship.lastAttempt = -1;
                continue;
            }
            ship.paid = market.deliver(ship.pier.row, ship.pier.col, ship.order);
            if (ship.paid) ship.paidAt = time;
            else if (ship.delay(market) > 0) ship.pause(true, time);
        }
    }

    private void restoreShips(Pier pier, double time)
    {
        var cargo = market.cargoAt(pier.row, pier.col);
        if (cargo == null) return;
        pier.loaded = true;
        if (cargo.first() == null) return;
        Ship first = launch(pier, time - 10, cargo.first(), 0);
        first.paid = cargo.paid();
        if (cargo.waiting() != null) launch(pier, time - 10, cargo.waiting(), 0);
        nextArrival = time + 5;
    }

    // Distribuisce gli arrivi sui moli liberi prima di mettere una nave in coda.
    private void schedule(double time)
    {
        int cursor = previous;
        for (int pass = 0; pass < 2; pass++)
        {
            for (int i = 0; i < piers.size(); i++)
            {
                Integer id = piers.higherKey(cursor);
                cursor = id == null ? piers.firstKey() : id;
                Pier pier = piers.get(cursor);
                if (pier == reserved && !sternClear) continue;
                if ((market == null && !pier.isVisible()) || pier.count != pass) continue;
                if (pass == 1 && (pier.first == null || pier.first.order == null)) continue;
                Order order = market == null ? null : market.approach(pier.row, pier.col);
                // In partita non sostituire un arrivo negato con una barca da diporto.
                if (market != null && order == null) continue;
                int type = order != null ? 0 : 1 + 2 * (visit++ % 3);
                launch(pier, time, order, type);
                previous = cursor;
                nextArrival = time + (market == null ? VISIT : 5);
                return;
            }
        }
        nextArrival = time + 0.5;
    }

    // Se il tragitto mancava all'arrivo, riprova al molo dopo un cambiamento
    // della rete. Vale anche per una nave ripristinata dal salvataggio.
    private void dispatchTruck(Ship ship)
    {
        var reservedGoods = new EnumMap<Product, Integer>(Product.class);
        for (Ship other : ships)
            if (other.truck != null && !other.paid && !other.departed)
                other.order.items().forEach((product, count) -> reservedGoods.merge(product, count, Integer::sum));
        ship.truck = market.dispatch(ship.pier.row, ship.pier.col, ship.order, reservedGoods);
    }

    private Ship launch(Pier pier, double time, Order order, int type)
    {
        Ship ship = new Ship(pier, order, type, time);
        if (pier.first == null) pier.first = ship;
        else
        {
            pier.waiting = ship;
            ship.queued = true;
        }
        pier.count++;
        ships.add(ship);
        getChildren().addAll(ship.trail, ship);
        return ship;
    }

    private void advanceVisits(double time)
    {
        var iterator = ships.iterator();
        while (iterator.hasNext())
        {
            Ship ship = iterator.next();
            if (ship.pausedAt >= 0) continue;
            Pier pier = ship.pier;
            if (ship.advanceAt >= 0)
            {
                if (time < ship.advanceAt + 3) continue;
                ship.started = ship.advanceAt + 3 - 10;
                ship.advanceAt = -1;
            }
            double age = time - ship.started;
            if (ship.queued || age <= 18) continue;
            if (!ship.departed)
            {
                if (ship.order != null) market.depart(pier.row, pier.col, ship.order);
                release(ship, time);
            }
            if (age >= VISIT)
            {
                iterator.remove();
                pier.count--;
                getChildren().remove(ship);
                fading.add(ship.trail);
            }
        }
    }

    // Sia la partenza sia un attacco liberano esattamente il posto della nave coinvolta.
    private void release(Ship ship, double time)
    {
        Pier pier = ship.pier;
        if (ship.inTransit()) market.cancelFreight(ship.truck);
        ship.departed = true;
        if (ship == pier.waiting) pier.waiting = null;
        else if (ship == pier.first)
        {
            pier.first = pier.waiting;
            pier.waiting = null;
            if (pier.first != null) pier.first.advance(time);
        }
    }

    // Le portacontainer dirette ai moli hanno la precedenza sulle barche da diporto.
    Ship passingShip(double time, double untilBite)
    {
        if (market != null && !market.ready()) return null;
        Ship leisure = null;
        for (Ship ship : ships)
        {
            if (!ship.moving(time, untilBite) || ship.paid || ship.departed) continue;
            Point2D center = ship.center();
            if (center.getX() < 20 || center.getX() > seaWidth - 20
                    || center.getY() < 16 || center.getY() > seaHeight - 16) continue;
            if (ship.order != null) return ship;
            leisure = ship;
        }
        return leisure;
    }

    boolean devour(Ship ship, double time)
    {
        if (market == null || !market.ready() || !ships.contains(ship)) return false;
        if (!ship.moving(time, 0) || ship.paid || ship.departed) return false;
        Pier pier = ship.pier;
        if (ship != pier.first && ship != pier.waiting) return false;
        if (ship.order != null && !market.cancel(pier.row, pier.col, ship.order)) return false;
        release(ship, time);
        pier.count--;
        ships.remove(ship);
        getChildren().remove(ship);
        fading.add(ship.trail);
        market.hide();
        return true;
    }

    // Riporta il centro dello scafo sulla griglia, prolungandone le celle anche sul mare.
    // Come per gli edifici, ogni anello è il bordo di un quadrato.
    static int blastRing(ExplosionInfo blast, Point2D hull, Bounds grid, double width, double step)
    {
        double scale = grid.getWidth() / width;
        double x = (hull.getX() - grid.getMinX()) / scale - GridView.CELL_SIZE / 2.0;
        double y = (hull.getY() - grid.getMinY()) / scale - GridView.CELL_SIZE / 2.0;
        double dx = Math.abs(x / step - blast.getColumn());
        double dy = Math.abs(y / step - blast.getRow());
        return (int) Math.round(Math.max(dx, dy));
    }

    // Memorizza anche gli scafi che rimarranno senza pontile prima dell'arrivo dell'onda.
    void prepareBlast(ExplosionInfo blast)
    {
        if (!blast.isNuclear() || island == null) return;
        for (Ship ship : ships)
        {
            if (!ship.isVisible() || ship.getWidth() <= 0) continue;
            int ring = blastRing(blast, ship.center(), island, width, step);
            if (ring <= blast.getRadius())
                exposed.computeIfAbsent(ship, key -> new HashMap<>()).put(blast, ring);
            else if (exposed.containsKey(ship))
            {
                var targets = exposed.get(ship);
                targets.remove(blast);
                if (targets.isEmpty()) exposed.remove(ship);
            }
        }
    }

    void blastRing(ExplosionInfo blast, int ring, double time)
    {
        // Durante il volo del missile uno scafo può entrare o uscire dal raggio.
        prepareBlast(blast);
        if (exposed.isEmpty()) return;
        for (Ship ship : new ArrayList<>(exposed.keySet()))
        {
            if (exposed.get(ship).getOrDefault(blast, Integer.MAX_VALUE) <= ring) sink(ship, time, null);
        }
    }

    void clearBlasts()
    {
        for (Ship ship : exposed.keySet())
            if (!ships.contains(ship)) getChildren().remove(ship);
        exposed.clear();
    }

    // Preferisce il molo con più navi ferme. A parità sceglie un pontile visibile.
    Position tsunamiTarget(double time)
    {
        Pier target = null;
        int best = -1;
        for (Pier pier : piers.values())
        {
            int score = pier.isVisible() ? 1 : 0;
            if (pier.first != null && pier.first.stationary(time)) score += 2;
            if (pier.waiting != null && pier.waiting.stationary(time)) score += 2;
            if (score > best)
            {
                best = score;
                target = pier;
            }
        }
        return target == null ? null : new Position(target.row, target.col);
    }

    // L'onda travolge le navi ferme al passaggio sulla linea del porto.
    void wave(String direction, int line, double time)
    {
        boolean horizontal = "UP".equals(direction) || "DOWN".equals(direction);
        // Prima la nave in coda, altrimenti la rimozione della prima la metterebbe in manovra.
        for (int i = ships.size() - 1; i >= 0; i--)
        {
            Ship ship = ships.get(i);
            if ((horizontal ? ship.pier.row : ship.pier.col) != line || !ship.isVisible()) continue;
            if (ship.stationary(time)) sink(ship, time, direction);
        }
    }

    private void sink(Ship ship, double time, String wave)
    {
        exposed.remove(ship);
        if (ships.remove(ship))
        {
            if (market != null && ship.order != null && !ship.departed)
                market.destroy(ship.pier.row, ship.pier.col, ship.order);
            release(ship, ship.pausedAt >= 0 ? ship.pausedAt : time);
            ship.pier.count--;
        }
        getChildren().removeAll(ship, ship.trail);
        if (market != null) market.hide();
        ShipImpact.play(this, ship, wave);
    }

    static final class Ship extends Canvas
    {
        private final Pier pier;
        final Order order;
        final int type;
        final BoatWake trail = new BoatWake();
        double started;
        private double advanceAt = -1;
        private double pausedAt = -1;
        private int lastAttempt = -1;
        boolean queued, departed, paid, moored;
        StreetTraffic.Vehicle truck;

        boolean inTransit() { return truck != null && !truck.arrived; }
        double paidAt = Double.NEGATIVE_INFINITY;

        Ship(Pier pier, Order order, int type, double time)
        {
            this.pier = pier;
            this.order = order;
            this.type = type;
            started = time;
            setManaged(false);
        }

        // Le animazioni bloccanti e il traffico sospendono la sosta anche fuori inquadratura.
        void pause(boolean paused, double time)
        {
            if (paused && pausedAt < 0) pausedAt = time;
            if (!paused && pausedAt >= 0)
            {
                started += time - pausedAt;
                if (advanceAt >= 0) advanceAt += time - pausedAt;
                pausedAt = -1;
            }
        }

        Point2D center()
        {
            return new Point2D(getLayoutX() + getWidth() / 2, getLayoutY() + getHeight() / 2);
        }

        // Una nave già ferma, in manovra al molo o prossima all'attracco è al sicuro.
        boolean moving(double time, double untilBite)
        {
            if (!isVisible() || pausedAt >= 0 || moored || advanceAt >= 0) return false;
            return time - started + untilBite < (departed ? VISIT : 10);
        }

        boolean stationary(double time)
        {
            double now = pausedAt >= 0 ? pausedAt : time;
            return moored || (queued && now - started >= 10);
        }

        boolean overHull(Point2D scenePoint)
        {
            Point2D local = sceneToLocal(scenePoint);
            double size = getWidth();
            return Math.abs(local.getX() - size / 2) <= size * 0.25 + 2
                    && Math.abs(local.getY() - size / 2) <= size * 0.10 + 3;
        }

        Set<Product> freightProducts(CargoView market)
        {
            return market.freightProducts(pier.row, pier.col);
        }

        int delay(CargoView market)
        {
            if (!moored || paid || order == null) return 0;
            var cargo = market.cargoAt(pier.row, pier.col);
            if (cargo == null || cargo.first() != order) return 0;
            return Math.max(0, cargo.readyTick() - market.tick());
        }

        String status()
        {
            if (departed) return "In partenza";
            if (queued) return "In coda";
            if (inTransit()) return "Al molo · in attesa del camion";
            if (moored) return "Al molo";
            return "In arrivo";
        }

        // La seconda nave completa l'avvicinamento prima di occupare il posto libero.
        void advance(double time)
        {
            queued = false;
            advanceAt = Math.max(time, started + 10);
        }

        Motion pose(double w, double h, double time)
        {
            Berth dock = pier.dock;
            if (!queued && advanceAt < 0) return motion(dock, w, h, time - started);
            Motion approach = motion(dock, w, h, Math.min(10, time - started));
            double t = queued ? 0 : Math.max(0, Math.min(1, (time - advanceAt) / 3));
            double remaining = 1 - t * t * (3 - 2 * t);
            if (pier.parallel)
            {
                double offshore = Math.max(approach.offshore, (0.82 + 0.8 * remaining) * dock.unit);
                return new Motion(approach.along, offshore, 0, approach.wake, false);
            }
            double gap = 1.85 * dock.unit * remaining;
            return new Motion(approach.along - gap, approach.offshore, approach.angle,
                    Math.max(approach.wake, t * (1 - t)), false);
        }
    }

    // L'ultimo tratto è parallelo al molo. La velocità scende a zero e la scia si esaurisce.
    static Motion motion(Berth dock, double w, double h, double elapsed)
    {
        double u = Math.max(0, Math.max((10 - elapsed) / 10, (elapsed - 18) / 10));
        boolean arrival = elapsed < 10;
        double distance = (arrival ? dock.before(w, h) : dock.after(w, h)) + 2 * dock.unit;
        double along = distance * u * u * (arrival ? -1 : 1);
        double t = Math.min(1, Math.abs(along) / (6 * dock.unit));
        double bend = 0.62;
        if (dock.side == Side.NORTH) bend = Math.max(0, Math.min(bend, dock.y / dock.unit - 1.16));
        double lateral = bend * t * t * (3 - 2 * t);
        double angle = Math.toDegrees(Math.atan(bend * t * (1 - t))) * (arrival ? 1 : -1);
        return new Motion(along, (0.82 + lateral) * dock.unit, angle, Math.min(1, u * 2.5), u == 0);
    }

    private static final class Pier extends Canvas
    {
        final int row, col;
        Berth dock;
        boolean loaded, nearby, parallel;
        Ship first, waiting;
        int count;
        int lastLight = -1, lastSnow = -1;
        double lastUnit;

        Pier(int row, int col)
        {
            this.row = row;
            this.col = col;
            setManaged(false);
        }

        void paint(double lights, double snow)
        {
            double extent = Math.ceil(1.48 * dock.unit);
            relocate(dock.x - extent / 2, dock.y - extent / 2);
            setRotate(dock.heading());
            int night = (int) Math.round(lights * 8);
            int frost = (int) Math.round(snow * 6);
            if (lastUnit == dock.unit && lastLight == night && lastSnow == frost) return;
            lastLight = night;
            lastSnow = frost;
            lastUnit = dock.unit;
            setWidth(extent);
            setHeight(extent);
            GraphicsContext g = getGraphicsContext2D();
            g.clearRect(0, 0, extent, extent);
            g.save();
            g.translate(extent / 2, extent / 2);
            g.scale(dock.unit / 30, dock.unit / 30);
            g.setFill(Color.rgb(1, 41, 68, 0.35));
            g.fillRoundRect(-10, -14, 23, 8, 3, 3);
            g.setFill(INK);
            g.fillRect(-5, -12, 10, 13);
            g.fillRoundRect(-11, -16, 22, 7, 2, 2);
            Color plank = OAK.interpolate(INK, 0.38 * lights).interpolate(Color.WHITE, 0.75 * snow);
            for (int i = 0; i < 4; i++)
            {
                g.setFill(i % 2 == 0 ? plank : plank.interpolate(WOOD, 0.24));
                g.fillRect(-4, -10 + i * 2.7, 8, 2.35);
            }
            for (int i = 0; i < 7; i++)
            {
                g.setFill(i % 2 == 0 ? plank : plank.interpolate(WOOD, 0.24));
                g.fillRect(-10 + 2.9 * i, -15, 2.55, 5);
            }
            for (int sign : new int[]{-1, 1})
            {
                g.setFill(INK);
                g.fillOval(sign * 9 - 2, -17, 4, 4);
                g.fillOval(sign * 4 - 1.5, -5, 3, 3);
                g.setFill(ROPE);
                g.fillOval(sign * 4 - 0.8, -4.5, 1.6, 1.6);
                if (lights > 0)
                {
                    g.setFill(Color.rgb(255, 211, 118, 0.24 * lights));
                    g.fillOval(sign * 9 - 5, -20, 10, 10);
                }
                g.setFill(Color.web("#ffbe4a").interpolate(Color.WHITE, lights));
                g.fillOval(sign * 9 - 1.1, -16.3, 2.2, 2.2);
            }
            g.restore();
        }
    }

    void moveShip(double time)
    {
        for (Ship ship : ships)
        {
            if (ship.isVisible() && ship.pausedAt < 0) positionShip(ship, ship.pier.dock, ship.pose(seaWidth, seaHeight, time));
        }
    }

    private void positionShip(Ship ship, Berth dock, Motion motion)
    {
        double angle = Math.toRadians(dock.heading());
        double x = dock.x + motion.along * Math.cos(angle) + motion.offshore * Math.sin(angle);
        double y = dock.y + motion.along * Math.sin(angle) - motion.offshore * Math.cos(angle);
        ship.relocate(x - ship.getWidth() / 2, y - ship.getHeight() / 2);
    }

    // Lo scafo si orienta lungo la traiettoria, con cime tese solo durante la sosta.
    private void drawShip(Ship ship, Berth dock, Motion motion, double time, double lights)
    {
        double scale = dock.unit / 30;
        double size = Math.ceil(94 * scale);
        ship.setWidth(size);
        ship.setHeight(size);
        positionShip(ship, dock, motion);
        double heading = Math.toRadians(dock.heading());
        double sternX = ship.getLayoutX() + size / 2 - 16 * scale * Math.cos(heading);
        double sternY = ship.getLayoutY() + size / 2 - 16 * scale * Math.sin(heading);
        boolean vertical = dock.side == Side.EAST || dock.side == Side.WEST;
        ship.trail.update(time, sternX, sternY, vertical, scale * 0.74, motion.wake);
        ship.setRotate(dock.heading());
        ship.setVisible(true);
        GraphicsContext g = ship.getGraphicsContext2D();
        g.clearRect(0, 0, size, size);
        g.save();
        g.translate(size / 2, size / 2);
        g.scale(scale, scale);
        g.setLineCap(StrokeLineCap.ROUND);
        double bob = 0.45 * Math.sin(2.2 * time);
        if (motion.moored)
        {
            g.setStroke(INK);
            g.setLineWidth(1.6);
            for (int i : new int[]{-1, 1}) g.strokeLine(i * 9, 9.6, i * 12, 4 + bob);
            g.setStroke(ROPE);
            g.setLineWidth(0.8);
            for (int i : new int[]{-1, 1}) g.strokeLine(i * 9, 9.6, i * 12, 4 + bob);
        }
        g.translate(0, bob);
        g.rotate(motion.angle);
        g.setFill(Color.rgb(3, 45, 70, 0.37));
        g.fillOval(-18, -5, 37, 14);
        g.setLineWidth(1.3);
        g.setStroke(Color.rgb(229, 255, 255, 0.55 * motion.wake));
        for (int i = 0; i < 8; i++)
        {
            double age = (time * 1.8 + i / 8.0) % 1;
            double offset = (i % 2 == 0 ? -1 : 1) * (3 + age * 8);
            g.strokeLine(-12 - 18 * age, offset, -16 - 18 * age, offset * 1.12);
        }
        hull(g, ship.type, lights);
        g.restore();
    }

    // Durante l'impatto lo scafo si stacca dal pontile, senza cime o scia.
    static void hull(GraphicsContext g, int vessel, double lights)
    {
        if (vessel % 2 == 0) cargo(g, lights);
        else
        {
            g.scale(0.48, 0.48);
            BoatTraffic.deck(g, vessel % 6 == 3 ? BoatTraffic.Type.SPEEDBOAT : BoatTraffic.Type.YACHT, lights);
            if (vessel % 6 == 5)
            {
                g.setFill(Color.web("#ffedc9"));
                g.fillPolygon(new double[]{-19, 9, 3}, new double[]{-12, 0, 9}, 3);
                g.setStroke(INK);
                g.setLineWidth(1.7);
                g.strokeLine(-19, -12, 9, 0);
                g.setFill(RED);
                g.fillOval(3, -3, 5, 5);
            }
        }
    }

    // Portacontainer vista dall'alto con plancia a poppa, boccaporti e luci di via.
    private static void cargo(GraphicsContext g, double lights)
    {
        g.setFill(INK);
        g.beginPath();
        g.moveTo(-19, -7);
        g.lineTo(11, -7);
        g.quadraticCurveTo(18, -6, 22, 0);
        g.quadraticCurveTo(18, 6, 11, 7);
        g.lineTo(-19, 7);
        g.closePath();
        g.fill();
        g.setFill(RED);
        g.fillRoundRect(-18, -6, 31, 12, 3, 3);
        g.setFill(Color.web("#486578"));
        g.fillRect(-16, -5, 28, 10);
        g.setFill(Color.WHITE);
        g.fillRoundRect(-16, -5, 6, 10, 2, 2);
        g.setFill(INK.interpolate(ROPE, lights));
        g.fillRect(-13, -4, 2, 8);
        for (int i = 0; i < 3; i++)
        {
            for (int j = 0; j < 2; j++)
            {
                g.setFill(CONTAINERS[(i + 2 * j) % 3]);
                g.fillRect(-9 + i * 7, -4.5 + j * 5, 6, 4);
                g.setFill(Color.rgb(255, 255, 255, 0.55));
                g.fillRect(-9 + i * 7, -4.5 + j * 5, 6, 0.9);
            }
        }
        g.setFill(ROPE);
        g.fillOval(15, -1.3, 2.6, 2.6);
        g.setFill(Color.LIGHTGREEN);
        g.fillOval(10, 5, 2, 2);
        g.setFill(RED);
        g.fillOval(10, -7, 2, 2);
    }
}
