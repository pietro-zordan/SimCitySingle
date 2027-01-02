package progress;

import model.Commercial;
import model.EconomicBuilding;
import model.Product;
import model.Port;
import model.Construction;
import model.ConstructionFactory;
import model.ConstructionType;
import model.CriminalActivity;
import model.NuclearPlant;
import model.PoliceStation;
import model.TerroristicGroup;

// Rappresenta lo stato salvato di una costruzione, compresi il tipo, la posizione e gli attributi modificabili
public class ConstructionProgress {
    private ConstructionType type;

    private int row;
    private int column;

    private int population;
    private int populationGrowthRate;
    private int populationDecreaseRate;

    private double economyGrowthRate;
    private int moneyProduction;
    private boolean tsunamiInsured;
    private boolean fireProtected;
    private int terroristicGroupLifetimeTicks;
    private int policeLastRemovalTick;
    private Integer militaryLastRemovalTick;
    private int criminalActivityCreationTick;
    private ConstructionType disguise;
    private Product product;
    private int productionTicks;
    private int partialWork;
    private Port.Cargo cargo;
    private java.util.List<Integer> portArrivalTicks;
    private int stadiumWork;
    private model.Road.Kind roadKind;
    private model.Road.Axis roadAxis;
    private java.util.List<model.TrafficLights.Side> trafficLights;

    // Crea i dati di salvataggio della costruzione con i valori predefiniti delle protezioni.
    public ConstructionProgress(ConstructionType type, int row, int column, int population,
            int populationGrowthRate, int populationDecreaseRate, double economyGrowthRate, int moneyProduction)
    {
        this(type, row, column, population, populationGrowthRate,
                populationDecreaseRate, economyGrowthRate, moneyProduction, false);
    }

    // Crea i dati di salvataggio includendo la copertura contro lo tsunami.
    public ConstructionProgress(ConstructionType type, int row, int column, int population, int populationGrowthRate,
            int populationDecreaseRate, double economyGrowthRate, int moneyProduction, boolean tsunamiInsured)
    {
        this(type, row, column, population, populationGrowthRate,
                populationDecreaseRate, economyGrowthRate, moneyProduction, tsunamiInsured, false);
    }

    // Crea i dati di salvataggio includendo anche la protezione antincendio.
    public ConstructionProgress(ConstructionType type, int row,
            int column, int population, int populationGrowthRate, int populationDecreaseRate,
            double economyGrowthRate, int moneyProduction, boolean tsunamiInsured, boolean fireProtected)
    {
        this(type, row, column, population, populationGrowthRate,
                populationDecreaseRate, economyGrowthRate, moneyProduction, tsunamiInsured, fireProtected, 0);
    }

    // Memorizza i dati della costruzione da ripristinare al caricamento.
    public ConstructionProgress(ConstructionType type, int row,
            int column, int population, int populationGrowthRate, int populationDecreaseRate, double economyGrowthRate,
            int moneyProduction, boolean tsunamiInsured, boolean fireProtected, int terroristicGroupLifetimeTicks)
    {
        this.type = type;
        this.row = row;
        this.column = column;
        this.population = population;
        this.populationGrowthRate = populationGrowthRate;
        this.populationDecreaseRate = populationDecreaseRate;
        this.economyGrowthRate = economyGrowthRate;
        this.moneyProduction = moneyProduction;
        this.tsunamiInsured = tsunamiInsured;
        this.fireProtected = fireProtected;
        this.terroristicGroupLifetimeTicks = terroristicGroupLifetimeTicks;
    }

    /* Crea una copia dello stato corrente di una costruzione,
    salvando anche la posizione che occupa nella griglia. */

    public static ConstructionProgress fromConstruction(Construction construction, int row, int column)
    {
        boolean fireProtected = false;
        int terroristicGroupLifetimeTicks = 0;

        if (construction instanceof NuclearPlant)
        {
            NuclearPlant nuclearPlant = (NuclearPlant) construction;
            fireProtected = nuclearPlant.isFireProtected();
        }

        if (construction instanceof TerroristicGroup)
        {
            TerroristicGroup terroristicGroup = (TerroristicGroup) construction;
            terroristicGroupLifetimeTicks = terroristicGroup.getLifetimeTicks();
        }

        ConstructionProgress progress = new ConstructionProgress(construction.getType(),
                row, column, construction.getPopulation(),
                construction.getPopulationGrowthRate(), construction.getPopulationDecreaseRate(),
                construction.getEconomyGrowthRate(), construction instanceof EconomicBuilding business
                        ? business.getFullStaffIncome() : construction.getMoneyProduction(),
                construction.isTsunamiInsured(), fireProtected, terroristicGroupLifetimeTicks);

        if (construction instanceof model.Road road)
        {
            progress.roadKind = road.kind();
            progress.roadAxis = road.axis();
            if (!road.lights().installed().isEmpty()) progress.trafficLights = road.lights().installed();
        }
        if (construction instanceof model.Stadium stadium) progress.stadiumWork = stadium.work();
        if (construction instanceof Port port)
        {
            progress.cargo = port.cargo();
            progress.portArrivalTicks = port.saveArrivalTicks();
        }
        if (construction instanceof Commercial shop)
        {
            progress.product = shop.getProduct();
            progress.productionTicks = shop.getProductionTicks();
            progress.partialWork = shop.getPartialWork();
        }

        if (construction instanceof PoliceStation)
        {
            progress.policeLastRemovalTick = ((PoliceStation) construction).getLastRemovalTick();
        }

        if (construction instanceof model.MilitaryBase base)
        {
            progress.militaryLastRemovalTick = base.getLastRemovalTick();
        }

        if (construction instanceof CriminalActivity activity)
        {
            progress.criminalActivityCreationTick = activity.getCreationTick();
            progress.disguise = activity.getDisguise();
        }

        return progress;
    }

