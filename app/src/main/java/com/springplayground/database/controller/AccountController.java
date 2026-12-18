package com.springplayground.database.controller;

import com.springplayground.database.entity.Account;
import com.springplayground.database.model.CreateAccountRequest;
import com.springplayground.database.service.AccountService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
public class AccountController {
    private final AccountService accountService;

    @PostMapping
    public ResponseEntity<Account> createAccount(@RequestBody CreateAccountRequest request) {
        Account account = accountService.createAccount(request.getAccountNumber(), request.getCustomerName(), request.getInitialBalance());
        return ResponseEntity.ok(account);
    }

    @PostMapping("/batch")
    public ResponseEntity<List<Account>> createBatchAccounts(@RequestBody List<CreateAccountRequest> requests) {
        List<Account> accounts = accountService.createBatchAccounts(requests);
        return ResponseEntity.ok(accounts);
    }

    @GetMapping("/{accountNumber}")
    public ResponseEntity<Account> getAccount(@PathVariable String accountNumber) {
        Account account = accountService.getAccount(accountNumber);
        return ResponseEntity.ok(account);
    }

    @PatchMapping("/{accountNumber}/balance")
    public ResponseEntity<Account> updateBalance(
            @PathVariable String accountNumber,
            @RequestParam BigDecimal amount) {
        Account account = accountService.updateBalance(accountNumber, amount);
        return ResponseEntity.ok(account);
    }

    @GetMapping
    public ResponseEntity<List<Account>> getAllAccounts() {
        List<Account> accounts = accountService.getAllAccounts();
        return ResponseEntity.ok(accounts);
    }
}
