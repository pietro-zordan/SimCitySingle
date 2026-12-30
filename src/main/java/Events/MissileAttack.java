package Events;

import model.City;
import model.Grid;
import model.MissileDefense;

import java.util.Random;

public class MissileAttack extends Event
{
    private final Grid grid;
    private final MissileDefense missileDefense;
    public static final int UNLOCK_TICK = 350;
    private static final int TICK_DURATION = 1;
    private static final int HAPPINESS_DECREASE = 800;

    private int targetRow;
    private int targetColumn;
    private boolean intercepted;
    private boolean aimed;

    // Inizializza l'attacco e memorizza la griglia e il sistema di difesa.
    public MissileAttack(City city, Grid grid, MissileDefense missileDefense)
    {
        super(TICK_DURATION, city, UNLOCK_TICK);

        this.grid = grid;
        this.missileDefense = missileDefense;
        launchNumber = 8; //8
    }

    // Solo per la scorciatoia di prova. Il lancio normale mantiene sorteggio e intercettazione.
    public static MissileAttack atStadium(City city, Grid grid)
    {
        var center = grid.stadiumCenter();
        if (center == null || !grid.hasStadium()) return null;
        MissileAttack missile = new MissileAttack(city, grid, null);
        missile.aimed = true;
        missile.targetRow = center.getRow();
        missile.targetColumn = center.getColumn();
        return missile;
    }

    // Identifica l'evento come attacco missilistico.
    @Override
    public EventType getType()
    {
        return EventType.MISSILE_ATTACK;
    }

    // Non applica ulteriori effetti durante il tick: l'impatto è già gestito da start().
    @Override
    public void updateOfOneTick()
    {
    }

    // Sceglie il bersaglio e applica i danni solo se la difesa non intercetta il missile.
    @Override
    public void start()
    {
        if (!aimed)
        {
            Random random = new Random();
            targetRow = random.nextInt(grid.getNumberOfRows());
            targetColumn = random.nextInt(grid.getNumberOfColumns());
        }

        intercepted = missileDefense != null && missileDefense.absorbMissile();

        if (!intercepted)
        {
            grid.destroyArea(targetRow, targetColumn, 1);

            city.refreshStatistics();
            city.decreaseGlobalHappiness(HAPPINESS_DECREASE);
        }
    }

    // Il danno e il consumo dello scudo sono già stati salvati.
    public void restoreImpact(int row, int column, boolean intercepted)
    {
        targetRow = row;
        targetColumn = column;
        this.intercepted = intercepted;
    }

    // Restituisce la riga del bersaglio del missile.
    public int getTargetRow()
    {
        return targetRow;
    }

    // Restituisce la colonna del bersaglio del missile.
    public int getTargetColumn()
    {
        return targetColumn;
    }

    // Indica se la difesa ha assorbito il missile lanciato da questo evento.
    public boolean isIntercepted()
    {
        return intercepted;
    }
}
