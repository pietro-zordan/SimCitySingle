package GUI;

// Usato solo dal thread JavaFX: un click accettato occupa calcolo, refresh e cooldown.
final class TickGate
{
    static final int COOLDOWN_MILLIS = 250;
    static final int LONG_PRESS_TICKS = 5;
    private boolean busy;
    private int remaining;

    boolean tryStart(int ticks)
    {
        if (busy)
        {
            return false;
        }
        remaining = ticks - 1;
        busy = true;
        return true;
    }

    boolean isBusy()
    {
        return busy;
    }

    void cancelSequence()
    {
        remaining = 0;
    }

    // Restituisce una sola volta i turni residui della stessa pressione.
    int finishCooldown()
    {
        busy = false;
        int next = remaining;
        remaining = 0;
        return next;
    }
}
