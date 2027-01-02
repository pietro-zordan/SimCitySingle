package model;

import Events.Tsunami;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/*
 * Gestisce le protezioni assicurative della città:
 * assicurazione contro lo tsunami e protezione antincendio delle centrali nucleari.
 */
public class InsuranceManager
{
    private static final double BANK_DISCOUNT = 0.05;
    private static final double MAX_BANK_DISCOUNT = 0.30;

    private static final int PARK_COST = 60;
    private static final int RESIDENTIAL_COST = 80;
    private static final int COMMERCIAL_COST = 120;
    private static final int INDUSTRIAL_COST = 200;
    private static final int POWER_PLANT_COST = 240;
    private static final int BANK_COST = 160;
    private static final int CONSTRUCTION_COMPANY_COST = 200;
    private static final int POLICE_STATION_COST = 200;
    private static final int WASTE_TREATMENT_COST = 250;
    private static final int BUILDINGS_PER_TICK = 5;
    private static final int PORT_COST = 1750;
    private static final int CASINO_COST = 7500;
    private static final int STADIUM_COST = 4500;
    private static final int MILITARY_BASE_COST = 300;
    private static final int NUCLEAR_FIRE_PROTECTION_COST = 2000;


    private final City city;
    private final Grid grid;

    private final ArrayDeque<ReconstructionEntry>
            reconstructionQueue = new ArrayDeque<>();

    private boolean tsunamiInsuranceActive;
    private boolean reconstructionActive;
    private boolean reconstructionRestoredThisTick;
    private boolean reconstructionCompletedThisTick;
    private String reconstructionDirection;

    // Crea il gestore con l'assicurazione contro lo tsunami inizialmente disattivata.
    public InsuranceManager(City city, Grid grid)
    {
        this(city, grid, false);
    }

    // Crea il gestore ripristinando lo stato iniziale dell'assicurazione indicato.
    public InsuranceManager(City city, Grid grid, boolean tsunamiInsuranceActive)
    {
        if (city == null)
        {
            throw new IllegalArgumentException("The city cannot be null");
        }

        if (grid == null)
        {
            throw new IllegalArgumentException("The grid cannot be null");
        }

        this.city = city;
        this.grid = grid;
        this.tsunamiInsuranceActive = tsunamiInsuranceActive;
    }

    // Verifica se nella città è presente almeno una banca alimentata.
    public boolean hasBanks()
    {
        return grid.getNumberOfPoweredBanks() > 0;
    }

    /*
     * Non esiste un cooldown temporale:
     * l'assicurazione può essere acquistata/estesa ogni volta
     * che esistono nuovi edifici a rischio non ancora coperti.
     */
    public boolean canBuyTsunamiInsurance()
    {
        return hasBanks() && getTsunamiInsuranceBuildingCount() > 0;
    }

    // Indica se l'assicurazione contro lo tsunami è stata attivata.
    public boolean isTsunamiInsuranceActive()
    {
        return tsunamiInsuranceActive;
    }

    /*
     * Il costo comprende soltanto gli edifici a rischio
     * che non sono già assicurati.
     */
    public int getTsunamiInsuranceCost()
    {
        int baseCost = 0;

        for (Construction construction : getBuildingsNeedingTsunamiCoverage())
        {
            baseCost += getBuildingInsuranceCost(construction.getType());
        }

        return applyBankDiscount(baseCost, grid.getNumberOfPoweredBanks());
    }

    /*
     * Restituisce quanti edifici verrebbero coperti
     * premendo Apply insurance in questo momento.
     */
    public int getTsunamiInsuranceBuildingCount()
    {
        return getBuildingsNeedingTsunamiCoverage().size();
    }

    // Restituisce la percentuale di sconto offerta dalle banche, entro il limite previsto.
    public int getBankDiscountPercentage()
    {
        return Math.min(grid.getNumberOfPoweredBanks() * 5, (int) (MAX_BANK_DISCOUNT * 100));
    }

    // Restituisce quante centrali nucleari non hanno ancora la protezione avanzata contro gli incendi.
    public int getNuclearPlantsNeedingFireProtectionCount()
    {
        return getNuclearPlantsNeedingFireProtection().size();
    }

