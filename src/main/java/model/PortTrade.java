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
    private static final Map<Integer, Integer> REWARDS = Map.of(30, 500, 50, 800, 100, 1000);
    private static final List<Integer> TOTALS = REWARDS.keySet().stream().sorted().toList();
    public static final int CAPACITY_PER_PRODUCT = 150;
    private static final int MAX_ARRIVALS = 3;
    private static final int WINDOW = 12;

    public record Order(Map<Product, Integer> items)
    {
        public Order
        {
            if (items.isEmpty() || items.values().stream().anyMatch(n -> n <= 0 || n > 100 || n % 10 != 0))
                throw new IllegalArgumentException("Invalid cargo order");

            int total = items.values().stream().mapToInt(Integer::intValue).sum();
            if (!REWARDS.containsKey(total))
            {
                // Nei vecchi salvataggi ogni voce valeva 10, 20 o 30 pezzi.
                // Mantiene gli stessi prodotti e completa il primo taglio utile.
                if (items.values().stream().anyMatch(n -> n > 30))
                    throw new IllegalArgumentException("Invalid cargo total");
                int target = TOTALS.stream().filter(n -> n > total).findFirst().orElseThrow();
                var adjusted = new EnumMap<Product, Integer>(items);
                adjusted.merge(adjusted.keySet().iterator().next(), target - total, Integer::sum);
                items = adjusted;
            }
            items = Map.copyOf(items);
        }

        public int total()
        {
            return items.values().stream().mapToInt(Integer::intValue).sum();
        }

        public int reward()
        {
            return REWARDS.get(total());
        }
    }

    public record State(Map<Product, Long> stock, List<Integer> arrivals) { }

    private final EnumMap<Product, Long> stock = new EnumMap<>(Product.class);
    private final List<Integer> arrivals = new ArrayList<>();
    long stockOf(Product product) { return stock.getOrDefault(product, 0L); }

    void produce(Commercial shop)
    {
        Product product = shop.getProduct();
        // I vecchi salvataggi possono superare il limite. Le scorte restano vendibili.
        if (stockOf(product) >= CAPACITY_PER_PRODUCT) return;
        if (shop.produceUnit()) stock.merge(product, 1L, Long::sum);
    }

    // La finestra comprende il tick corrente e gli undici precedenti. Conta anche le navi in coda.
    Order approach(Port port, int tick)
    {
        if (port.cargo().waiting() != null) return null;
        arrivals.removeIf(arrival -> arrival <= tick - WINDOW);
        if (arrivals.size() >= MAX_ARRIVALS) return null;

        var random = ThreadLocalRandom.current();
        // Prima scegliamo il totale, poi dividiamo i lotti da 10 tra uno o più prodotti.
        int lots = TOTALS.get(random.nextInt(TOTALS.size())) / 10;
        var products = new ArrayList<>(List.of(Product.values()));
        Collections.shuffle(products, random);
        int types = random.nextInt(1, products.size() + 1);
        var items = new EnumMap<Product, Integer>(Product.class);
        for (int i = 0; i < types; i++)
        {
            items.put(products.get(i), 10);
        }
        for (int i = types; i < lots; i++)
        {
            items.merge(products.get(random.nextInt(types)), 10, Integer::sum);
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
        city.updateBudget(order.reward());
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