    // Restituisce il tipo della costruzione salvata.
    public ConstructionType getType()
    {
        return type;
    }

    // Restituisce la riga della costruzione salvata.
    public int getRow()
    {
        return row;
    }

    // Restituisce la colonna della costruzione salvata.
    public int getColumn()
    {
        return column;
    }

    // Restituisce la popolazione salvata.
    public int getPopulation()
    {
        return population;
    }

    // Restituisce il tasso di crescita della popolazione salvato.
    public int getPopulationGrowthRate()
    {
        return populationGrowthRate;
    }

    // Restituisce il tasso di diminuzione della popolazione salvato.
    public int getPopulationDecreaseRate()
    {
        return populationDecreaseRate;
    }

    // Restituisce il tasso di crescita economica salvato.
    public double getEconomyGrowthRate()
    {
        return economyGrowthRate;
    }

    // Restituisce la produzione di denaro salvata.
    public int getMoneyProduction()
    {
        return moneyProduction;
    }

    // Indica se la costruzione salvata era assicurata contro lo tsunami.
    public boolean isTsunamiInsured()
    {
        return tsunamiInsured;
    }

    // Indica se la costruzione salvata era protetta dagli incendi.
    public boolean isFireProtected()
    {
        return fireProtected;
    }

    // Restituisce il numero di tick di attività del gruppo terroristico salvato.
    public int getTerroristicGroupLifetimeTicks()
    {
        return terroristicGroupLifetimeTicks;
    }

    /* Ricrea la costruzione del tipo corretto
   e ripristina i valori presenti nel salvataggio. */

    public Construction toConstruction()
    {
        if (type == null)
        {
            throw new IllegalStateException("The saved construction type cannot be null");
        }

        // Ai negozi dei vecchi salvataggi viene assegnata una specializzazione al primo caricamento.
        if (type == ConstructionType.COMMERCIAL && product == null) product = Product.random();
        Construction construction;
        if (type == ConstructionType.COMMERCIAL) construction = new Commercial(product);
        else if (type == ConstructionType.ROAD && roadKind != null) construction = new model.Road(roadKind, roadAxis);
        else construction = ConstructionFactory.create(type);

        if (construction instanceof model.Road road && trafficLights != null)
            road.restoreLights(new model.TrafficLights(trafficLights));

        construction.restoreState(population, populationGrowthRate,
                populationDecreaseRate, economyGrowthRate, moneyProduction);

        construction.setTsunamiInsured(tsunamiInsured);
        if (construction instanceof model.Stadium stadium) stadium.restoreWork(stadiumWork);
        if (construction instanceof Port port)
        {
            port.restoreCargo(cargo);
            port.restoreArrivalTicks(portArrivalTicks);
        }
        if (construction instanceof Commercial shop) shop.restoreProductionWork(productionTicks, partialWork);

        if (construction instanceof NuclearPlant)
        {
            NuclearPlant nuclearPlant = (NuclearPlant) construction;
            nuclearPlant.setFireProtected(fireProtected);
        }

        if (construction instanceof TerroristicGroup)
        {
            TerroristicGroup terroristicGroup = (TerroristicGroup) construction;
            terroristicGroup.setLifetimeTicks(terroristicGroupLifetimeTicks);
        }

        if (construction instanceof PoliceStation)
        {
            ((PoliceStation) construction).restoreLastRemovalTick(policeLastRemovalTick);
        }

        if (construction instanceof model.MilitaryBase base && militaryLastRemovalTick != null)
        {
            base.restoreLastRemovalTick(militaryLastRemovalTick);
        }

        if (construction instanceof CriminalActivity activity)
        {
            activity.setCreationTick(criminalActivityCreationTick);
            // Nei vecchi salvataggi il campo è assente e l'attività resta normale.
            if (disguise != null)
            {
                activity.disguiseAs(disguise);
            }
        }

        return construction;
    }

}
