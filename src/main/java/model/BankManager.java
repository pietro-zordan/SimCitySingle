package model;

/*
 * Gestisce la logica finanziaria legata alle banche:
 * prestiti, cooldown, debiti e restituzione automatica.
 */
public class BankManager
{
    private static final int BANK_UNLOCK_TICK = 30;
    private static final int LOAN_DURATION = 3;
    private static final double LOAN_MULTIPLIER = 1.5;
    private static final int LOAN_INTERVAL = 15;
    private static final int BASE_LOAN_AMOUNT = 1000;

    private final City city;
    private final Grid grid;

    private int lastLoanTick = -LOAN_INTERVAL;
    private boolean loanActive;
    private int loanAmount;
    private int loanStartTick;
    private int remainingDebt;

    // Inizializza il gestore dei prestiti della città.
    public BankManager(City city, Grid grid)
    {
        if (city == null)
        {
            throw new IllegalArgumentException("The city cannot be null");
        }

        if (grid == null)
        {
            throw new IllegalArgumentException("The grid cannot be null");
        }

        this.city = city;
        this.grid = grid;
    }

    // Aggiorna lo stato dei prestiti e prova a ripagare il debito.
    public void update(int currentTick)
    {
        checkLoanRepayment(currentTick);
    }

    // Verifica se è stato raggiunto il tick di sblocco della banca.
    public boolean canPlaceBank(int currentTick)
    {
        return currentTick >= BANK_UNLOCK_TICK;
    }

    // Controlla lo sblocco della banca, la presenza di una banca alimentata e l'attesa dall'ultimo prestito.
    public boolean canRequestLoan(int currentTick)
    {
        int passedTicks = currentTick - lastLoanTick;

        return canPlaceBank(currentTick) && grid.getNumberOfPoweredBanks() > 0 && passedTicks >= LOAN_INTERVAL;
    }

    // Accredita l'importo richiesto e registra il tick dal quale decorre il termine di restituzione.
    public boolean requestLoan(int amount, int currentTick)
    {
        if (!canRequestLoan(currentTick) || amount <= 0 || amount > getMaxLoanAmount())
        {
            return false;
        }

        city.updateBudget(amount);

        loanAmount = amount;
        loanStartTick = currentTick;
        lastLoanTick = currentTick;
        loanActive = true;

        return true;
    }

    // Calcola il limite del prestito in base al numero di banche alimentate.
    public int getMaxLoanAmount()
    {
        return BASE_LOAN_AMOUNT * grid.getNumberOfPoweredBanks();
    }

    // Ripristina lo stato finanziario salvato della banca.
    public void restoreState(int lastLoanTick, boolean loanActive, int loanAmount, int loanStartTick, int remainingDebt)
    {
        this.lastLoanTick = lastLoanTick;
        this.loanActive = loanActive;
        this.loanAmount = loanAmount;
        this.loanStartTick = loanStartTick;
        this.remainingDebt = remainingDebt;
    }

    // Restituisce il tick dell'ultima richiesta di prestito.
    public int getLastLoanTick()
    {
        return lastLoanTick;
    }

    // Indica se è attivo un prestito.
    public boolean isLoanActive()
    {
        return loanActive;
    }

    // Restituisce l'importo del prestito registrato.
    public int getLoanAmount()
    {
        return loanAmount;
    }

    // Restituisce il tick di inizio del prestito.
    public int getLoanStartTick()
    {
        return loanStartTick;
    }

    // Restituisce il debito ancora da rimborsare.
    public int getRemainingDebt()
    {
        return remainingDebt;
    }

    // Controlla la scadenza del prestito e gestisce il rimborso del debito.
    private void checkLoanRepayment(int currentTick)
    {
        // Dopo tre tick il prestito diventa debito da restituire.
        if (loanActive && currentTick - loanStartTick >= LOAN_DURATION)
        {
            remainingDebt += (int) Math.round(loanAmount * LOAN_MULTIPLIER);

            loanActive = false;
            loanAmount = 0;
        }

        // Alla scadenza la banca addebita l'intero debito, anche con saldo negativo.
        // Conserva l'eventuale residuo solo se si raggiunge il limite numerico del budget.
        if (remainingDebt > 0)
        {
            int payment = (int) Math.min(remainingDebt, (long) city.getBudget() - Integer.MIN_VALUE);

            city.updateBudgetAllowNegative(-payment);
            remainingDebt -= payment;
        }
    }
}