    // Raccoglie soltanto le centrali nucleari ancora prive di protezione antincendio.
    private List<NuclearPlant> getNuclearPlantsNeedingFireProtection()
    {
        List<NuclearPlant> plants = new ArrayList<>();

        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof NuclearPlant)
            {
                NuclearPlant nuclearPlant = (NuclearPlant) construction;

                if (!nuclearPlant.isFireProtected())
                {
                    plants.add(nuclearPlant);
                }
            }
        }

        return plants;
    }

    // La protezione è acquistabile solo se esistono una banca alimentata e almeno una centrale nucleare non protetta.
    public boolean canBuyNuclearFireProtection()
    {
        return hasBanks() && getNuclearPlantsNeedingFireProtectionCount() > 0;
    }

    // Calcola 2000 euro per ogni centrale da proteggere applicando lo stesso sconto delle altre assicurazioni.
    public int getNuclearFireProtectionCost()
    {
        int baseCost = getNuclearPlantsNeedingFireProtectionCount() * NUCLEAR_FIRE_PROTECTION_COST;
        return applyBankDiscount(baseCost, grid.getNumberOfPoweredBanks());
    }

    // Acquista la protezione per tutte le centrali nucleari che non la possiedono ancora.
    public boolean buyNuclearFireProtection()
    {
        if (!canBuyNuclearFireProtection())
        {
            return false;
        }

        int cost = getNuclearFireProtectionCost();

        if (city.getBudget() < cost)
        {
            return false;
        }

        city.updateBudget(-cost);

        for (NuclearPlant nuclearPlant : getNuclearPlantsNeedingFireProtection())
        {
            nuclearPlant.setFireProtected(true);
        }

        return true;
    }

    /*
     * La prima applicazione assicura gli edifici presenti.
     * Le applicazioni successive coprono soltanto quelli aggiunti dopo.
     */
    public boolean buyTsunamiInsurance()
    {
        if (!canBuyTsunamiInsurance())
        {
            return false;
        }

        int cost = getTsunamiInsuranceCost();

        if (city.getBudget() < cost)
        {
            return false;
        }

        city.updateBudget(-cost);

        insureCurrentlyUncoveredBuildings();

        tsunamiInsuranceActive = true;

        return true;
    }

    // Accoda gli edifici assicurati da ricostruire e riserva le celle della zona colpita.
    public void registerTsunamiDamage(List<ReconstructionEntry> destroyedBuildings, String direction)
    {
        if (!tsunamiInsuranceActive || destroyedBuildings == null)
        {
            return;
        }

        boolean hasCoveredDamage = false;

        for (ReconstructionEntry entry : destroyedBuildings)
        {
            if (entry != null && entry.construction().isTsunamiInsured() && isInsurable(entry.construction().getType()))
            {
                queueForReconstruction(entry);

                hasCoveredDamage = true;
            }
        }

        if (hasCoveredDamage)
        {
            reconstructionDirection = direction;

            reserveTsunamiArea(direction);
        }
    }

    // Un'esplosione può raggiungere un edificio assicurato anche oltre la fascia allagata.
    private void queueForReconstruction(ReconstructionEntry entry)
    {
        if (entry.construction() instanceof Stadium)
        {
            grid.reserveStadiumForReconstruction();
            for (int row = entry.row() - 1; row <= entry.row() + 1; row++)
                for (int column = entry.column() - 1; column <= entry.column() + 1; column++)
                    grid.reserveCellForReconstruction(row, column);
        }
        else grid.reserveCellForReconstruction(entry.row(), entry.column());
        reconstructionQueue.addLast(entry);
    }

    // Avvia la ricostruzione se ci sono edifici in coda e azzera gli esiti del tick precedente.
    public void startTsunamiReconstruction()
    {
        reconstructionRestoredThisTick = false;
        reconstructionCompletedThisTick = false;

        reconstructionActive = !reconstructionQueue.isEmpty();
    }

    // Ripristina fino a cinque edifici assicurati in ordine di coda, conservandone lo stato.
    public void updateReconstruction()
    {
        reconstructionRestoredThisTick = false;
        reconstructionCompletedThisTick = false;

        if (!reconstructionActive)
        {
            return;
        }

        int restored = 0;
        while (restored < BUILDINGS_PER_TICK && !reconstructionQueue.isEmpty())
        {
            ReconstructionEntry entry = reconstructionQueue.removeFirst();
            // Un lotto già occupato non consuma uno dei cinque interventi.
            if (!grid.getCell(entry.row(), entry.column()).isEmpty()) continue;
            grid.restoreReconstructedBuilding(entry.construction(), entry.row(), entry.column());
            restored++;
        }
        reconstructionRestoredThisTick = restored > 0;
        if (reconstructionRestoredThisTick) city.refreshStatistics();

        if (reconstructionQueue.isEmpty())
        {
            finishReconstruction();
            reconstructionCompletedThisTick = true;
        }
    }

    // Applica la copertura contro lo tsunami agli edifici attualmente non assicurati che ne hanno diritto.
    private void insureCurrentlyUncoveredBuildings()
    {
        for (Construction construction : getBuildingsNeedingTsunamiCoverage())
        {
            construction.setTsunamiInsured(true);
        }
    }

    // Raccoglie gli edifici a rischio tsunami che possono essere assicurati e non lo sono ancora.
    private List<Construction> getBuildingsNeedingTsunamiCoverage()
    {
        List<Construction> buildings = new ArrayList<>();

        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            for (int column = 0; column < grid.getNumberOfColumns(); column++)
            {
                Construction construction = grid.getCell(row, column).getConstruction();

                if (needsTsunamiCoverage(construction, row, column) && !buildings.contains(construction))
                {
                    buildings.add(construction);
                }
            }
        }

        return buildings;
    }

    // Verifica se un edificio è assicurabile, a rischio tsunami e ancora privo di copertura.
    private boolean needsTsunamiCoverage(Construction construction, int row, int column)
    {
        return construction != null && !construction.isTsunamiInsured()
                && isAtTsunamiRisk(row, column) && isInsurable(construction.getType());
    }

    // Indica se un edificio assicurato è stato ricostruito durante il tick.
    public boolean wasReconstructionRestoredThisTick()
    {
        return reconstructionRestoredThisTick;
    }

    // Indica se la ricostruzione assicurativa è terminata durante il tick.
    public boolean wasReconstructionCompletedThisTick()
    {
        return reconstructionCompletedThisTick;
    }

    // Restituisce una copia degli edifici ancora in attesa di ricostruzione.
    public List<ReconstructionEntry> getPendingReconstructions()
    {
        return new ArrayList<>(reconstructionQueue);
    }

    // Restituisce la direzione dello tsunami associata alla ricostruzione.
    public String getReconstructionDirection()
    {
        return reconstructionDirection;
    }

    /*
     * Ripristina una ricostruzione salvata.
     * Dopo il caricamento la ricostruzione riprende subito dal prossimo tick.
     */
    public void restorePendingReconstruction(List<ReconstructionEntry> entries, String direction)
    {
        reconstructionQueue.clear();
        grid.releaseAllReconstructionReservations();

        reconstructionDirection = null;
        reconstructionActive = false;
        reconstructionRestoredThisTick = false;
        reconstructionCompletedThisTick = false;

        if (entries == null || entries.isEmpty())
        {
            return;
        }

        for (ReconstructionEntry entry : entries)
        {
            if (entry != null)
            {
                queueForReconstruction(entry);
            }
        }

        if (reconstructionQueue.isEmpty())
        {
            return;
        }

        reconstructionDirection = direction;

        if (direction != null)
        {
            reserveTsunamiArea(direction);
        }

        reconstructionActive = true;
    }

    // Chiude la ricostruzione e rende di nuovo utilizzabili le celle riservate.
    private void finishReconstruction()
    {
        reconstructionActive = false;
        reconstructionDirection = null;
        grid.releaseAllReconstructionReservations();
        grid.expandIfNeeded();
    }

    // Riserva le righe o le colonne colpite in base al lato da cui è arrivato lo tsunami.
    private void reserveTsunamiArea(String direction)
    {
        int depth = Tsunami.ADVANCEMENT_LENGTH;

        if ("UP".equals(direction))
        {
            for (int row = 0; row < depth; row++)
            {
                reserveRow(row);
            }
        }
        else if ("DOWN".equals(direction))
        {
            for (int row = grid.getNumberOfRows() - depth; row < grid.getNumberOfRows(); row++)
            {
                reserveRow(row);
            }
        }
        else if ("LEFT".equals(direction))
        {
            for (int column = 0; column < depth; column++)
            {
                reserveColumn(column);
            }
        }
        else if ("RIGHT".equals(direction))
        {
            for (int column = grid.getNumberOfColumns() - depth; column < grid.getNumberOfColumns(); column++)
            {
                reserveColumn(column);
            }
        }
    }

    // Riserva tutte le celle della riga indicata.
    private void reserveRow(int row)
    {
        for (int column = 0; column < grid.getNumberOfColumns(); column++)
        {
            grid.reserveCellForReconstruction(row, column);
        }
    }

    // Riserva tutte le celle della colonna indicata.
    private void reserveColumn(int column)
    {
        for (int row = 0; row < grid.getNumberOfRows(); row++)
        {
            grid.reserveCellForReconstruction(row, column);
        }
    }

    // Verifica se la cella rientra nella fascia a rischio lungo i bordi della griglia.
    private boolean isAtTsunamiRisk(int row, int column)
    {
        int riskDepth = Tsunami.ADVANCEMENT_LENGTH;

        return row < riskDepth || column < riskDepth || row >= grid.getNumberOfRows() - riskDepth
                || column >= grid.getNumberOfColumns() - riskDepth;
    }

    // Verifica se il tipo di costruzione rientra nella copertura assicurativa.
    private boolean isInsurable(ConstructionType type)
    {
        return type == ConstructionType.PARK || type == ConstructionType.RESIDENTIAL
                || type == ConstructionType.COMMERCIAL || type == ConstructionType.INDUSTRIAL
                || type == ConstructionType.POWER_PLANT || type == ConstructionType.WASTE_TREATMENT_PLANT
                || type == ConstructionType.BANK || type == ConstructionType.CONSTRUCTION_COMPANY
                || type == ConstructionType.POLICE_STATION || type == ConstructionType.FIRE_STATION
                || type == ConstructionType.MILITARY_BASE || type == ConstructionType.PORT
                || type == ConstructionType.CASINO || type == ConstructionType.STADIUM;
    }

    // Restituisce il costo base dell'assicurazione per il tipo di costruzione.
    private int getBuildingInsuranceCost(ConstructionType type)
    {
        return switch (type)
        {
            case PARK -> PARK_COST;
            case RESIDENTIAL -> RESIDENTIAL_COST;
            case COMMERCIAL -> COMMERCIAL_COST;
            case INDUSTRIAL -> INDUSTRIAL_COST;
            case POWER_PLANT -> POWER_PLANT_COST;
            case BANK -> BANK_COST;
            case CONSTRUCTION_COMPANY ->
                    CONSTRUCTION_COMPANY_COST;
            case POLICE_STATION, FIRE_STATION ->
                    POLICE_STATION_COST;
            case WASTE_TREATMENT_PLANT -> WASTE_TREATMENT_COST;
            case PORT -> PORT_COST;
            case CASINO -> CASINO_COST;
            case STADIUM -> STADIUM_COST;
            case MILITARY_BASE -> MILITARY_BASE_COST;
            default -> 0;
        };
    }

    // Applica lo sconto delle banche al costo base e arrotonda il prezzo finale.
    private int applyBankDiscount(int baseCost, int numberOfPoweredBanks)
    {
        double discount = Math.min(numberOfPoweredBanks * BANK_DISCOUNT, MAX_BANK_DISCOUNT);

        return (int) Math.round(baseCost * (1.0 - discount));
    }
}
