package com.motothon.learning.dto;

public record TransferResult(
        TransferAccountsView before,
        TransferAccountsView after,
        boolean failed,
        String failureExceptionClass,
        String failureExceptionMessage,
        boolean transactionActiveDuringTransfer) {
}
