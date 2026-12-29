package model;

import org.junit.jupiter.api.Test;
import policies.StandardPolicy;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BankManagerTest
{
    @Test
    void repaymentAtDeadlineCanMakeBudgetNegativeAndIsNotChargedTwice()
    {
        Grid banks = mock(Grid.class);
        when(banks.getNumberOfPoweredBanks()).thenReturn(1);
        City city = new City(new Grid(), new StandardPolicy(), 300);
        BankManager manager = new BankManager(city, banks);

        assertTrue(manager.requestLoan(1000, 30));
        city.updateBudget(-1000);
        manager.update(32);
        assertEquals(300, city.getBudget());
        assertTrue(manager.isLoanActive());

        manager.update(33);
        assertEquals(-1200, city.getBudget());
        assertFalse(manager.isLoanActive());
        assertEquals(0, manager.getRemainingDebt());

        manager.update(34);
        assertEquals(-1200, city.getBudget());
    }

    @Test
    void legacyOutstandingDebtIsChargedEvenWithNegativeBudget()
    {
        Grid grid = new Grid();
        City city = new City(grid, new StandardPolicy(), 100);
        city.updateBudgetAllowNegative(-200);
        BankManager manager = new BankManager(city, grid);
        manager.restoreState(30, false, 0, 30, 500);

        manager.update(40);
        assertEquals(-600, city.getBudget());
        assertEquals(0, manager.getRemainingDebt());
        manager.update(41);
        assertEquals(-600, city.getBudget());
    }
}
