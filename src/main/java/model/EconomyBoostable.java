package model;

/* Definisce le operazioni necessarie per applicare
   e rimuovere un bonus economico temporaneo. */
public interface EconomyBoostable
{
    // Applica il bonus percentuale alla produzione economica.
    void applyEconomicBoost(double boost);

    // Rimuove il bonus economico temporaneo.
    void removeEconomicBoost();
}