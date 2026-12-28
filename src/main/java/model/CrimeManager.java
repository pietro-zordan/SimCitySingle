package model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class CrimeManager {
    private static final double CRIME_ECONOMY_FACTOR = 0.00008;
    private static final double MAX_CRIME_PROBABILITY = 0.25;
    private static final int CRIME_UNLOCK_TICK = 50;
    private static final double DISGUISE_PROBABILITY = 0.30;

    private final Random random;
    private final City city;
    private final Grid grid;

    private int removedCriminalActivities;
    private int removedTerroristicGroups;
    private int removedTerroristicGroupsByMilitary;
    private boolean lastActivityDisguised;

    // Crea il gestore della criminalità usando la città e la griglia della simulazione.
    public CrimeManager(City city, Grid grid) {
        this(city, grid, new Random());
    }

    // Permette ai test di controllare le estrazioni senza modificare le probabilità di gioco.
    CrimeManager(City city, Grid grid, Random random) {
        if (city == null) {
            throw new IllegalArgumentException("The city cannot be null");
        }

        if (grid == null) {
            throw new IllegalArgumentException("The grid cannot be null");
        }

        this.city = city;
        this.grid = grid;
        this.random = random;
    }

    // Il rischio aggiuntivo resta visibile anche nelle città già al limite del 25%.
    static double crimeProbability(int economy, int casinos) {
        double base = Math.min(economy * CRIME_ECONOMY_FACTOR, MAX_CRIME_PROBABILITY);
        return Math.min(0.40, base + 0.05 * casinos);
    }

    public boolean tryToCreateCriminalActivity(int currentTick) {
        if (currentTick < CRIME_UNLOCK_TICK) {
            return false;
        }

        double probability = crimeProbability(city.getGlobalEconomy(), grid.activeCasinos());

        if (random.nextDouble() < probability) {
            return placeCriminalActivity(currentTick);
        }

        return false;
    }

    // Piazza una nuova attività criminale in una cella costruibile scelta casualmente, ma mai prima del tick 50.
    public boolean placeCriminalActivity(int currentTick) {
        if (currentTick < CRIME_UNLOCK_TICK) {
            return false;
        }

        CriminalActivity criminalActivity = (CriminalActivity) ConstructionFactory.create(ConstructionType.CRIMINAL_ACTIVITY);
        List<Cell> buildableCells = grid.getPoweredThreatCells(criminalActivity);

        // Grid ha già escluso l'ultima cella e le zone senza alimentazione.
        if (buildableCells.isEmpty()) {
            return false;
        }

        int randomIndex = random.nextInt(buildableCells.size());
        Cell randomCell = buildableCells.get(randomIndex);
        criminalActivity.setCreationTick(currentTick);
        tryToDisguise(criminalActivity);

        if (!grid.placePoweredThreat(criminalActivity, randomCell)) return false;
        lastActivityDisguised = criminalActivity.isDisguised();
        city.refreshStatistics();

        return true;
    }

    // Indica se l'ultima attività effettivamente piazzata deve restare nascosta.
    boolean wasLastActivityDisguised() {
        return lastActivityDisguised;
    }

    // Conta quante stazioni di polizia alimentate sono presenti nella città.
    public int getNumOfPoliceStation() {
        int numOfPoliceStation = 0;

        for (Construction construction : grid.getConstructions()) {
            if (construction instanceof PoliceStation && construction.isPowered()) {
                numOfPoliceStation++;
            }
        }

        return numOfPoliceStation;
    }

    // Restituisce quante minacce possono essere rimosse nello stesso momento: una per ogni stazione alimentata.
    public int getMaxRemoval() {
        return getNumOfPoliceStation();
    }

    // Cerca le attività criminali che hanno già superato il tempo minimo prima della rimozione da parte della polizia.
    private List<Cell> getCriminalActivities(int currentTick) {
        List<Cell> criminalActivities = new ArrayList<>();

        for (int row = 0; row < grid.getNumberOfRows(); row++) {
            for (int column = 0; column < grid.getNumberOfColumns(); column++) {
                Cell cell = grid.getCell(row, column);

                if (!cell.isEmpty() && cell.getConstruction() instanceof CriminalActivity) {
                    CriminalActivity criminalActivity = (CriminalActivity) cell.getConstruction();

                    if (criminalActivity.canBeRemovedByPolice(currentTick)) {
                        criminalActivities.add(cell);
                    }
                }
            }
        }

        return criminalActivities;
    }

    // Crea l'elenco delle minacce eliminabili: attività criminali valide e gruppi terroristici con almeno 5 tick di vita.
    private List<Cell> getPoliceTargets(int currentTick) {
        List<Cell> policeTargets = new ArrayList<>(getCriminalActivities(currentTick));

        for (int row = 0; row < grid.getNumberOfRows(); row++) {
            for (int column = 0; column < grid.getNumberOfColumns(); column++) {
                Cell cell = grid.getCell(row, column);

                if (!cell.isEmpty() && cell.getConstruction() instanceof TerroristicGroup) {
                    TerroristicGroup terroristicGroup = (TerroristicGroup) cell.getConstruction();

                    if (terroristicGroup.canBeRemovedByPolice()) {
                        policeTargets.add(cell);
                    }
                }
            }
        }

        return policeTargets;
    }

    // Restituisce soltanto i gruppi terroristici che una base militare può già eliminare.
    private List<Cell> getMilitaryTargets() {
        List<Cell> militaryTargets = new ArrayList<>();

        for (int row = 0; row < grid.getNumberOfRows(); row++) {
            for (int column = 0; column < grid.getNumberOfColumns(); column++) {
                Cell cell = grid.getCell(row, column);

                if (!cell.isEmpty() && cell.getConstruction() instanceof TerroristicGroup) {
                    TerroristicGroup terroristicGroup = (TerroristicGroup) cell.getConstruction();

                    if (terroristicGroup.canBeRemovedByMilitaryBase()) {
                        militaryTargets.add(cell);
                    }
                }
            }
        }

        return militaryTargets;
    }

    // La base militare elimina esclusivamente un gruppo terroristico disponibile.
    private boolean destroyMilitaryTarget() {
        List<Cell> militaryTargets = getMilitaryTargets();

        if (militaryTargets.isEmpty()) {
            return false;
        }

        int randomIndex = random.nextInt(militaryTargets.size());
        Cell targetCell = militaryTargets.get(randomIndex);

        grid.removeConstruction(targetCell.getRow(), targetCell.getColumn());

        removedTerroristicGroups++;
        removedTerroristicGroupsByMilitary++;
        return true;
    }

    // Elimina casualmente una sola attività criminale tra quelle che possono già essere rimosse.
    public boolean destroyCriminalActivity(int currentTick) {
        List<Cell> criminalActivities = getCriminalActivities(currentTick);

        if (criminalActivities.isEmpty()) {
            return false;
        }

        int randomIndex = random.nextInt(criminalActivities.size());
        Cell criminalCell = criminalActivities.get(randomIndex);
        grid.removeConstruction(criminalCell.getRow(), criminalCell.getColumn());

        return true;
    }

    // Sceglie casualmente una minaccia tra criminalità e terrorismo e memorizza quale tipo è stato rimosso.
    private boolean destroyPoliceTarget(int currentTick) {
        List<Cell> policeTargets = getPoliceTargets(currentTick);

        if (policeTargets.isEmpty()) {
            return false;
        }

        int randomIndex = random.nextInt(policeTargets.size());
        Cell targetCell = policeTargets.get(randomIndex);
        Construction target = targetCell.getConstruction();

        if (target instanceof TerroristicGroup) {
            removedTerroristicGroups++;
        } else if (target instanceof CriminalActivity) {
            removedCriminalActivities++;
        }

        grid.removeConstruction(targetCell.getRow(), targetCell.getColumn());

        return true;
    }

    // Fa agire prima la polizia e poi le basi militari disponibili.
    // La polizia può colpire criminali o terroristi; la base militare soltanto terroristi.
    public int tryToDestroyCriminalActivities(int currentTick) {
        int removed = 0;
        removedCriminalActivities = 0;
        removedTerroristicGroups = 0;
        removedTerroristicGroupsByMilitary = 0;

        List<Construction> constructions = new ArrayList<>(grid.getConstructions());

        for (Construction construction : constructions) {
            if (construction instanceof PoliceStation) {
                PoliceStation policeStation = (PoliceStation) construction;

                if (policeStation.isPowered() && policeStation.canRemoveCriminalActivity(currentTick)
                        && destroyPoliceTarget(currentTick)) {
                    policeStation.registerCriminalActivityRemoval(currentTick);
                    removed++;
                }
            }
        }

        constructions = new ArrayList<>(grid.getConstructions());

        for (Construction construction : constructions) {
            if (construction instanceof MilitaryBase) {
                MilitaryBase militaryBase = (MilitaryBase) construction;

                if (militaryBase.isPowered() && militaryBase.canRemoveCriminalActivity(currentTick)
                        && destroyMilitaryTarget()) {
                    militaryBase.registerCriminalActivityRemoval(currentTick);
                    removed++;
                }
            }
        }

        return removed;
    }

    // Restituisce il numero di attività criminali rimosse durante l'ultimo aggiornamento.
    public int getRemovedCriminalActivities() {
        return removedCriminalActivities;
    }

    // Restituisce il numero di gruppi terroristici rimossi durante l'ultimo aggiornamento.
    public int getRemovedTerroristicGroups() {
        return removedTerroristicGroups;
    }

    // Restituisce il numero di gruppi terroristici rimossi dalle basi militari durante l'ultimo aggiornamento.
    public int getRemovedTerroristicGroupsByMilitary() {
        return removedTerroristicGroupsByMilitary;
    }

    // Decide se camuffare l'attività criminale e quale aspetto assegnarle.
    private void tryToDisguise(CriminalActivity criminalActivity)
    {
        if (CriminalActivity.DISGUISE_ENABLED && random.nextDouble() < DISGUISE_PROBABILITY)
        {
            if (random.nextBoolean())
            {
                criminalActivity.disguiseAs(ConstructionType.COMMERCIAL);
            }
            else
            {
                criminalActivity.disguiseAs(ConstructionType.INDUSTRIAL);
            }
        }
    }


}
