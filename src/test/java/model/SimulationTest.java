package model;

import Events.Event;
import Events.Fire;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import policies.Policy;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SimulationTest {

    @Mock
    private City city;

    @Mock
    private Grid grid;

    @Mock
    private Policy policy;

    @Mock
    private Event event;

    private Simulation simulation;

    // Prepara gli oggetti della simulazione prima di ciascun test.
    @BeforeEach
    void setUp() {
        // Inizializza una simulazione a tick 0[cite: 33]
        simulation = new Simulation(city, grid);
    }

    @Test
    void seaMonsterHasOneWinningDrawOutOfOneHundred()
    {
        simulation = new Simulation(city, grid, 400, 0);
        var random = mock(java.util.Random.class);
        int hits = 0;
        for (int draw = 0; draw < 100; draw++)
        {
            when(random.nextInt(100)).thenReturn(draw);
            if (simulation.rollSeaMonster(random)) hits++;
        }
        assertEquals(1, hits);
        verify(random, times(100)).nextInt(100);
        assertFalse(simulation.seaMonsterThisTick());
    }

    @Test
    void disablingTheMonsterSkipsEveryDrawUntilReenabled()
    {
        simulation = new Simulation(city, grid, 400, 0);
        var random = mock(java.util.Random.class);
        simulation.setSeaMonsterDisabled(true);
        for (int i = 0; i < 1000; i++) assertFalse(simulation.rollSeaMonster(random));
        verifyNoInteractions(random);

        simulation.setSeaMonsterDisabled(false);
        when(random.nextInt(100)).thenReturn(0);
        assertTrue(simulation.rollSeaMonster(random));
    }

    @Test
    void firePreventsEvenAWinningMonsterDraw()
    {
        simulation = new Simulation(city, grid, 400, 0);
        var fire = mock(Fire.class);
        when(fire.canBeChosen(400)).thenReturn(true);
        when(fire.canStart()).thenReturn(true);
        simulation.startEvent(fire);
        var random = mock(java.util.Random.class);
        assertFalse(simulation.rollSeaMonster(random));
        verifyNoInteractions(random);
    }

    @Test
    void monsterUnlocksAt400AndWaitsFiftyTicksAfterAnEncounter()
    {
        var random = mock(java.util.Random.class);
        var early = new Simulation(city, grid, 399, 0);
        assertFalse(early.rollSeaMonster(random));
        var cooling = new Simulation(city, grid, 449, 0);
        cooling.restoreLastSeaMonsterTick(400);
        assertFalse(cooling.rollSeaMonster(random));
        verifyNoInteractions(random);

        when(random.nextInt(100)).thenReturn(0);
        var first = new Simulation(city, grid, 400, 0);
        assertTrue(first.rollSeaMonster(random));
        first.registerSeaMonsterEncounter();
        assertEquals(400, first.getLastSeaMonsterTick());
        assertFalse(first.rollSeaMonster(random));
        var ready = new Simulation(city, grid, 450, 0);
        ready.restoreLastSeaMonsterTick(400);
        assertTrue(ready.rollSeaMonster(random));
    }

    @Test
    void rainBlocksRandomFiresButLeavesOtherEventsAlone()
    {
        var fire = mock(Fire.class);
        simulation.setRaining(true);
        simulation.startEvent(fire);
        verifyNoInteractions(fire);

        when(event.canBeChosen(0)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        simulation.startEvent(event);
        verify(event).start();
        simulation.setRaining(false);
        simulation.setRaining(true);
        assertTrue(simulation.isEventActive());
        verify(event, never()).end();
    }

    // Verifica che il cambio di politica venga rifiutato prima dell'intervallo previsto.
    @Test
    void testCanChangePolicy_TooEarly_ReturnsFalse() {
        // Al tick 0, non sono passati i 12 tick necessari (POLICY_CHANGE_INTERVAL)[cite: 33]
        assertFalse(simulation.canChangePolicy());
        assertEquals(12, simulation.getTicksToPolicyChange());
    }

    // Verifica che ogni demolizione torni disponibile dieci tick dopo l'utilizzo.
    @Test
    void demolitionCapacityReturnsTenTicksAfterEachUse() {
        when(grid.getNumberOfPoweredCC()).thenReturn(1);

        Simulation afterOneTick = new Simulation(city, grid, 50, 0);
        afterOneTick.restoreRemovalState(List.of(49));
        assertEquals(0, afterOneTick.getAvailableRemovals());

        Simulation beforeTenTicks = new Simulation(city, grid, 58, 0);
        beforeTenTicks.restoreRemovalState(List.of(49));
        assertEquals(0, beforeTenTicks.getAvailableRemovals());

        Simulation afterTenTicks = new Simulation(city, grid, 59, 0);
        afterTenTicks.restoreRemovalState(List.of(49));
        assertEquals(1, afterTenTicks.getAvailableRemovals());

        when(grid.getNumberOfPoweredCC()).thenReturn(2);
        Simulation staggered = new Simulation(city, grid, 50, 0);
        staggered.restoreRemovalState(List.of(40, 45));
        assertEquals(1, staggered.getAvailableRemovals());

        Simulation bothReady = new Simulation(city, grid, 55, 0);
        bothReady.restoreRemovalState(List.of(40, 45));
        assertEquals(2, bothReady.getAvailableRemovals());
    }

    // Verifica la comparsa dell'invito al tick 500 e l'impossibilità di modificare la scelta.
    @Test
    void invitationStartsAtTick500AndChoiceCannotBeChanged() {
        Simulation before = new Simulation(city, grid, 499, 0);
        Simulation at500 = new Simulation(city, grid, 500, 0);

        assertFalse(before.isFreemasonryInvitationPending());
        assertFalse(before.chooseFreemasonry(FreemasonryChoice.ACCEPTED));

        // Evita di estrarre un evento casuale sulla griglia simulata durante il passaggio al tick 500.
        when(event.canBeChosen(499)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        before.startEvent(event);
        before.updateOfOneTick();
        assertEquals(500, before.getCurrentTick());
        assertTrue(before.isFreemasonryInvitationPending());
        assertTrue(at500.isFreemasonryInvitationPending());
        clearInvocations(city);
        assertThrows(IllegalStateException.class, at500::updateOfOneTick);
        verify(city, never()).updateOfOneTick();

        assertTrue(at500.chooseFreemasonry(FreemasonryChoice.DECLINED));
        assertEquals(FreemasonryChoice.DECLINED, at500.getFreemasonryChoice());
        assertFalse(at500.isFreemasonryInvitationPending());
        assertFalse(at500.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
    }

    @Test
    void disabledUfoLeavesEventsRunningThroughTick512()
    {
        Simulation member = new Simulation(city, grid, 506, 0);
        member.restoreFreemasonryChoice(FreemasonryChoice.ACCEPTED);
        when(event.canBeChosen(506)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        member.startEvent(event);
        assertTrue(member.isEventActive());

        member.updateOfOneTick();
        assertEquals(507, member.getCurrentTick());
        verify(event).updateOfOneTick();

        for (int tick = 508; tick <= 512; tick++)
        {
            member.updateOfOneTick();
            assertEquals(tick, member.getCurrentTick());
            assertTrue(member.isEventActive());
            assertFalse(member.isUfoScheduled());
        }

        verify(event, never()).end();
        verify(event, times(6)).updateOfOneTick();

        Simulation anotherMember = new Simulation(city, grid, 508, 0);
        anotherMember.restoreFreemasonryChoice(FreemasonryChoice.ACCEPTED);
        Event ordinaryEvent = mock(Event.class);
        when(ordinaryEvent.canBeChosen(508)).thenReturn(true);
        when(ordinaryEvent.canStart()).thenReturn(true);
        anotherMember.startEvent(ordinaryEvent);
        assertTrue(anotherMember.isEventActive());
    }

    // Verifica che la loggia rimossa possa ricomparire al tick successivo.
    @Test
    void removedMasonicLodgeReturnsOnNextTick()
    {
        Grid actualGrid = new Grid();
        actualGrid.placeConstruction(new Road(), 0, 0);
        Simulation invited = new Simulation(city, actualGrid, 500, 0);

        assertTrue(invited.chooseFreemasonry(FreemasonryChoice.ACCEPTED));
        assertInstanceOf(MasonicLodge.class, actualGrid.getCell(0, 1).getConstruction());

        actualGrid.removeConstruction(0, 1);
        invited.tryToPlaceMasonicLodge();
        assertTrue(actualGrid.getCell(0, 1).isEmpty());

        when(event.canBeChosen(500)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        invited.startEvent(event);
        invited.updateOfOneTick();

        assertEquals(501, invited.getCurrentTick());
        assertInstanceOf(MasonicLodge.class, actualGrid.getCell(0, 1).getConstruction());
    }

    // Verifica che la distruzione causata da un evento rimandi la ricomparsa della loggia al tick successivo.
    @Test
    void eventDestructionWaitsUntilFollowingTick()
    {
        Grid actualGrid = new Grid();
        actualGrid.placeConstruction(new Road(), 0, 0);
        Simulation invited = new Simulation(city, actualGrid, 500, 0);
        assertTrue(invited.chooseFreemasonry(FreemasonryChoice.ACCEPTED));

        when(event.canBeChosen(500)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        doAnswer(new Answer<Void>()
        {
            // Fornisce la risposta simulata utilizzata dal test.
            @Override
            public Void answer(InvocationOnMock invocation)
            {
                actualGrid.removeConstruction(0, 1);
                return null;
            }
        }).doNothing().when(event).updateOfOneTick();
        invited.startEvent(event);

        invited.updateOfOneTick();
        assertTrue(actualGrid.getCell(0, 1).isEmpty());

        invited.updateOfOneTick();
        assertInstanceOf(MasonicLodge.class, actualGrid.getCell(0, 1).getConstruction());
    }

    // Verifica che la fine della partita impedisca di proseguire la simulazione.
    @Test
    void gameOverStopsTheSimulation()
    {
        simulation.restoreBankruptcyState(15);

        assertThrows(IllegalStateException.class, simulation::updateOfOneTick);
        assertEquals(0, simulation.getCurrentTick());
        verify(city, never()).updateOfOneTick();
    }

    // Verifica che il cambio di politica sia consentito dopo l'intervallo previsto.
    @Test
    void testCanChangePolicy_AfterInterval_ReturnsTrue() {
        // Creiamo una simulazione dove sono passati esattamente 12 tick dall'ultimo cambio[cite: 33]
        Simulation advancedSimulation = new Simulation(city, grid, 12, 0);

        assertTrue(advancedSimulation.canChangePolicy());
        assertEquals(0, advancedSimulation.getTicksToPolicyChange());
    }

    // Verifica il cambio di politica quando è consentito.
    @Test
    void testChangePolicy_Success() {
        Simulation advancedSimulation = new Simulation(city, grid, 12, 0);

        boolean result = advancedSimulation.changePolicy(policy);

        assertTrue(result);
        verify(city, times(1)).setPolicy(policy);
        assertEquals(12, advancedSimulation.getLastPolicyChangeTick());
    }

    // Verifica il rifiuto del cambio di politica quando non è consentito.
    @Test
    void testChangePolicy_Failure() {
        // Non si può cambiare policy prima dell'intervallo[cite: 33]
        boolean result = simulation.changePolicy(policy);

        assertFalse(result);
        verify(city, never()).setPolicy(any());
    }

    // Verifica l'avvio di un evento valido.
    @Test
    void testStartEvent_Success() {
        when(event.canBeChosen(0)).thenReturn(true);
        when(event.canStart()).thenReturn(true);

        simulation.startEvent(event);

        assertTrue(simulation.isEventActive());
        verify(event, times(1)).start();
    }

    @Test
    void randomEventUnlocksOnItsExactTick()
    {
        Simulation game = new Simulation(city, grid) {
            @Override Event createRandomEvent() { return event; }
        };
        when(event.canBeChosen(anyInt())).thenAnswer(call -> call.getArgument(0, Integer.class) >= 2);
        when(event.canStart()).thenReturn(true);

        game.updateOfOneTick();
        assertEquals(1, game.getCurrentTick());
        assertFalse(game.isEventActive());
        verify(event, never()).start();

        game.updateOfOneTick();
        assertEquals(2, game.getCurrentTick());
        assertTrue(game.isEventActive());
        verify(event).start();
        verify(event).canBeChosen(1);
        verify(event).canBeChosen(2);
    }

    // Verifica che l'avanzamento del tick concluda l'evento quando raggiunge la durata prevista.
    @Test
    void testUpdateOfOneTick_WithActiveEvent_FinishesEvent() {
        // Configuriamo l'evento in modo che possa iniziare e poi finisca dopo 1 tick
        when(event.canBeChosen(0)).thenReturn(true);
        when(event.canStart()).thenReturn(true);
        when(event.isFinished(1)).thenReturn(true);

        simulation.startEvent(event);
        assertTrue(simulation.isEventActive());

        // Eseguiamo il tick
        simulation.updateOfOneTick();

        // L'evento deve essersi aggiornato e poi concluso[cite: 33]
        verify(city, times(1)).updateOfOneTick();
        verify(event, times(1)).updateOfOneTick();
        verify(event, times(1)).end();
        assertFalse(simulation.isEventActive());
        assertEquals(1, simulation.getCurrentTick());
    }

    // Verifica che le basi militari scontino soltanto l'acquisto della difesa.
    @Test
    void militaryBasesDiscountOnlyPurchase() {
        when(grid.getNumberOfMilitaryBases()).thenReturn(1, 3, 6, 8);

        assertEquals(19000, simulation.getMissileDefensePurchaseCost());
        assertEquals(17000, simulation.getMissileDefensePurchaseCost());
        assertEquals(14000, simulation.getMissileDefensePurchaseCost());
        assertEquals(14000, simulation.getMissileDefensePurchaseCost());
        assertEquals(300, simulation.getMissileDefenseRepairCost());
    }

    // Verifica che l'acquisto della difesa richieda il bilancio corrispondente al prezzo scontato.
    @Test
    void purchaseUsesDiscountedBudgetThreshold() {
        Simulation unlocked = new Simulation(city, grid, 198, 0);
        when(grid.hasMilitaryBase()).thenReturn(true);
        when(grid.getNumberOfMilitaryBases()).thenReturn(6);
        when(city.getBudget()).thenReturn(13999, 14000);

        assertFalse(unlocked.buyMissileDefense());
        assertTrue(unlocked.buyMissileDefense());
        verify(city).updateBudget(-14000);
        assertEquals(3, unlocked.getMissileDefenseHitsRemaining());
    }

    // Verifica che la riparazione completa addebiti ogni punto mancante senza sconto.
    @Test
    void fullRepairChargesEveryMissingHitWithoutDiscount() {
        when(grid.getNumberOfMilitaryBases()).thenReturn(8);
        simulation.restoreMissileDefenseState(true, 0);
        when(city.getBudget()).thenReturn(899, 900);

        assertEquals(14000, simulation.getMissileDefensePurchaseCost());
        assertEquals(900, simulation.getMissileDefenseFullRepairCost());
        assertFalse(simulation.repairMissileDefenseFully());
        assertEquals(0, simulation.getMissileDefenseHitsRemaining());
        assertTrue(simulation.repairMissileDefenseFully());
        verify(city).updateBudget(-900);
        assertEquals(3, simulation.getMissileDefenseHitsRemaining());
        assertEquals(0, simulation.getMissileDefenseFullRepairCost());
        assertFalse(simulation.repairMissileDefenseFully());
    }
}
