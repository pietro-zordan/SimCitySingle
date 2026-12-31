package model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

// La griglia e la sua vista usano celle diverse, ma lo stesso criterio di raggiungibilità.
public final class FreightRoutes
{
    public static final int MIN_ROADS = 4;

    private FreightRoutes() { }

    // Dal molo visita ogni rete adiacente. Conserva per ciascun prodotto il percorso
    // più breve, nell'ordine seguito dal camion: negozio, strade, porto.
    public static <C> Map<Product, List<C>> find(C port, Function<C, List<C>> neighbors,
            Predicate<C> road, BiPredicate<C, C> connected, Function<C, Product> shop, Predicate<C> access)
    {
        var routes = new EnumMap<Product, List<C>>(Product.class);
        for (C gate : neighbors.apply(port))
        {
            if (!road.test(gate)) continue;
            var queue = new ArrayDeque<C>();
            var towardPort = new HashMap<C, C>();
            var local = new EnumMap<Product, List<C>>(Product.class);
            queue.add(gate);
            towardPort.put(gate, port);
            while (!queue.isEmpty())
            {
                C here = queue.removeFirst();
                for (C next : neighbors.apply(here))
                {
                    if (road.test(next))
                    {
                        if (!towardPort.containsKey(next) && connected.test(here, next))
                        {
                            towardPort.put(next, here);
                            queue.addLast(next);
                        }
                        continue;
                    }
                    // Servono due accessi distinti per poter imboccare una corsia.
                    Product product = shop.apply(next);
                    if (product == null || here.equals(gate) || local.containsKey(product) || !access.test(here))
                        continue;
                    var path = new ArrayList<C>();
                    path.add(next);
                    for (C cell = here; cell != null; cell = towardPort.get(cell)) path.add(cell);
                    local.put(product, List.copyOf(path));
                }
            }
            if (towardPort.size() < MIN_ROADS) continue;
            local.forEach((product, path) -> routes.merge(product, path,
                    (a, b) -> a.size() <= b.size() ? a : b));
        }
        return routes;
    }
}
