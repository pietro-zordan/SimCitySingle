package model;

/*
 * Rappresenta il sistema di difesa missilistica globale della città.
 * Non occupa una cella della griglia: viene acquistato come potenziamento
 * e può assorbire fino a tre impatti prima di richiedere una riparazione.
 */
public class MissileDefense
{
    public static final int UNLOCK_TICK = 198;
    public static final int PURCHASE_COST = 20000;
    public static final int REPAIR_COST = 300;
    public static final int MAX_HITS = 3;

    private boolean purchased;
    private int hitsRemaining = MAX_HITS;

    // Indica se la difesa antimissile è stata acquistata.
    public boolean isPurchased()
    {
        return purchased;
    }

    // Restituisce il numero di colpi che la difesa può ancora assorbire.
    public int getHitsRemaining()
    {
        return hitsRemaining;
    }

    // Indica se la difesa è stata acquistata e dispone ancora di almeno un punto di resistenza.
    public boolean isActive()
    {
        return purchased && hitsRemaining > 0;
    }

    // Attiva la difesa antimissile se non è già stata acquistata.
    public boolean purchase()
    {
        if (purchased)
        {
            return false;
        }

        purchased = true;
        hitsRemaining = MAX_HITS;
        return true;
    }

    // Restituisce true soltanto quando il missile viene realmente intercettato.
    public boolean absorbMissile()
    {
        if (!isActive())
        {
            return false;
        }

        hitsRemaining--;
        return true;
    }

    // Ripara un singolo punto di resistenza: anche da 0 il sistema torna operativo.
    public boolean repairOneHit()
    {
        if (!purchased || hitsRemaining >= MAX_HITS)
        {
            return false;
        }

        hitsRemaining++;
        return true;
    }

    // Ripristina tutti i punti di resistenza se la difesa è stata acquistata ed è danneggiata.
    public boolean repairAllHits()
    {
        if (!purchased || hitsRemaining >= MAX_HITS)
        {
            return false;
        }

        hitsRemaining = MAX_HITS;
        return true;
    }

    // Carica lo stato della difesa e limita i punti di resistenza all'intervallo ammesso.
    public void restoreState(boolean purchased, int hitsRemaining)
    {
        this.purchased = purchased;

        if (!purchased)
        {
            this.hitsRemaining = MAX_HITS;
            return;
        }

        int cappedHits = Math.min(MAX_HITS, hitsRemaining);
        this.hitsRemaining = Math.max(0, cappedHits);
    }
}
