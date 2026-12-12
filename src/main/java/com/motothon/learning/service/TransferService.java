package com.motothon.learning.service;

import com.motothon.learning.dto.AccountBalanceView;
import com.motothon.learning.dto.TransferAccountsView;
import com.motothon.learning.entity.Account;
import com.motothon.learning.exception.TransferCheckedFailureException;
import com.motothon.learning.exception.TransferFailureException;
import com.motothon.learning.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class TransferService {

    static final String ACCOUNT_A = "A";
    static final String ACCOUNT_B = "B";
    static final long RESET_BALANCE_A = 1000L;
    static final long RESET_BALANCE_B = 0L;
    static final String TRANSFER_FAILURE_MESSAGE = "送金を途中で失敗させました";
    static final String TRANSFER_CHECKED_FAILURE_MESSAGE = "送金を途中で失敗させました（チェック例外）";

    private final AccountRepository accounts;
    private final ThreadLocal<Boolean> transactionActiveDuringLastTransfer = new ThreadLocal<>();

    public TransferService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public boolean consumeTransactionActiveDuringLastTransfer() {
        Boolean active = transactionActiveDuringLastTransfer.get();
        transactionActiveDuringLastTransfer.remove();
        return active != null && active;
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
        debitAndMaybeFail(amount, fail, true);
    }

    TransferAccountsView snapshot() {
        var rows = accounts.findAllByOrderByIdAsc().stream()
                .map(AccountBalanceView::from)
                .toList();
        long total = rows.stream().mapToLong(AccountBalanceView::balance).sum();
        return new TransferAccountsView(rows, total);
    }

    private void debitAndMaybeFail(long amount, boolean fail, boolean checkedFailure)
            throws TransferCheckedFailureException {
        Account from = accounts.findByName(ACCOUNT_A).orElseThrow();
        Account to = accounts.findByName(ACCOUNT_B).orElseThrow();
        validateAmount(amount, from.getBalance());
        transactionActiveDuringLastTransfer.set(TransactionSynchronizationManager.isActualTransactionActive());
        from.withdraw(amount);
        accounts.save(from);
        if (fail) {
            if (checkedFailure) {
                throw new TransferCheckedFailureException(TRANSFER_CHECKED_FAILURE_MESSAGE);
            }
            throw new TransferFailureException(TRANSFER_FAILURE_MESSAGE);
        }
        to.deposit(amount);
        accounts.save(to);
    }

    private void debitAndMaybeFail(long amount, boolean fail) {
        try {
            debitAndMaybeFail(amount, fail, false);
        } catch (TransferCheckedFailureException ex) {
            throw new AssertionError(ex);
        }
    }

    private static void validateAmount(long amount, long fromBalance) {
        if (amount < 1 || amount > fromBalance) {
            throw new IllegalArgumentException("金額は 1 以上かつ送金元の残高以下にしてください");
        }
    }
}
