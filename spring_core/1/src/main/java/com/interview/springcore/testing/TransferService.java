package com.interview.springcore.testing;

import java.math.BigDecimal;
import java.util.Optional;

// Banking example for unit-test practice. Plain Java, constructor injection, no Spring needed to test it.
// In a real app this would be a @Service with @Transactional on transfer().
public class TransferService {

    private final AccountRepository repo;

    public TransferService(AccountRepository repo) {
        this.repo = repo;
    }

    public void transfer(String fromId, String toId, BigDecimal amount) {
        if (fromId == null || toId == null) {
            throw new IllegalArgumentException("account id is required");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("cannot transfer to the same account");
        }
        // lambda = Supplier.get(): orElseThrow calls it only if the account is missing (same on both lines below)
        Account from = repo.findById(fromId).orElseThrow(() -> new AccountNotFoundException(fromId));
        Account to = repo.findById(toId).orElseThrow(() -> new AccountNotFoundException(toId));

        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(fromId, from.getBalance(), amount);
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));

        repo.save(from);
        repo.save(to);
    }
}

interface AccountRepository {
    Optional<Account> findById(String id);
    void save(Account account);
}

class Account {
    private final String id;
    private BigDecimal balance;

    Account(String id, BigDecimal balance) {
        this.id = id;
        this.balance = balance;
    }

    String getId() { return id; }
    BigDecimal getBalance() { return balance; }
    void setBalance(BigDecimal balance) { this.balance = balance; }
}

class AccountNotFoundException extends RuntimeException {
    AccountNotFoundException(String id) {
        super("account not found: " + id);
    }
}

class InsufficientFundsException extends RuntimeException {
    InsufficientFundsException(String id, BigDecimal balance, BigDecimal amount) {
        super("account " + id + " has " + balance + ", needs " + amount);
    }
}
