package GUI;

import model.ExplosionInfo;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

// I danni sono già decisi dalla griglia. Qui si calcola solo quando mostrarli.
final class BlastChain
{
    record Ignition(ExplosionInfo hit, int start) { }

    static int ring(ExplosionInfo source, int row, int column)
    {
        return Math.max(Math.abs(source.getRow() - row), Math.abs(source.getColumn() - column));
    }

    // Lo stadio occupa nove celle. Basta che il fronte ne tocchi una per avviare il crollo.
    static Ignition firstStadiumHit(List<Ignition> chain, int delay)
    {
        ExplosionInfo.StadiumHit target = null;
        for (var ignition : chain)
            if (ignition.hit().stadiumHit() != null) target = ignition.hit().stadiumHit();
        if (target == null) return null;
        Ignition first = null;
        for (var ignition : chain)
        {
            var hit = ignition.hit();
            int distance = ring(hit, target.row(), target.column()) - 1;
            int contact = ignition.start() + distance * delay;
            if (distance <= hit.getRadius() && (first == null || contact < first.start()))
                first = new Ignition(hit.withStadiumHit(target, distance), contact);
        }
        return first;
    }

    // Estrae dalla coda solo le centrali raggiunte dalla prima onda o dalle sue diramazioni.
    // La prima onda che arriva in una cella precede sempre i percorsi più lunghi.
    static List<Ignition> take(ExplosionInfo first, Collection<ExplosionInfo> pending, int delay)
    {
        var result = new ArrayList<Ignition>();
        var arrivals = new PriorityQueue<>(Comparator.comparingInt(Ignition::start));
        arrivals.add(new Ignition(first, 0));
        while (!arrivals.isEmpty())
        {
            Ignition ignition = arrivals.remove();
            ExplosionInfo source = ignition.hit();
            if (source != first && !pending.remove(source)) continue;
            result.add(ignition);
            if (!source.isNuclear()) continue;
            for (ExplosionInfo next : pending)
            {
                if (!next.isNuclear()) continue;
                int distance = ring(source, next.getRow(), next.getColumn());
                if (distance <= source.getRadius())
                    arrivals.add(new Ignition(next, ignition.start() + distance * delay));
            }
        }
        return result;
    }
}
