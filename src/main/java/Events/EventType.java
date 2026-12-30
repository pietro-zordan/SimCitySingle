package Events;

/* Elenca i tipi di evento disponibili
   e associa a ciascuno il nome mostrato all'utente. */
public enum EventType
{
    HACKER_ATTACK("Hacker attack"),
    ENERGY_CRISIS("Energy crisis"),
    FIRE("Fire"),
    STRIKE("Strike"),
    TSUNAMI("Tsunami"),
    ECONOMIC_BOOM("Economic boom"),
    MISSILE_ATTACK("Missile Attack"),
    // ENEMY_INVASION("Invasione nemica"),
    EARTHQUAKE("Earth Quake");

    private final String displayName;

    // Associa al tipo di evento il suo nome visualizzato.
    EventType(String displayName)
    {
        this.displayName = displayName;
    }

    // Restituisce il nome dell'evento mostrato all'utente.
    public String getDisplayName()
    {
        return displayName;
    }
}