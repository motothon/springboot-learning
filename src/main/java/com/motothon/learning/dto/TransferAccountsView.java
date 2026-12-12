package com.motothon.learning.dto;

import java.util.List;

public record TransferAccountsView(List<AccountBalanceView> accounts, long total) {
}
