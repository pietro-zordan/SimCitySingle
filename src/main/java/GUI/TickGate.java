package GUI;

// Usato solo dal thread JavaFX: un click accettato occupa calcolo, refresh e cooldown.
final class TickGate
{
    static final int COOLDOWN_MILLIS = 250;
    private boolean busy;

    boolean tryStart()
    {
        if (busy)
        {
            return false;
        }
        busy = true;
        return true;
    }

    boolean isBusy()
    {
        return busy;
    }

    void finishCooldown()
    {
        busy = false;
    }
}
