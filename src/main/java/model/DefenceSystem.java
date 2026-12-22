package model;

public interface DefenceSystem
{
    // Verifica se il sistema di difesa può rimuovere un'attività criminale al tick indicato.
    boolean canRemoveCriminalActivity(int currentTick);

    // Registra il tick in cui è stata rimossa un'attività criminale.
    void registerCriminalActivityRemoval(int currentTick);
}
