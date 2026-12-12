package com.motothon.learning.controller;

import com.motothon.learning.dto.TransferAccountsView;
import com.motothon.learning.dto.TransferMode;
import com.motothon.learning.dto.TransferResult;
import com.motothon.learning.exception.TransferCheckedFailureException;
import com.motothon.learning.exception.TransferFailureException;
import com.motothon.learning.service.TransferService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class TransferController {

    private final TransferService transfers;

    public TransferController(TransferService transfers) {
        this.transfers = transfers;
    }

    @GetMapping("/api/transfers/accounts")
    public TransferAccountsView accounts() {
        return transfers.listAccounts();
    }

    @PostMapping("/api/transfers/reset")
    public TransferAccountsView reset() {
        transfers.reset();
        return transfers.listAccounts();
    }

    @PostMapping("/api/transfers")
    public TransferResult transfer(
            @RequestParam String mode,
            @RequestParam long amount,
            @RequestParam boolean fail) {
        TransferMode transferMode = parseMode(mode);
        TransferAccountsView before = transfers.listAccounts();
        boolean failed = false;
        String failureClass = null;
        String failureMessage = null;
        boolean transactionActive = false;
        try {
            dispatch(transferMode, amount, fail);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (TransferFailureException | TransferCheckedFailureException ex) {
            failed = true;
            failureClass = ex.getClass().getName();
            failureMessage = ex.getMessage();
        } finally {
            transactionActive = transfers.consumeTransactionActiveDuringLastTransfer();
        }
        TransferAccountsView after = transfers.listAccounts();
        return new TransferResult(
                before, after, failed, failureClass, failureMessage, transactionActive);
    }

    private static TransferMode parseMode(String mode) {
        try {
            return TransferMode.fromQuery(mode);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private void dispatch(TransferMode mode, long amount, boolean fail) throws TransferCheckedFailureException {
        switch (mode) {
            case TRANSACTIONAL -> transfers.transferWithRollback(amount, fail);
            case NONE -> transfers.transferWithoutTransaction(amount, fail);
            case CHECKED -> transfers.transferWithCheckedFailure(amount, fail);
        }
    }
}
