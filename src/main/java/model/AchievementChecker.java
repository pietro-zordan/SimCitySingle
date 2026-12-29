package model;

import Events.EventType;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/* Centralizza tutte le condizioni di sblocco degli achievement.
   Le altre classi comunicano cosa è successo, senza decidere quale achievement sbloccare. */
public class AchievementChecker
{
    private final AchievementManager achievementManager;

    private boolean energyCrisisTracked;
    private boolean energyCrisisFailed;
    private boolean energyCrisisHadResidential;
    private final Set<Residential> energyCrisisResidentials = new HashSet<>();

    // Crea il verificatore degli obiettivi associandolo al relativo gestore.
    public AchievementChecker(AchievementManager achievementManager)
    {
        this.achievementManager = Objects.requireNonNull(achievementManager, "Achievement manager cannot be null");
    }

    /* Controlla gli achievement ricavabili dallo stato corrente del gioco.
       Grid e Simulation sono già disponibili per regole future che ne avranno bisogno. */
    public void checkState(City city, Grid grid, Simulation simulation)
    {
        Objects.requireNonNull(city, "City cannot be null");

        Objects.requireNonNull(grid, "Grid cannot be null");

        Objects.requireNonNull(simulation, "Simulation cannot be null");

        checkPopulation(city);
        checkBudget(city);
        checkMetropolis(grid);

        EventType activeEventType = simulation.getActiveEventType();

        checkNotToday(simulation, activeEventType);

        checkPowerThrough(grid, activeEventType);
    }

