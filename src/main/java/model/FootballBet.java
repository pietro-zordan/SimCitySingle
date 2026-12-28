package model;

import model.FootballMatch.Market;

// Una sola schedina per partita ufficiale. La quota resta quella accettata al momento della puntata.
public record FootballBet(int round, Market market, int pick, int stake, int odds)
{
    public static String invitation(int round) { return "casino_match_" + round; }

    public static int odds(int round, Market market, int pick)
    {
        int probability = FootballMatch.probability(round, market, pick);
        if (probability <= 0) throw new IllegalArgumentException("Pronostico non valido");
        return 9500 / probability;
    }

    public static String label(Market market, int pick)
    {
        return switch (market)
        {
            case RESULT -> new String[]{"1 · SimCity", "X · Pareggio", "2 · Ospiti"}[pick];
            case SCORE -> FootballMatch.Score.values()[pick].toString();
            case GOALS -> pick + " gol";
        };
    }

    public long payout() { return (long) stake * odds / 100; }
    public String label() { return label(market, pick); }
}
