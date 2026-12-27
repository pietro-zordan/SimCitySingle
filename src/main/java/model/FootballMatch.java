package model;

// Il tabellone, i giocatori e i festeggiamenti leggono lo stesso risultato.
// Nei tre gironi ciascuna avversaria può vincere, pareggiare o perdere.
public record FootballMatch(String opponent, boolean redStarts, boolean lastShotSaved)
{
    private static final String[] TEAMS = {"LAballers", "MilanFottBall", "TokyoPlayers"};
    private enum Result { WIN, DRAW, LOSS }
    private static final Result[] RESULTS = {
            Result.WIN, Result.DRAW, Result.LOSS,
            Result.DRAW, Result.LOSS, Result.WIN,
            Result.LOSS, Result.WIN, Result.DRAW
    };
    private static final FootballMatch[] GAMES = new FootballMatch[RESULTS.length];

    static
    {
        for (int i = 0; i < GAMES.length; i++)
        {
            boolean draw = RESULTS[i] == Result.DRAW;
            boolean awayKicksOff = RESULTS[i] == Result.LOSS || draw && i % 2 == 1;
            GAMES[i] = new FootballMatch(TEAMS[i % TEAMS.length], awayKicksOff, draw);
        }
    }

    public static FootballMatch at(int fixture) { return GAMES[fixture % GAMES.length]; }

    public int homeGoals(int total) { return redStarts ? total / 2 : (total + 1) / 2; }
    public boolean homeWins() { return !lastShotSaved && !redStarts; }
}
