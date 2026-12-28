package model;

import java.util.SplittableRandom;

// Ogni azione termina con un gol (maiuscola) o una parata (minuscola).
// H indica SimCity, A l'ospite. Lo stesso copione alimenta campo, quote e risultato.
public record FootballMatch(String opponent, String plays)
{
    public enum Market { RESULT, SCORE, GOALS }

    public enum Score
    {
        ZERO("hah"), HOME_ONE("haH"), AWAY_ONE("ahA"), DRAW("HAh"),
        HOME_TWO("HaH"), AWAY_TWO("AhA"), HOME_EDGE("HAH"), AWAY_EDGE("AHA");

        final String plays;
        public final int home, away;

        Score(String plays)
        {
            this.plays = plays;
            home = (int) plays.chars().filter(c -> c == 'H').count();
            away = (int) plays.chars().filter(c -> c == 'A').count();
        }

        public int pick(Market market)
        {
            return switch (market)
            {
                case RESULT -> 1 + Integer.compare(away, home);
                case SCORE -> ordinal();
                case GOALS -> home + away;
            };
        }

        @Override public String toString() { return home + " – " + away; }
    }

    private static final String[] TEAMS = {"LAballers", "MilanFottBall", "TokyoPlayers"};
    // Pesi percentuali dei punteggi nell'ordine di Score. Ogni riga somma a cento.
    private static final int[][] WEIGHTS = {
            {7, 21, 11, 18, 14, 6, 14, 9},
            {9, 14, 19, 19, 7, 11, 9, 12},
            {6, 17, 15, 20, 10, 9, 13, 10}
    };

    public static String opponent(int round) { return TEAMS[round % TEAMS.length]; }

    public static int probability(int round, Market market, int pick)
    {
        int chance = 0;
        for (Score score : Score.values())
            if (score.pick(market) == pick) chance += WEIGHTS[round % TEAMS.length][score.ordinal()];
        return chance;
    }

    static Score scoreForRoll(int round, int roll)
    {
        for (Score score : Score.values())
        {
            roll -= WEIGHTS[round % TEAMS.length][score.ordinal()];
            if (roll < 0) return score;
        }
        throw new IllegalArgumentException("Invalid match roll");
    }

    static FootballMatch draw(long seed, int round, boolean friendly)
    {
        var random = new SplittableRandom(seed + 2L * round + (friendly ? 1 : 0));
        Score score = scoreForRoll(round, random.nextInt(100));
        return new FootballMatch(opponent(round), score.plays);
    }

    public boolean saved(int play) { return Character.isLowerCase(plays.charAt(play)); }
    public boolean away(int play) { return Character.toUpperCase(plays.charAt(play)) == 'A'; }

    public int goals(int shots)
    {
        int total = 0;
        for (int i = 0; i < Math.min(3, shots); i++) if (!saved(i)) total++;
        return total;
    }

    public int homeGoals(int total)
    {
        int home = 0;
        for (int i = 0; i < 3 && total > 0; i++)
            if (!saved(i))
            {
                if (!away(i)) home++;
                total--;
            }
        return home;
    }

    public Score score()
    {
        for (Score score : Score.values()) if (score.plays.equals(plays)) return score;
        throw new IllegalStateException("Unknown score");
    }

    public boolean homeWins() { return homeGoals(3) * 2 > goals(3); }
}
