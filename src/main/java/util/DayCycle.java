package util;

// Momenti della giornata condivisi dal cielo e dall'audio, in frazioni di un ciclo.
public final class DayCycle
{
    public static final double SECONDS = 300;
    public static final double DAWN = 0.10;
    public static final double DAY = 0.21;
    public static final double LATE_DAY = 0.50;
    public static final double SUNSET = 0.64;
    public static final double NIGHT = 0.77;

    private DayCycle() { }
}