    /* Riceve il piazzamento riuscito di una costruzione e valuta
       gli achievement collegati a questo tipo di azione. */
    public void onConstructionPlaced(ConstructionType type)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Construction type cannot be null");
        }

        if (type == ConstructionType.NUCLEAR_PLANT && !achievementManager.isUnlocked(Achievement.FIRST_NUCLEAR_PLANT))
        {
            achievementManager.unlock(Achievement.FIRST_NUCLEAR_PLANT);
        }
    }

    // Controlla se è stato raggiunto il traguardo della popolazione.
    private void checkPopulation(City city)
    {
        if (city.getGlobalPopulation() >= 1000 && !achievementManager.isUnlocked(Achievement.FIRST_1000_INHABITANTS))
        {
            achievementManager.unlock(Achievement.FIRST_1000_INHABITANTS);
        }
    }

    // Controlla se il bilancio ha raggiunto il traguardo economico.
    private void checkBudget(City city)
    {
        if (city.getBudget() >= 50000 && !achievementManager.isUnlocked(Achievement.A_LOT_OF_MONEY))
        {
            achievementManager.unlock(Achievement.A_LOT_OF_MONEY);
        }
    }

    // Verifica l'obiettivo associato alla demolizione di una centrale nucleare da parte del giocatore.
    public void onConstructionRemovedByPlayer(ConstructionType type)
    {
        if (type == ConstructionType.NUCLEAR_PLANT && !achievementManager.isUnlocked(Achievement.WHY_WOULD_YOU_DO_THAT))
        {
            achievementManager.unlock(Achievement.WHY_WOULD_YOU_DO_THAT);
        }
    }

    // Verifica l'obiettivo legato all'espansione della griglia.
    public void checkMetropolis(Grid grid)
    {
        Objects.requireNonNull(grid, "Grid cannot be null");

        boolean expanded = grid.getNumberOfRows() > 20 || grid.getNumberOfColumns() > 20;

        if (expanded && !achievementManager.isUnlocked(Achievement.METROPOLIS))
        {
            achievementManager.unlock(Achievement.METROPOLIS);
        }
    }

    // Sblocca l'obiettivo quando il sistema di difesa intercetta il missile dell'evento attivo.
    private void checkNotToday(Simulation simulation, EventType activeEventType)
    {
        if (activeEventType == EventType.MISSILE_ATTACK
                && simulation.isActiveMissileIntercepted() && !achievementManager.isUnlocked(Achievement.NOT_TODAY))
        {
            achievementManager.unlock(Achievement.NOT_TODAY);
        }
    }

    // Segue la popolazione delle case durante la crisi energetica per valutare lo sblocco dell'obiettivo.
    private void checkPowerThrough(Grid grid, EventType activeEventType)
    {
        boolean energyCrisisActive = activeEventType == EventType.ENERGY_CRISIS;

        if (energyCrisisActive)
        {
            if (!energyCrisisTracked)
            {
                energyCrisisTracked = true;
                energyCrisisFailed = false;
                energyCrisisResidentials.clear();

                addCurrentResidentials(grid);

                energyCrisisHadResidential = !energyCrisisResidentials.isEmpty();
            }
            else
            {
                addCurrentResidentials(grid);
            }

            if (hasResidentialReachedZeroPopulation())
            {
                energyCrisisFailed = true;
            }

            return;
        }

        if (!energyCrisisTracked)
        {
            return;
        }

        if (hasResidentialReachedZeroPopulation())
        {
            energyCrisisFailed = true;
        }

        if (energyCrisisHadResidential && !energyCrisisFailed
                && !achievementManager.isUnlocked(Achievement.POWER_THROUGH))
        {
            achievementManager.unlock(Achievement.POWER_THROUGH);
        }

        resetEnergyCrisisTracking();
    }

    // Aggiunge le case presenti in griglia all'insieme di quelle monitorate durante la crisi.
    private void addCurrentResidentials(Grid grid)
    {
        for (Construction construction : grid.getConstructions())
        {
            if (construction instanceof Residential)
            {
                energyCrisisResidentials.add((Residential) construction);
            }
        }
    }

    // Verifica se una delle residenze monitorate durante la crisi energetica ha perso tutta la popolazione.
    private boolean hasResidentialReachedZeroPopulation()
    {
        for (Residential residential : energyCrisisResidentials)
        {
            if (residential.getPopulation() <= 0)
            {
                return true;
            }
        }

        return false;
    }

    // Elimina i dati della crisi appena valutata prima di iniziare a monitorarne un'altra.
    private void resetEnergyCrisisTracking()
    {
        energyCrisisTracked = false;
        energyCrisisFailed = false;
        energyCrisisHadResidential = false;
        energyCrisisResidentials.clear();
    }

    // Le coordinate permettono di ritrovare le case nella griglia ricostruita dal checkpoint.
    public record State(boolean tracked, boolean failed, boolean hadResidential,
                        Set<EnergyManager.Position> residentials) { }

    public State saveState(Grid grid)
    {
        Set<EnergyManager.Position> positions = new HashSet<>();
        if (energyCrisisTracked)
        {
            for (int row = 0; row < grid.getNumberOfRows(); row++)
                for (int column = 0; column < grid.getNumberOfColumns(); column++)
                    if (grid.getCell(row, column).getConstruction() instanceof Residential residential
                            && energyCrisisResidentials.contains(residential))
                        positions.add(new EnergyManager.Position(row, column));
        }
        return new State(energyCrisisTracked, energyCrisisFailed || hasResidentialReachedZeroPopulation(),
                energyCrisisHadResidential, Set.copyOf(positions));
    }

    public void restoreState(State state, Grid grid)
    {
        resetEnergyCrisisTracking();
        energyCrisisTracked = state.tracked();
        energyCrisisFailed = state.failed();
        energyCrisisHadResidential = state.hadResidential();
        for (EnergyManager.Position position : state.residentials())
        {
            if (grid.getCell(position.row(), position.column()).getConstruction() instanceof Residential residential)
                energyCrisisResidentials.add(residential);
        }
    }

    // Sblocca l'obiettivo associato all'accettazione dell'invito alla loggia.
    public void onFreemasonryChoice(FreemasonryChoice choice)
    {
        if (choice == FreemasonryChoice.ACCEPTED && !achievementManager.isUnlocked(Achievement.ILLUMINATED))
        {
            achievementManager.unlock(Achievement.ILLUMINATED);
        }
    }



}
