package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

// Un solo magazzino e una sola quota di arrivi per tutti i porti della città.
public final class PortTrade
{
    public static final int REWARD = 500;
    private static final int MAX_ARRIVALS = 3;
    private static final int WINDOW = 3;

    public record Order(Map<Product, Integer> items)
    {
        public Order
        {
            items = Map.copyOf(items);
            if (items.isEmpty() || items.values().stream().anyMatch(n -> n != 10 && n != 20 && n != 30))
                throw new IllegalArgumentException("Invalid cargo order");
        }
    }

    public record State(Map<Product, Long> stock, List<Integer> arrivals) { }

    private final EnumMap<Product, Long> stock = new EnumMap<>(Product.class);
    private final List<Integer> arrivals = new ArrayList<>();
    long stockOf(Product product) { return stock.getOrDefault(product, 0L); }

    void produce(Commercial shop)
    {
        stock.merge(shop.getProduct(), (long) Commercial.UNITS_PER_TICK, Long::sum);
    }

    // La finestra comprende il tick corrente e i due precedenti. Conta anche le navi in coda.
    Order approach(Port port, int tick)
    {
        if (port.cargo().waiting() != null) return null;
        arrivals.removeIf(arrival -> arrival <= tick - WINDOW);
        if (arrivals.size() >= MAX_ARRIVALS) return null;

        var random = ThreadLocalRandom.current();
        var products = new ArrayList<>(List.of(Product.values()));
        Collections.shuffle(products, random);
        int types = random.nextInt(1, products.size() + 1);
        var items = new EnumMap<Product, Integer>(Product.class);
        for (int i = 0; i < types; i++)
        {
            items.put(products.get(i), 10 * random.nextInt(1, 4));
        }
        Order order = new Order(items);
        port.enqueue(order);
        arrivals.add(tick);
        return order;
    }

    // È la stessa nave soltanto se coincide l'ordine in testa, anche con due liste merci uguali.
    boolean deliver(Port port, Order order, City city)
    {
        if (order == null || order != port.cargo().first() || port.cargo().paid()) return false;
        // Verifica l'intero carico prima di prelevare il primo pezzo.
        for (var item : order.items.entrySet())
        {
            if (stockOf(item.getKey()) < item.getValue()) return false;
        }
        for (var item : order.items.entrySet())
        {
            stock.put(item.getKey(), stockOf(item.getKey()) - item.getValue());
        }
        city.updateBudget(REWARD);
        port.markPaid();
        return true;
    }

    State save() { return new State(Map.copyOf(stock), List.copyOf(arrivals)); }

    void restore(State state)
    {
        if (state == null) return;
        stock.clear();
        stock.putAll(state.stock);
        arrivals.clear();
        arrivals.addAll(state.arrivals);
    }
}
