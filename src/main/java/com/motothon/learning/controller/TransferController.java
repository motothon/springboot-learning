package com.motothon.learning.controller;

import com.motothon.learning.dto.TransferAccountsView;
import com.motothon.learning.dto.TransferResult;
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
        if (!isKnownMode(mode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "mode は transactional、none、checked のいずれかです");
        }
        TransferAccountsView before = transfers.listAccounts();
        boolean failed = false;
        String failureClass = null;
        String failureMessage = null;
        try {
            dispatch(mode, amount, fail);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (Exception ex) {
            failed = true;
            failureClass = ex.getClass().getName();
            failureMessage = ex.getMessage();
        }
        TransferAccountsView after = transfers.listAccounts();
        return new TransferResult(before, after, failed, failureClass, failureMessage);
    }

    private void dispatch(String mode, long amount, boolean fail) throws Exception {
        switch (mode) {
            case "transactional" -> transfers.transferWithRollback(amount, fail);
            case "none" -> transfers.transferWithoutTransaction(amount, fail);
            case "checked" -> transfers.transferWithCheckedFailure(amount, fail);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "mode は transactional、none、checked のいずれかです");
        }
    }

    private static boolean isKnownMode(String mode) {
        return "transactional".equals(mode) || "none".equals(mode) || "checked".equals(mode);
    }
}