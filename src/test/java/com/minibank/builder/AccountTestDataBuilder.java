package com.minibank.builder;

import com.minibank.model.Account;
import com.minibank.model.Client;

import java.math.BigDecimal;

public class AccountTestDataBuilder {

    private Client client = new ClientTestDataBuilder().build();
    private String accountNumber = "ACC-01";
    private BigDecimal balance = BigDecimal.ZERO;

    public AccountTestDataBuilder client(Client client) {
        this.client = client;
        return this;
    }

    public AccountTestDataBuilder accountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
        return this;
    }

    public AccountTestDataBuilder balance(BigDecimal balance) {
        this.balance = balance;
        return this;
    }

    public Account build() {
        return new Account(client, accountNumber, balance);
    }
}