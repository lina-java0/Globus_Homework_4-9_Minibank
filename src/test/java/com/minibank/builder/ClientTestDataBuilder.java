package com.minibank.builder;

import com.minibank.model.Client;

public class ClientTestDataBuilder {

    private String name = "Test Client";
    private String email = "test@example.com";

    public ClientTestDataBuilder name(String name) {
        this.name = name;
        return this;
    }

    public ClientTestDataBuilder email(String email) {
        this.email = email;
        return this;
    }

    public Client build() {
        return new Client(name, email);
    }
}