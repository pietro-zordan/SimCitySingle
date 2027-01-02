package GUI;

import controller.Controller;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import model.ConstructionType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// Un solo livello trasparente per la vita cittadina. Non legge il modello durante l'animazione.
final class CityLife extends Canvas
{
    private static final Color WARM = Color.web("#ffe497");
    private static final Color PALE = Color.web("#fff6ca");
    private static final Color MINT = Color.web("#51fff0");
    private static final Color CORAL = Color.web("#ff9491");
    private static final Color STEAM = Color.web("#eaf9ff");
    private static final Color SMOKE = Color.web("#677c90");
    private final GraphicsContext g = getGraphicsContext2D();
    private final SnowTracks tracks = new SnowTracks();
    final StadiumMatch match = new StadiumMatch();
    final CityDetails details = new CityDetails();
    final StreetTraffic traffic = new StreetTraffic(new Random());
    final StreetKittens kittens = new StreetKittens(traffic);
    final VipNight vip = new VipNight(traffic);
    final CruiseShuttle shuttle = new CruiseShuttle(traffic, vip::hosts);
    final RebuildSite site = new RebuildSite(traffic);
    private record Building(double x, double y, ConstructionType type, int seed, double activity) { }
    private final Map<StreetTraffic.Cell, Building> buildings = new HashMap<>();
    private record Works(double x, double y, int stage) { }
    private final Map<StreetTraffic.Cell, Works> stadiums = new HashMap<>();
    private int population;
    private double previous;
    private double nextSplash;
    private boolean painted;
    private boolean shaking;
    private final Map<StreetTraffic.Cell, Building> movingBuildings = new HashMap<>();
    private List<StreetTraffic.Vehicle> vehicles = List.of();

    CityLife()
    {
        setMouseTransparent(true);
    }

    void reset(double width, double height, double step)
    {
        vehicles = List.of();
        tracks.clear();
        buildings.clear();
        stadiums.clear();
        match.clear();
        kittens.clear();
        vip.reset();
        shuttle.clear();
        details.clearParks();
        site.clear();
        traffic.reset(step, (int) Math.round(height / step), (int) Math.round(width / step));
        setWidth(width);
        setHeight(height);
        g.clearRect(0, 0, width, height);
        painted = false;
    }

    void setPopulation(int population)
    {
        this.population = population;
    }

    void updateCell(double x, double y, int row, int column, Controller.CellState state)
    {
        StreetTraffic.Cell cell = new StreetTraffic.Cell(row, column);
        boolean usable = state != null && !state.empty() && !state.onFire()
                && state.strikeTicks() == 0 && !state.unstaffed();
        details.updatePark(cell, x, y, usable && state.displayType() == ConstructionType.PARK);
        boolean road = usable && state.displayType() == ConstructionType.ROAD;
        if (!road) tracks.erase(cell);
        traffic.updateRoad(cell, road, road ? state : null);
        boolean active = usable && !road && state.activity() > 0;
        traffic.updateBuilding(cell, active ? state.displayType() : null, active ? state.product() : null,
                active ? Math.max(1, Math.max(state.residents(), state.workers())) : 0);
        buildings.remove(cell);
        vip.update(cell, usable && state.displayType() == ConstructionType.CASINO && state.powered());
        match.updateCell(cell, x, y, usable ? state.stadium() : null);
        stadiums.remove(cell);
        if (usable && state.stadium() != null && state.stadium().row() == 1 && state.stadium().column() == 1
                && state.stadium().work() < model.Stadium.BUILD_TICKS)
            stadiums.put(cell, new Works(x - 31, y - 31, state.stadium().work()));
        if (active)
        {
            switch (state.displayType())
            {
                case RESIDENTIAL, COMMERCIAL, INDUSTRIAL, NUCLEAR_PLANT, CASINO ->
                        buildings.put(cell, new Building(x, y, state.displayType(), row * 127 + column * 53, state.activity()));
                default -> { }
            }
        }
    }

    boolean hasWorks() { return site.active() || !stadiums.isEmpty(); }

