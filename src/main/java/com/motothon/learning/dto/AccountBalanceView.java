package com.motothon.learning.dto;

import com.motothon.learning.entity.Account;

public record AccountBalanceView(long id, String name, long balance) {

    public static AccountBalanceView from(Account account) {
        return new AccountBalanceView(account.getId(), account.getName(), account.getBalance());
    }
}
