package com.motothon.learning.service;

import com.motothon.learning.dto.AccountBalanceView;
import com.motothon.learning.dto.TransferAccountsView;
import com.motothon.learning.entity.Account;
import com.motothon.learning.exception.TransferCheckedFailureException;
import com.motothon.learning.exception.TransferFailureException;
import com.motothon.learning.repository.AccountRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    static final String ACCOUNT_A = "A";
    static final String ACCOUNT_B = "B";
    static final long RESET_BALANCE_A = 1000L;
    static final long RESET_BALANCE_B = 0L;

    private final AccountRepository accounts;

    public TransferService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @EventListener(ApplicationReadyEvent.class)
    void seedAccountsOnStartup() {
        reset();
    }

    public TransferAccountsView listAccounts() {
        return snapshot();
    }

    @Transactional
    public void reset() {
        accounts.deleteAllInBatch();
        accounts.save(new Account(ACCOUNT_A, RESET_BALANCE_A));
        accounts.save(new Account(ACCOUNT_B, RESET_BALANCE_B));
    }

    @Transactional
    public void transferWithRollback(long amount, boolean fail) {
        debitAndMaybeFail(amount, fail);
    }

    public void transferWithoutTransaction(long amount, boolean fail) {
        debitAndMaybeFail(amount, fail);
    }

    @Transactional
    public void transferWithCheckedFailure(long amount, boolean fail) throws TransferCheckedFailureException {
        Account from = accounts.findByName(ACCOUNT_A).orElseThrow();
        Account to = accounts.findByName(ACCOUNT_B).orElseThrow();
        validateAmount(amount, from.getBalance());
        from.withdraw(amount);
        accounts.save(from);
        if (fail) {
            throw new TransferCheckedFailureException("送金を途中で失敗させました（チェック例外）");
        }
        to.deposit(amount);
        accounts.save(to);
    }

    TransferAccountsView snapshot() {
        var rows = accounts.findAllByOrderByIdAsc().stream()
                .map(AccountBalanceView::from)
                .toList();
        long total = rows.stream().mapToLong(AccountBalanceView::balance).sum();
        return new TransferAccountsView(rows, total);
    }

    private void debitAndMaybeFail(long amount, boolean fail) {
        Account from = accounts.findByName(ACCOUNT_A).orElseThrow();
        Account to = accounts.findByName(ACCOUNT_B).orElseThrow();
        validateAmount(amount, from.getBalance());
        from.withdraw(amount);
        accounts.save(from);
        if (fail) {
            throw new TransferFailureException("送金を途中で失敗させました");
        }
        to.deposit(amount);
        accounts.save(to);
    }

    private static void validateAmount(long amount, long fromBalance) {
        if (amount < 1 || amount > fromBalance) {
            throw new IllegalArgumentException("金額は 1 以上かつ送金元の残高以下にしてください");
        }
    }
}