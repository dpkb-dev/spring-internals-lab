package com.interview.springcore.testing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Scenario checklist: ZOMBIES (input) + 3 mock moods (good / empty / throws) + verify (incl. never()).
// Each test name starts with its checklist tag.
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    AccountRepository repo;

    TransferService service;
    Account alice;
    Account bob;

    @BeforeEach
    void setUp() {
        service = new TransferService(repo);            // constructor injection: plain new, no Spring
        alice = new Account("A", new BigDecimal("1000.00"));
        bob = new Account("B", new BigDecimal("0.00"));
    }

    private void bothAccountsExist() {
        when(repo.findById("A")).thenReturn(Optional.of(alice));
        when(repo.findById("B")).thenReturn(Optional.of(bob));
    }

    // ---------- O: One normal case (happy path) + mock good ----------

    @Test
    @DisplayName("O / happy: 500 moves from A to B, both saved")
    void happyPath() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("500.00"));

        assertEquals(new BigDecimal("500.00"), alice.getBalance());
        assertEquals(new BigDecimal("500.00"), bob.getBalance());
        verify(repo, times(2)).save(any());
    }

    @Test
    @DisplayName("I / contract: debit is saved before credit")
    void savesInOrder() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("100.00"));

        var order = inOrder(repo);   // var = InOrder
        order.verify(repo).save(alice);
        order.verify(repo).save(bob);
    }

    @Test
    @DisplayName("I / contract: saved accounts carry the new balances (ArgumentCaptor)")
    void capturesSavedAccounts() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("250.00"));

        ArgumentCaptor<Account> saved = ArgumentCaptor.forClass(Account.class);
        verify(repo, times(2)).save(saved.capture());
        assertEquals(new BigDecimal("750.00"), saved.getAllValues().get(0).getBalance());
        assertEquals(new BigDecimal("250.00"), saved.getAllValues().get(1).getBalance());
    }

    // ---------- M: Many ----------

    @Test
    @DisplayName("M / many: two transfers in a row add up")
    void manyTransfers() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("300.00"));
        service.transfer("A", "B", new BigDecimal("200.00"));

        assertEquals(new BigDecimal("500.00"), alice.getBalance());
        assertEquals(new BigDecimal("500.00"), bob.getBalance());
    }

    @Test
    @DisplayName("I / money: BigDecimal keeps 0.10 + 0.20 exact")
    void noFloatingPointLoss() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("0.10"));
        service.transfer("A", "B", new BigDecimal("0.20"));

        assertEquals(new BigDecimal("0.30"), bob.getBalance());
    }

    // ---------- B: Boundary ----------

    @Test
    @DisplayName("B / boundary: amount equal to balance is allowed, balance becomes 0")
    void exactBalance() {
        bothAccountsExist();

        service.transfer("A", "B", new BigDecimal("1000.00"));

        assertEquals(new BigDecimal("0.00"), alice.getBalance());
    }

    @Test
    @DisplayName("B / boundary: one paisa over balance fails, nothing saved")
    void onePaisaOver() {
        bothAccountsExist();

        assertThrows(InsufficientFundsException.class,
                () -> service.transfer("A", "B", new BigDecimal("1000.01")));   // lambda = Executable.execute(): assertThrows runs it and catches the exception

        assertEquals(new BigDecimal("1000.00"), alice.getBalance());   // untouched
        verify(repo, never()).save(any());                              // the key banking check
    }

    // ---------- Z + E: Zero, null, invalid input ----------

    @ParameterizedTest(name = "Z+E / invalid amount {0} is rejected before any DB call")
    @NullSource
    @ValueSource(strings = {"0", "0.00", "-1", "-500.00"})
    void invalidAmounts(String raw) {
        BigDecimal amount = raw == null ? null : new BigDecimal(raw);

        assertThrows(IllegalArgumentException.class, () -> service.transfer("A", "B", amount));

        verifyNoInteractions(repo);                                     // fail fast, no DB hit
    }

    @Test
    @DisplayName("Z / null account id is rejected")
    void nullAccountId() {
        assertThrows(IllegalArgumentException.class,
                () -> service.transfer(null, "B", BigDecimal.TEN));
        verifyNoInteractions(repo);
    }

    @Test
    @DisplayName("E / same account transfer is rejected")
    void sameAccount() {
        assertThrows(IllegalArgumentException.class,
                () -> service.transfer("A", "A", BigDecimal.TEN));
        verifyNoInteractions(repo);
    }

    // ---------- Mock mood 2: returns empty ----------

    @Test
    @DisplayName("mock empty: source account missing")
    void sourceMissing() {
        when(repo.findById("A")).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> service.transfer("A", "B", BigDecimal.TEN));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("mock empty: target account missing, source balance untouched")
    void targetMissing() {
        when(repo.findById("A")).thenReturn(Optional.of(alice));
        when(repo.findById("B")).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> service.transfer("A", "B", BigDecimal.TEN));
        assertEquals(new BigDecimal("1000.00"), alice.getBalance());
        verify(repo, never()).save(any());
    }

    // ---------- Mock mood 3: throws ----------

    @Test
    @DisplayName("mock throws: DB fails while saving credit, error reaches the caller")
    void dbFailsOnCredit() {
        bothAccountsExist();
        // Strict stubs: if we stub only save(bob), the earlier save(alice) call counts as an argument
        // mismatch (PotentialStubbingProblem). So we stub both calls explicitly.
        doNothing().when(repo).save(alice);
        doThrow(new IllegalStateException("DB down")).when(repo).save(bob);

        var ex = assertThrows(IllegalStateException.class,   // var = IllegalStateException
                () -> service.transfer("A", "B", new BigDecimal("100.00")));

        assertEquals("DB down", ex.getMessage());
        verify(repo).save(alice);   // debit was already saved!
        // Lesson: without @Transactional this would lose 100. In the real app, the transaction
        // rolls back the debit. That is why the Transactions topic matters.
    }
}
