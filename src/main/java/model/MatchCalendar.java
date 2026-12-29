package model;

import util.DayCycle;

// Il calendario usa il tempo di gioco, indipendente da Next Tick e dal tempo passato nel menu.
public final class MatchCalendar
{
    static final double EVENING = (DayCycle.SUNSET - DayCycle.DAWN) * DayCycle.SECONDS + 8;
    // La prima luce precede di 30 secondi l'alba usata come origine dell'orologio.
    static final double BET_WINDOW = EVENING + (DayCycle.DAWN - DayCycle.DAWN_START) * DayCycle.SECONDS;
    static final double WEEK = 7 * DayCycle.SECONDS;
    public static final double DURATION = 48;
    private double seconds;
    private long season = java.util.concurrent.ThreadLocalRandom.current().nextLong();
    private FootballMatch current;
    private int currentRound;
    private boolean exhibition;
    private FootballBet ticket;
    // Come skippedRound, zero indica che nessuna giornata è stata rimborsata.
    private int refundedRound;
    private int paidMatchRound;
    private int stadiumGeneration;
    public int refundedRound() { return refundedRound; }
    public int paidMatchRound() { return paidMatchRound; }
    public void restorePaidMatchRound(int round) { paidMatchRound = Math.max(0, round); }
    public boolean refunded(int round) { return round >= 0 && refundedRound == round + 1; }

    public long season() { return season; }

    public int stadiumGeneration() { return stadiumGeneration; }

    public void restoreStadiumGeneration(int generation)
    {
        stadiumGeneration = Math.max(0, generation);
        current = null;
    }

    // Mantiene gli identificativi delle vecchie partite, ma non li riutilizza nel nuovo stadio.
    public String invitation(int round)
    {
        return stadiumGeneration == 0 ? FootballBet.invitation(round)
                : "casino_match_" + stadiumGeneration + "_" + round;
    }

    private String resultId(int round)
    {
        return stadiumGeneration == 0 ? "casino_result_" + round
                : "casino_result_" + stadiumGeneration + "_" + round;
    }

    private long footballSeed()
    {
        // Il calendario degli altri eventi del casinò continua a usare il seme originale.
        return season ^ (stadiumGeneration * 0x9E3779B97F4A7C15L);
    }

    public boolean hasStadiumHistory()
    {
        return firstKickoff != 0 || friendlies != 0 || ticket != null;
    }

    // Da chiamare dopo aver rimborsato o regolato l'eventuale schedina rimasta.
    // L'orologio della città non viene azzerato.
    public void resetStadium()
    {
        firstKickoff = 0;
        friendlyStart = 0;
        friendlies = 0;
        skippedRound = 0;
        refundedRound = 0;
        paidMatchRound = 0;
        ticket = null;
        current = null;
        currentRound = 0;
        exhibition = false;
        stadiumGeneration++;
    }
    public FootballBet ticket() { return ticket; }

    public void restoreSeason(Long seed, FootballBet bet, int refundedRound)
    {
        this.refundedRound = refundedRound;
        if (seed != null) season = seed;
        ticket = bet;
        current = null;
    }

    // Il seme salvato impedisce di cambiare l'esito ricaricando. Le amichevoli hanno estrazioni separate.
    public FootballMatch game()
    {
        int round = fixture();
        boolean friendly = friendlyEvening();
        if (current == null || round != currentRound || friendly != exhibition)
        {
            currentRound = round;
            exhibition = friendly;
            current = FootballMatch.draw(footballSeed(), round, friendly);
        }
        return current;
    }

    public double kickoff(int round) { return firstKickoff + round * WEEK; }

    public int openRound()
    {
        if (firstKickoff == 0) return -1;
        int round = seconds < firstKickoff ? 0 : (int) ((seconds - firstKickoff) / WEEK) + 1;
        return seconds >= kickoff(round) - BET_WINDOW ? round : -1;
    }

