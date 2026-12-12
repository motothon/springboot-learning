package com.motothon.learning.service;

import com.motothon.learning.entity.Account;
import com.motothon.learning.repository.AccountRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class TransferAccountSeeder {

    private final AccountRepository accounts;

    TransferAccountSeeder(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @EventListener(ApplicationReadyEvent.class)
    void seedAccountsOnStartup() {
        accounts.deleteAllInBatch();
        accounts.save(new Account(TransferService.ACCOUNT_A, TransferService.RESET_BALANCE_A));
        accounts.save(new Account(TransferService.ACCOUNT_B, TransferService.RESET_BALANCE_B));
    }
}
