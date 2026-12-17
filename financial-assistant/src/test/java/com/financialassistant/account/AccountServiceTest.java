package com.financialassistant.account;

import com.financialassistant.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** Unit test (fara Spring, fara baza de date) pentru regula de sold. */
class AccountServiceTest {
    private final AccountService service = new AccountService(null, null, null, null, null, null, null);

    private static Account account(AccountType type, String balance) {
        Account a = new Account();
        a.setName("Test");
        a.setType(type);
        a.setCurrency("RON");
        a.setBalance(new BigDecimal(balance));
        return a;
    }

    @Test
    void applyDelta_updatesBalance() {
        Account a = account(AccountType.CHECKING, "100.00");
        service.applyDelta(a, new BigDecimal("-30.50"));
        assertEquals(new BigDecimal("69.50"), a.getBalance());
    }

    @Test
    void applyDelta_rejectsOverdraftOnNormalAccount() {
        Account a = account(AccountType.CASH, "20.00");
        BusinessException e = assertThrows(BusinessException.class, () -> service.applyDelta(a, new BigDecimal("-25")));
        assertTrue(e.getMessage().contains("Fonduri insuficiente"));
        assertEquals(new BigDecimal("20.00"), a.getBalance(), "soldul nu trebuie modificat daca operatia e respinsa");
    }

    @Test
    void applyDelta_allowsNegativeBalanceOnCreditCard() {
        Account a = account(AccountType.CREDIT_CARD, "0.00");
        service.applyDelta(a, new BigDecimal("-250"));
        assertEquals(new BigDecimal("-250.00"), a.getBalance());
    }
}