    public void bet(City city, int round, FootballMatch.Market market, int pick, int stake)
    {
        if (round < 0 || openRound() != round) throw new IllegalStateException("Scommesse chiuse");
        if (ticket != null || refunded(round)) throw new IllegalStateException("Puntata già registrata");
        if (stake <= 0 || stake > city.getBudget()) throw new IllegalArgumentException("Importo non disponibile");
        int odds = FootballBet.odds(round, market, pick);
        city.updateBudget(-stake);
        ticket = new FootballBet(round, market, pick, stake, odds);
    }

    // Biglietti della giornata ufficiale: un solo incasso al calcio d'inizio.
    // Le amichevoli non generano ricavi; il conteggio non dipende dal risultato né dalle scommesse.
    public int claimMatchRevenue(City city, boolean stadiumOpen)
    {
        if (firstKickoff == 0 || seconds < firstKickoff) return 0;
        int round = (int) ((seconds - firstKickoff) / WEEK) + 1;
        double age = seconds - kickoff(round - 1);
        if (round <= paidMatchRound || age >= DURATION) return 0;
        paidMatchRound = round;
        if (!stadiumOpen) return 0;
        int reward = (int) Math.min(Stadium.MATCH_REVENUE, Integer.MAX_VALUE - (long) city.getBudget());
        city.credit(reward);
        return reward;
    }

    // Regola una sola volta, anche con Next Tick o se l'animazione non è visibile.
    public MailMessage settle(City city, boolean stadiumOpen, int tick)
    {
        if (ticket == null) return null;
        int round = ticket.round();
        double start = kickoff(round);
        boolean refund = !stadiumOpen && seconds < start + DURATION && skippedRound != round + 1;
        if (!refund && seconds < start + DURATION && skippedRound != round + 1) return null;
        var score = FootballMatch.draw(footballSeed(), round, false).score();
        boolean won = score.pick(ticket.market()) == ticket.pick();
        long paid = refund ? ticket.stake() : won ? ticket.payout() : 0;
        if (refund)
        {
            refundedRound = round + 1;
            // Una gara interrotta non riparte se lo stadio torna disponibile.
            if (seconds >= start) skippedRound = round + 1;
        }
        long credited = Math.min(paid, Integer.MAX_VALUE - (long) city.getBudget());
        String subject = refund ? "Puntata rimborsata" : won ? "Scommessa vinta" : "Scommessa persa";
        String result = refund
                ? (seconds < start ? "Stadio non disponibile prima del calcio d’inizio."
                        : "Partita interrotta: stadio non disponibile.")
                : "SimCity   " + score + "   " + FootballMatch.opponent(round);
        String body = result + "\n\nPronostico   " + ticket.label() + "\nPuntata   " + ticket.stake()
                + " €\nAccredito   " + credited + " €";
        if (credited < paid) body += "\nRaggiunto il saldo massimo della città.";
        city.credit(credited);
        ticket = null;
        return new MailMessage(resultId(round), "Casinò Venezia", subject, body, tick);
    }
    private double firstKickoff;
    private double friendlyStart;
    private int friendlies;
    private int skippedRound;
    private static final double EVENING_HOLD = DURATION + 16;

    public double seconds() { return seconds; }
    public double firstKickoff() { return firstKickoff; }

    public double friendlyStart() { return friendlyStart; }
    public int friendlies() { return friendlies; }

    public int skippedRound() { return skippedRound; }

    public void restore(double elapsed, double kickoff, double friendly, int count, int skipped)
    {
        seconds = Double.isFinite(elapsed) && elapsed > 0 ? elapsed : 0;
        firstKickoff = Double.isFinite(kickoff) && kickoff >= EVENING ? kickoff : 0;
        skippedRound = skipped;
        if (count > 0 && (friendly == -1 || friendly >= 0 && friendly <= seconds))
        {
            friendlies = count;
            friendlyStart = friendly;
        }
    }