    private void drawMachinery(GraphicsContext g, double time)
    {
        for (var works : stadiums.values())
            StadiumArt.machinery(g, works.x, works.y, works.stage, time);
    }

    boolean isShaking() { return shaking; }

    void setShaking(boolean active)
    {
        shaking = active;
        movingBuildings.clear();
    }

    // Solo le finestre della linea in movimento passano al livello della scossa.
    void moveBuildingToQuake(int row, int column)
    {
        var cell = new StreetTraffic.Cell(row, column);
        Building building = buildings.remove(cell);
        if (building != null) movingBuildings.put(cell, building);
    }

    void drawMovedLights(GraphicsContext target, int row, int column, double x, double y, double time, double lights)
    {
        // Il tipo viene letto dallo stato grafico precedente alla distruzione.
        var building = movingBuildings.get(new StreetTraffic.Cell(row, column));
        if (building == null) return;
        target.translate(x - building.x, y - building.y);
        drawBuildingLights(target, building, time, lights);
    }

    // Mantiene gru, camion e finestre sullo stesso Canvas mentre il traffico è sospeso.
    void drawWhilePaused(double time, double lights, double windowLights)
    {
        previous = time;
        site.advance(time);
        if (painted) g.clearRect(0, 0, getWidth(), getHeight());
        painted = hasWorks() || windowLights > 0;
        if (windowLights > 0)
        {
            for (var building : buildings.values()) drawBuildingLights(g, building, time, windowLights);
            g.setGlobalAlpha(1);
        }
        if (site.active()) site.draw(g, time, lights);
        drawMachinery(g, time);
    }

    // Restituisce la posizione stereo di un singolo passaggio sul bagnato, se presente.
    double draw(double time, double lights, double buildingLights, RainWeather.Frame rain,
                double snow, double dry, double fog)
    {
        double dt = Math.min(0.1, Math.max(0, time - previous));
        previous = time;
        kittens.advance(time);
        site.advance(time);
        vehicles = traffic.advance(dt, time, population, lights,
                Math.max(rain.drops(), snow));
        if (painted)
        {
            g.clearRect(0, 0, getWidth(), getHeight());
        }
        boolean active = details.update(time, snow);
        boolean prints = tracks.update(time, snow, vehicles, traffic.chase());
        painted = traffic.hasSignals() || kittens.active() || match.active() || prints || hasWorks() || active || !buildings.isEmpty() || !vehicles.isEmpty() || traffic.chase() != null;
        double balance = Double.NaN;
        if (!painted) return balance;

        vip.advance(time);
        paintFrame(g, time, lights, buildingLights, rain, snow, dry, fog, 0, 0);
        for (StreetTraffic.Vehicle v : vehicles)
        {
            if (!v.bike && v.waiting == 0 && v.opacity >= 0.9 && rain.drops() > 0.55
                    && time >= nextSplash && v.beyond == 0 && v.progress < 0.18)
            {
                Point2D point = v.position;
                balance = (point.getX() / getWidth() - 0.5) * 1.2;
                nextSplash = time + 11 + (v.id % 11) * 2;
            }
        }
        return balance;
    }

    // Mappa e lente leggono le stesse posizioni. Il secondo disegno non avanza il tempo
    // e non genera né suoni né eventi aggiuntivi.
    void paintFrame(GraphicsContext g, double time, double lights, double buildingLights, RainWeather.Frame rain,
                    double snow, double dry, double fog, double left, double top)
    {
        boolean zoom = g.getCanvas() != this;
        if (snow > 0) tracks.draw(g, time, snow);
        drawMachinery(g, time);
        match.draw(g);
        for (Building building : buildings.values())
        {
            if (zoom && (building.x < left-45 || building.x > left+115
                    || building.y < top-32 || building.y > top+120)) continue;
            if (building.type == ConstructionType.NUCLEAR_PLANT || building.type == ConstructionType.INDUSTRIAL)
                plume(g, building, time, rain.drops());
            else drawBuildingLights(g, building, time, buildingLights);
        }
        g.setGlobalAlpha(1);
        for (StreetTraffic.Vehicle v : vehicles)
        {
            if (shuttle.driving(v)) continue; // Livrea e passeggeri sono disegnati insieme.
            if (zoom && (v.position.getX() < left-55 || v.position.getX() > left+155
                    || v.position.getY() < top-55 || v.position.getY() > top+155)) continue;
            StreetSprites.draw(g, v, time, lights, rain.wet(), fog);
        }
        if (site.active()) site.draw(g, time, lights);
        if (traffic.chase() != null) traffic.chase().draw(g, time, lights, rain.wet(), fog);
        details.draw(g, time, dry, lights);
        shuttle.draw(g, time, lights, rain.wet(), fog);
        vip.draw(g, time);
        kittens.draw(g, time);
        traffic.drawSignals(g);
    }

