package com.minibank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.builder.AccountTestDataBuilder;
import com.minibank.builder.ClientTestDataBuilder;
import com.minibank.dto.account.request.DepositAccountRequest;
import com.minibank.dto.account.request.OpenAccountRequest;
import com.minibank.dto.account.response.AccountResponse;
import com.minibank.exception.ExceptionMapper;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.service.AccountService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@ActiveProfiles("test")
public class AccountControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private ExceptionMapper exceptionMapper;

    @Test
    void shouldGetAccountById() throws Exception {
        AccountResponse response = new AccountResponse(1L, 10L, "ACC-01", new BigDecimal("500"));

        when(accountService.getAccountById(1L)).thenReturn(response);

        mockMvc.perform(get("/accounts/id/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.clientId").value(10))
                .andExpect(jsonPath("$.accountNumber").value("ACC-01"))
                .andExpect(jsonPath("$.balance").value(500));

        verify(accountService).getAccountById(1L);
        verifyNoMoreInteractions(accountService);
    }

    @Test
    void shouldGetAccountByAccountNumber() throws Exception {
        AccountResponse response = new AccountResponse(1L, 10L, "ACC-01", new BigDecimal("500"));

        when(accountService.getAccountByAccountNumber("ACC-01")).thenReturn(response);

        mockMvc.perform(get("/accounts/number/{accountNumber}", "ACC-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.clientId").value(10))
                .andExpect(jsonPath("$.accountNumber").value("ACC-01"))
                .andExpect(jsonPath("$.balance").value(500));

        verify(accountService).getAccountByAccountNumber("ACC-01");
        verifyNoMoreInteractions(accountService);
    }

    @ParameterizedTest
    @CsvSource({
            "ACC-01, true",
            "ACC-UNKNOWN, false"
    })
    void shouldReturnCorrectExistenceStatus(
            String accountNumber,
            boolean expectedExists
    ) throws Exception {
        when(accountService.existsAccountByAccountNumber(accountNumber)).thenReturn(expectedExists);

        mockMvc.perform(get("/accounts/exists")
                        .param("accountNumber", accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(expectedExists));

        verify(accountService).existsAccountByAccountNumber(accountNumber);
        verifyNoMoreInteractions(accountService);
    }

    @Test
    void shouldOpenAccount() throws Exception {
        OpenAccountRequest request = new OpenAccountRequest(10L, "ACC-01");

        Client client = new ClientTestDataBuilder().build();
        Account account = new AccountTestDataBuilder()
                .client(client)
                .accountNumber("ACC-01")
                .balance(BigDecimal.ZERO)
                .build();

        when(accountService.openAccount(10L, "ACC-01")).thenReturn(account);

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientId").value(client.getId()))
                .andExpect(jsonPath("$.accountNumber").value("ACC-01"))
                .andExpect(jsonPath("$.balance").value(0));

        verify(accountService).openAccount(10L, "ACC-01");
        verifyNoMoreInteractions(accountService);
    }

    @Test
    void shouldDepositMoney() throws Exception {
        DepositAccountRequest request = new DepositAccountRequest(new BigDecimal("500"));
        AccountResponse response = new AccountResponse(1L, 10L, "ACC-01", new BigDecimal("500"));

        when(accountService.deposit(1L, new BigDecimal("500"))).thenReturn(response);

        mockMvc.perform(post("/accounts/{id}/deposit", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500));

        verify(accountService).deposit(1L, new BigDecimal("500"));
        verifyNoMoreInteractions(accountService);
    }
}
