package com.minibank.controller;

import com.minibank.dto.account.request.DepositAccountRequest;
import com.minibank.dto.account.request.OpenAccountRequest;
import com.minibank.dto.account.response.AccountExistenceResponse;
import com.minibank.dto.account.response.AccountResponse;
import com.minibank.model.Account;
import com.minibank.service.AccountService;
import com.minibank.validator.account.deposit_account.DepositAccountValidator;
import com.minibank.validator.account.open_account.OpenAccountValidator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/accounts")
public class
AccountController {

    private final AccountService accountService;
    private final List<OpenAccountValidator> openAccountValidatorList;
    private final List<DepositAccountValidator> depositAccountValidatorList;

    public AccountController(
            AccountService accountService,
            List<OpenAccountValidator> openAccountValidatorList,
            List<DepositAccountValidator> depositAccountValidatorList
    ) {
        this.accountService = accountService;
        this.openAccountValidatorList = openAccountValidatorList;
        this.depositAccountValidatorList = depositAccountValidatorList;
    }

    // GET /accounts/id/{id}
    // Получение аккаунта по id
    @GetMapping("/id/{id}")
    public ResponseEntity<AccountResponse> getAccountById(
            @PathVariable Long id
    ) {
        AccountResponse response = accountService.getAccountById(id);

        return ResponseEntity.ok(response);
    }

    // GET /accounts/number/{accountNumber}
    // Получение аккаунта по accountNumber
    @GetMapping("/number/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccountByAccountNumber(
            @PathVariable String accountNumber
    ) {
        AccountResponse response = accountService.getAccountByAccountNumber(accountNumber);

        return ResponseEntity.ok(response);
    }

    // GET /accounts/exists?accountNumber=...
    // Проверка существования аккаунта
    @GetMapping("/exists")
    public AccountExistenceResponse existsAccountByAccountNumber(
            @RequestParam String accountNumber
    ) {
        boolean exists = accountService.existsAccountByAccountNumber(accountNumber);
        return new AccountExistenceResponse(exists);
    }

    // POST /accounts
    // Открытие аккаунта (счета)
    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(
            @RequestBody(required = false) OpenAccountRequest request
    ) {
        // Валидация запроса
        for (OpenAccountValidator validator : openAccountValidatorList) {
            validator.validateRequest(request);
        }

        // Вызов сервиса
        Account account = accountService.openAccount(
                request.clientId(),
                request.accountNumber()
        );

        AccountResponse response = new AccountResponse(
                account.getId(),
                account.getClient().getId(),
                account.getAccountNumber(),
                account.getBalance()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // POST /accounts/{id}/deposit/
    // Пополнение баланса
    @PostMapping("/{id}/deposit")
    public ResponseEntity<AccountResponse> depositAccount(
            @PathVariable Long id,
            @RequestBody(required = false) DepositAccountRequest request
    ) {
        // Валидация запроса
        for (DepositAccountValidator validator : depositAccountValidatorList) {
            validator.validateRequest(request);
        }

        // Вызов сервиса
        AccountResponse response = accountService.deposit(
                id,
                request.amount()
        );

        return ResponseEntity.ok(response);
    }
}
