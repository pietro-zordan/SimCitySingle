package controller;
import model.*;
import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import static org.junit.jupiter.api.Assertions.*;

class ControllerTest {

    /*
     * Implementazione concreta di GameObserver usata solo nei test.
     * Serve per verificare che refreshGameView() venga chiamato.
     */
    private static class TestObserver implements GameObserver {

        private int refreshCount = 0;

        // Registra ogni aggiornamento ricevuto dall'osservatore di prova.
        @Override
        public void refreshGameView() {
            refreshCount++;
        }

        // Restituisce il numero di aggiornamenti ricevuti dall'osservatore.
        public int getRefreshCount() {
            return refreshCount;
        }
    }

    @Test
    void developerBudgetCreditIsRepeatableAndSavedWithoutAdvancingTick()
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), 2500, 0, 0);
        TestObserver observer = new TestObserver();
        game.addObserver(observer);
        assertEquals(10000, game.increaseBudgetForTesting());
        assertEquals(12500, game.getBudget());
        assertEquals(10000, game.increaseBudgetForTesting());
        assertEquals(22500, game.getBudget());
        assertEquals(0, game.getCurrentTick());
        assertEquals(2, observer.getRefreshCount());
        assertEquals(22500, game.createProgress().restoreController().getBudget());
    }

    @Test
    void developerBudgetCreditCannotOverflow()
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), Integer.MAX_VALUE - 500, 0, 0);
        assertEquals(500, game.increaseBudgetForTesting());
        assertEquals(Integer.MAX_VALUE, game.getBudget());
        assertEquals(0, game.increaseBudgetForTesting());
    }

    @Test
    void debugHappinessPenaltyAccumulatesWithoutAdvancingTickAndSurvivesSaving()
    {
        Controller game = new Controller();
        TestObserver observer = new TestObserver();
        game.addObserver(observer);
        int initial = game.getHappiness();
        game.decreaseHappinessForTesting();
        game.decreaseHappinessForTesting();
        assertEquals(initial - 20000, game.getHappiness());
        assertEquals(0, game.getCurrentTick());
        assertEquals(2, observer.getRefreshCount());
        assertEquals(game.getHappiness(), game.createProgress().restoreController().getHappiness());
    }

    @Test
    void cruiseWreckAffectsActualHomesAndRefreshesTheCityOnce()
    {
        Grid grid = new Grid();
        for (int i = 0; i < 10; i++) grid.restoreConstruction(new Residential(), 0, i);
        Controller game = new Controller(grid, new StandardPolicy());
        TestObserver observer = new TestObserver();
        game.addObserver(observer);

        assertEquals(57, game.registerCruiseWreck());
        assertEquals(43, game.getPopulation());
        assertEquals(43, new Controller(grid, new StandardPolicy()).getPopulation());
        assertEquals(10, grid.getOccupiedCellCount());
        assertEquals(1, observer.getRefreshCount());
        assertEquals(0, game.getCurrentTick());

        assertEquals(43, game.registerCruiseWreck());
        assertEquals(0, game.getPopulation());
        assertEquals(0, grid.getOccupiedCellCount());
        assertEquals(0, game.registerCruiseWreck());
        assertEquals(2, observer.getRefreshCount());
    }

    @Test
    void newGameHasNoDemoMailEvenAfterTheSecondTick()
    {
        Controller game = new Controller();
        assertFalse(game.getMailbox().hasMessages());
        game.updateOfOneTick();
        game.updateOfOneTick();
        assertFalse(game.getMailbox().hasMessages());
    }

    @Test
    void loadingOldSavesDropsOnlyTheFourDemoLetters()
    {
        Controller game = new Controller();
        for (int i = 1; i <= 4; i++)
            game.getMailbox().addMessage(new MailMessage("test_message_" + i, "Test", "Test", "Test", 0));
        var warning = new MailMessage("lodge_ufo_warning", "Lodge", "Warning", "Power", 508);
        warning.markRead();
        game.getMailbox().addMessage(warning);
        game.getMailbox().addMessage(new MailMessage("casino_match_0", "Casino", "Match", "Odds", 900));

        Mailbox mail = game.createProgress().restoreController().getMailbox();
        assertEquals(2, mail.getMessageCount());
        assertEquals(1, mail.getUnreadCount());
        assertEquals("lodge_ufo_warning", mail.getMessages().get(0).getId());
        assertTrue(mail.getMessages().get(0).isRead());
        assertEquals("casino_match_0", mail.getMessages().get(1).getId());
    }

    // Verifica che il controller registri e notifichi un nuovo osservatore.
    @Test
    void addObserver() {
        Controller controller = new Controller();
        TestObserver observer = new TestObserver();

        controller.addObserver(observer);
        controller.updateOfOneTick();

        assertEquals(1, observer.getRefreshCount());
    }

    // Verifica che lo stesso osservatore non venga registrato due volte.
    @Test
    void addObserverDoesNotAddSameObserverTwice() {
        Controller controller = new Controller();
        TestObserver observer = new TestObserver();

        controller.addObserver(observer);
        controller.addObserver(observer);
        controller.updateOfOneTick();

        assertEquals(1, observer.getRefreshCount());
    }

    // Verifica il comportamento quando si tenta di aggiungere un osservatore nullo.
    @Test
    void addObserverNull() {
        Controller controller = new Controller();

        assertThrows(NullPointerException.class, () -> controller.addObserver(null));
    }

    // Verifica che un osservatore rimosso non riceva più notifiche.
    @Test
    void removeObserver() {
        Controller controller = new Controller();
        TestObserver observer = new TestObserver();

        controller.addObserver(observer);
        controller.removeObserver(observer);
        controller.updateOfOneTick();

        assertEquals(0, observer.getRefreshCount());
    }

    // Verifica il piazzamento di una costruzione attraverso il controller.
    @Test
    void placeConstruction() {
        Controller controller = new Controller();
        TestObserver observer = new TestObserver();

        controller.addObserver(observer);

        Controller.CellState state = controller.placeConstruction(ConstructionType.ROAD, 0, 0);

        assertFalse(state.empty());
        assertEquals(ConstructionType.ROAD, state.type());
        assertEquals(1, observer.getRefreshCount());
    }

    @Test
    void developerShortcutRemovesOnlyTheTargetRoadAndRefreshesItsNeighbours()
    {
        Grid grid = new Grid();
        grid.placeConstruction(new Road(), 2, 2);
        grid.placeConstruction(new Road(), 2, 3);
        Park park = new Park();
        grid.placeConstruction(park, 1, 2);
        Controller game = new Controller(grid, new StandardPolicy(), 1000, 0, 0);
        TestObserver observer = new TestObserver();
        game.addObserver(observer);
        assertThrows(IllegalStateException.class, () -> game.removeConstruction(2, 2));
        assertFalse(game.destroyRoad(-1, 2));
        assertFalse(game.destroyRoad(1, 2));
        assertFalse(game.destroyRoad(0, 0));
        assertTrue(park.isRoadConnected());
        assertTrue(game.destroyRoad(2, 2));
        assertFalse(game.destroyRoad(2, 2));
        assertFalse(park.isRoadConnected());
        assertSame(park, grid.getCell(1, 2).getConstruction());
        assertEquals(ConstructionType.ROAD, game.getCellState(2, 3).type());
        assertEquals(1000, game.getBudget());
        assertEquals(1, observer.getRefreshCount());
        assertTrue(game.createProgress().restoreGrid().getCell(2, 2).isEmpty());
    }

    // Verifica la rimozione di una costruzione attraverso il controller.
    @Test
    void removeConstruction() {
        Controller controller = new Controller();
        controller.placeConstruction(ConstructionType.ROAD, 0, 1);
        controller.placeConstruction(ConstructionType.PARK, 0, 0);

        // Registriamo l'observer per tracciare la rimozione
        TestObserver observer = new TestObserver();
        controller.addObserver(observer);

        // Rimozione del PARK
        controller.removeConstruction(0, 0);

        Controller.CellState state = controller.getCellState(0, 0);

        assertTrue(state.empty());
        assertEquals(1, observer.getRefreshCount());
    }

    // Verifica l'avanzamento del tick attraverso il controller.
    @Test
    void updateOfOneTick() {
        Controller controller = new Controller();
        TestObserver observer = new TestObserver();

        controller.addObserver(observer);

        int initialTick = controller.getCurrentTick();

        controller.updateOfOneTick();

        assertEquals(initialTick + 1, controller.getCurrentTick());
        assertEquals(1, observer.getRefreshCount());
    }

    @Test
    void missileWarningArrivesOnceTwentyTicksBeforeUnlockAndSurvivesSaving()
    {
        Controller game = new Controller(new Grid(), new StandardPolicy(), 100000, 328, 0);
        game.updateOfOneTick();
        assertEquals(329, game.getCurrentTick());
        assertFalse(game.getMailbox().hasMessages());

        game.updateOfOneTick();
        assertEquals(1, game.getMailbox().getUnreadCount());
        var message = game.getMailbox().getMessages().get(0);
        assertEquals(330, message.getReceivedTick());
        assertEquals(Events.MissileAttack.UNLOCK_TICK, message.getReceivedTick() + 20);
        assertTrue(message.getBody().contains("Tensions are rising with neighboring states."));
        Controller restored = game.createProgress().restoreController();
        assertEquals(1, restored.getMailbox().getUnreadCount());
        assertTrue(restored.getMailbox().markAsRead(message.getId()));
        restored.updateOfOneTick();
        assertEquals(1, restored.getMailbox().getMessageCount());
        assertEquals(0, restored.createProgress().restoreController().getMailbox().getUnreadCount());
    }

    /** Verifica la consegna al tick 508, la scelta e il salvataggio della posta. */
    @Test
    void lodgeWarningArrivesAt508OnlyForMembersAndSurvivesSaving() {
        Controller member = new Controller(new Grid(), new StandardPolicy(), 2500, 507, 0);
        assertTrue(member.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        assertFalse(member.getMailbox().hasMessages());

        member.updateOfOneTick();

        assertEquals(508, member.getCurrentTick());
        assertEquals(1, member.getMailbox().getMessages().size());
        assertEquals("lodge_ufo_warning", member.getMailbox().getMessages().get(0).getId());
        assertEquals(508, member.getMailbox().getMessages().get(0).getReceivedTick());
        assertEquals(1, member.createProgress().restoreController().getMailbox().getMessages().size());

        Controller nonMember = new Controller(new Grid(), new StandardPolicy(), 2500, 507, 0);
        assertTrue(nonMember.chooseFreemasonry(FreemasonryChoice.DECLINED));
        nonMember.updateOfOneTick();
        assertFalse(nonMember.getMailbox().hasMessages());
    }

    // Verifica la disponibilità del cambio di politica.
    @Test
    void canChangePolicy() {
        Controller controller = new Controller();

        // Inizialmente non è possibile cambiare policy
        assertFalse(controller.canChangePolicy());

        // Avanza di 11 turni: la policy non deve essere ancora modificabile
        for (int i = 0; i < 11; i++) {
            controller.updateOfOneTick();
            assertFalse(controller.canChangePolicy());
        }

        // Al 12° turno la policy diventa finalmente modificabile
        controller.updateOfOneTick();
        assertTrue(controller.canChangePolicy());
    }

    // Verifica il cambio della politica attiva.
    @Test
    void changePolicy() {
        Controller controller = new Controller();
        // 1. Facciamo passare 12 turni per abilitare il cambio policy
        for (int i = 0; i < 12; i++) {
            controller.updateOfOneTick();
        }
        // 2. Registriamo l'observer solo ora per tracciare unicamente la notifica di cambio policy
        TestObserver observer = new TestObserver();
        controller.addObserver(observer);
        // 3. Cambiamo policy usando un PolicyType diverso da quello iniziale (StandardPolicy)
        boolean changed = controller.changePolicy(policies.PolicyType.INDUSTRIAL);

        assertTrue(changed);
        assertEquals(1, observer.getRefreshCount());
    }

    // Verifica il calcolo dei tick rimanenti prima del cambio di politica.
    @Test
    void getTicksToPolicyChange() {
        Controller controller = new Controller();

        assertEquals(12, controller.getTicksToPolicyChange());
    }

    // Verifica il nome della politica attualmente applicata.
    @Test
    void getCurrentPolicyName() {
        Controller controller = new Controller();

        assertEquals(new StandardPolicy().getName(), controller.getCurrentPolicyName());
    }

    // Verifica il tick corrente restituito dal controller.
    @Test
    void getCurrentTick() {
        Controller controller = new Controller();

        assertEquals(0, controller.getCurrentTick());
    }

    // Verifica il costo di piazzamento restituito dal controller.
    @Test
    void getPlacementCost() {
        Controller controller = new Controller();

        int cost = controller.getPlacementCost(ConstructionType.ROAD);

        assertTrue(cost <= 0);
    }

    // Verifica la direzione dello tsunami attivo restituita dal controller.
    @Test
    void getActiveTsunamiDirection() {
        Controller controller = new Controller();

        assertNull(controller.getActiveTsunamiDirection());
    }

    // Verifica la lunghezza di avanzamento dello tsunami attivo.
    @Test
    void getActiveTsunamiAdvancementLength() {
        Controller controller = new Controller();

        assertEquals(0, controller.getActiveTsunamiAdvancementLength());
    }

    // Verifica la creazione dei dati di salvataggio.
    @Test
    void createProgress() {
        Controller controller = new Controller();

        assertNotNull(controller.createProgress());
    }

    @Test
    void failedTickCheckpointRestoresBudgetTickAndConstructions()
    {
        Controller game = new Controller();
        var checkpoint = game.createTickCheckpoint();
        game.placeConstruction(ConstructionType.ROAD, 0, 1);
        game.updateOfOneTick();
        Controller restored = game.restoreTickCheckpoint(checkpoint);
        assertEquals(0, restored.getCurrentTick());
        assertEquals(2500, restored.getBudget());
        assertTrue(restored.getCellState(0, 1).empty());
    }

    // La stima del deficit non deve acquistare realmente l'impianto.
    @Test
    void wasteTreatmentDeficitPreviewDoesNotChangeBudget()
    {
        Controller controller = new Controller();
        int budget = controller.getBudget();
        int maintenance = controller.getMaintenance();
        long expectedBalance = (long) controller.getEconomy() - maintenance - 160;

        assertEquals(expectedBalance, controller.getProjectedWasteTreatmentBalance());
        assertTrue(controller.getProjectedWasteTreatmentBalance() < 0);
        assertEquals(budget, controller.getBudget());
        assertEquals(maintenance, controller.getMaintenance());
    }

    // Verifica il tipo dell'evento attivo restituito dal controller.
    @Test
    void getActiveEventType() {
        Controller controller = new Controller();

        assertNull(controller.getActiveEventType());
    }
}