    private void drawBuildingLights(GraphicsContext target, Building building, double time, double lights)
    {
        if (building.type == ConstructionType.CASINO)
            CasinoArt.night(target, building.x, building.y, time, lights);
        else if (building.type == ConstructionType.RESIDENTIAL || building.type == ConstructionType.COMMERCIAL)
            windows(target, building, time, lights);
    }

    // Ogni finestra ha un proprio intervallo. La luce cambia gradualmente, senza lampeggiare.
    static double windowLight(int seed, int pane, double time)
    {
        int key = seed * 31 + pane * 43;
        double period = 27 + key % 23;
        double phase = (time + key * 0.37) % period;
        double on = period * (0.50 + (key % 7) * 0.05);
        return Math.max(0, Math.min(1, Math.min(phase, on - phase) * 1.7));
    }

    // A occupazione ridotta si accendono meno finestre con intensità inferiore.
    static double windowLight(int seed, int pane, double time, double activity)
    {
        double occupancy = Math.min(1, Math.max(0, 2 * activity - ((pane + seed) % 2)));
        if (occupancy == 0) return 0;
        return windowLight(seed, pane, time) * Math.sqrt(occupancy);
    }

    private void windows(GraphicsContext g, Building b, double time, double lights)
    {
        if (lights <= 0) return;
        boolean shop = b.type == ConstructionType.COMMERCIAL;
        for (int i = 0; i < 2; i++)
        {
            double glow = lights * windowLight(b.seed, i, time, b.activity);
            if (glow == 0) continue;
            g.setGlobalAlpha(glow);
            if (shop)
            {
                // Luci della vetrina sotto il simbolo del prodotto.
                g.setFill(b.seed % 2 == 0 ? CORAL : MINT);
                g.fillRoundRect(b.x + 5 + i * 11, b.y + 26, 9, 3, 3, 3);
                g.setFill(PALE);
                g.fillRect(b.x + 6 + i * 11, b.y + 27, 7, 1);
            }
            else
            {
                g.setFill((b.seed + i) % 3 == 0 ? PALE : WARM);
                g.fillRect(b.x + 8 + 10 * i, b.y + 17, 4, 3);
            }
        }
    }

    private void plume(GraphicsContext g, Building b, double time, double rain)
    {
        boolean steam = b.type == ConstructionType.NUCLEAR_PLANT;
        int puffs = steam ? 5 : (int) Math.ceil(4 * b.activity);
        double wind = 6 + rain * 6 + Math.sin(time * 0.65) * 2;
        for (int i = 0; i < puffs; i++)
        {
            double t = (time * (steam ? 0.42 : 0.32) + b.seed * 0.13 + (double) i / puffs) % 1;
            double radius = (steam ? 2.4 : 1.5) + t * 3;
            double x = b.x + (steam ? 9 : 21) + wind * t + Math.sin(b.seed + t * 8) * t;
            // Il vapore della torre lascia scoperto il simbolo radioattivo anche con il vento.
            if (steam) x = Math.min(x, b.x + 16 - radius);
            double y = b.y + 5 - t * (steam ? 15 : 12);
            g.setFill(steam ? STEAM : SMOKE);
            g.setGlobalAlpha((1 - t) * (steam ? 0.86 : 0.65 * Math.sqrt(b.activity)));
            g.fillOval(x - radius, y - radius, 2 * radius, 1.6 * radius);
        }
    }
}