    // Il primo stadio finito fissa la serata per tutta la città, anche se se ne costruiscono altri.
    public void update(double time, boolean stadiumOpen)
    {
        seconds = time;
        if (firstKickoff == 0 && stadiumOpen)
        {
            firstKickoff = time - time % DayCycle.SECONDS + EVENING;
            if (firstKickoff < time) firstKickoff += DayCycle.SECONDS;
        }
    }

    // Raggiunge il prossimo calcio d'inizio ufficiale senza modificare la cadenza.
    // Una puntata della gara precedente rimane disponibile per il normale regolamento.
    public boolean jumpToMatchEvening(boolean stadiumOpen)
    {
        if (!stadiumOpen) return false;
        update(seconds, true);
        int round = seconds < firstKickoff ? 0 : (int) ((seconds - firstKickoff) / WEEK) + 1;
        if (refunded(round)) round++;
        friendlyStart = -1;
        double target = Math.max(seconds, kickoff(round) - 35);
        update(target, true);
        return openRound() == round;
    }

    // L'amichevole non tocca la data di apertura né la cadenza delle partite ufficiali.
    public boolean startFriendly(boolean stadiumOpen)
    {
        if (!stadiumOpen || matchTime() >= 0) return false;
        friendlyStart = seconds;
        friendlies++;
        return true;
    }

    private boolean friendlyEvening()
    {
        if (friendlies == 0 || friendlyStart < 0 || seconds - friendlyStart >= EVENING_HOLD) return false;
        // Il calcio d'inizio ufficiale ha la precedenza anche se l'amichevole è partita da poco.
        return firstKickoff == 0 || seconds < firstKickoff || seconds - (seconds - firstKickoff) % WEEK < friendlyStart;
    }

    public boolean friendlyActive() { return friendlyEvening() && seconds - friendlyStart < DURATION; }

    // Solo astri, colori e sottofondo passano alla sera. Il meteo e gli altri timer continuano.
    public double skyTime()
    {
        if (!friendlyEvening()) return seconds;
        double age = seconds - friendlyStart;
        double t = Math.min(1, Math.min(age / 1.4, (EVENING_HOLD - age) / 2.5));
        return seconds + (EVENING - friendlyStart % DayCycle.SECONDS) * t * t * (3 - 2 * t);
    }

    // Saltare la partita non cambia la data della prossima giornata di campionato.
    public void skipMatch()
    {
        if (friendlyActive()) friendlyStart = -1;
        else if (matchTime() >= 0) skippedRound = fixture() + 1;
    }

    // -1 fra due partite. Caricando a gara iniziata si riparte dalla stessa azione.
    public double matchTime()
    {
        if (friendlyActive()) return seconds - friendlyStart;
        if (firstKickoff == 0 || seconds < firstKickoff) return -1;
        if (skippedRound == fixture() + 1) return -1;
        double elapsed = (seconds - firstKickoff) % WEEK;
        return elapsed < DURATION ? elapsed : -1;
    }

    public double sinceWhistle()
    {
        if (friendlyEvening()) return seconds - friendlyStart - DURATION;
        if (firstKickoff == 0 || seconds < firstKickoff) return -1;
        return (seconds - firstKickoff) % WEEK - DURATION;
    }

    public int fixture()
    {
        if (friendlyEvening()) return friendlies - 1;
        return firstKickoff == 0 ? 0 : (int) ((seconds - firstKickoff) / WEEK);
    }

    public String status()
    {
        if (firstKickoff == 0 || matchTime() >= 0) return "";
        double next = firstKickoff;
        if (seconds >= next) next += WEEK * (1 + Math.floor((seconds - next) / WEEK));
        long days = (long) (next / DayCycle.SECONDS) - (long) (seconds / DayCycle.SECONDS);
        if (days == 0) return "Partita stasera";
        if (days == 1) return "Partita domani sera";
        return "Partita tra " + days + " giorni";
    }
}
