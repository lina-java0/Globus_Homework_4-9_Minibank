package com.minibank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.minibank.dto.account.request.DepositAccountRequest;
import com.minibank.dto.account.request.OpenAccountRequest;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ClientRepository clientRepository;

    private Long testClientId;

    @BeforeEach
    void setUp() {
        accountRepository.deleteAll();
        clientRepository.deleteAll();

        Client client = new Client("Test Client", "test@example.com");
        Client savedClient = clientRepository.save(client);

        testClientId = savedClient.getId();
    }

    @Test
    void shouldGetAccountById() throws Exception {
        MvcResult result = openAccount();
        Long id = extractId(result);

        mockMvc.perform(get("/accounts/id/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.clientId").value(testClientId))
                .andExpect(jsonPath("$.accountNumber").value("ACC-01"));

        assertThat(accountRepository.findById(id)).isPresent();
    }

    @Test
    void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
        mockMvc.perform(get("/accounts/id/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldGetAccountByAccountNumber() throws Exception {
        MvcResult result = openAccount();
        Long id = extractId(result);
        String accountNumber = extractAccountNumber(result);

        mockMvc.perform(get("/accounts/number/{accountNumber}", accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.clientId").value(testClientId))
                .andExpect(jsonPath("$.accountNumber").value("ACC-01"));

        assertThat(accountRepository.findByAccountNumber(accountNumber)).isPresent();
    }

    @Test
    void shouldReturnNotFoundWhenAccountNumberDoesNotExist() throws Exception {
        mockMvc.perform(get("/accounts/number/{accountNumber}", "ACC-UNKNOWN"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldExistsAccountByAccountNumber() throws Exception {
        String accountNumber = extractAccountNumber(openAccount());

        mockMvc.perform(get("/accounts/exists")
                        .param("accountNumber", accountNumber))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true));
    }

    @Test
    void shouldReturnFalseWhenAccountDoesNotExist() throws Exception {
        mockMvc.perform(get("/accounts/exists")
                        .param("accountNumber", "ACC-UNKNOWN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void shouldOpenAccount() throws Exception {
        MvcResult result = openAccount();

        Long id = extractId(result);
        String accountNumber = extractAccountNumber(result);

        assertThat(accountRepository.findById(id))
                .isPresent()
                .get()
                .extracting(Account::getBalance)
                .asInstanceOf(InstanceOfAssertFactories.BIG_DECIMAL)
                .isEqualByComparingTo("0");

        assertThat(accountRepository.findByAccountNumber(accountNumber)).isPresent();
    }

    @Test
    void shouldReturnNotFoundWhenOpeningAccountForNonexistentClient() throws Exception {
        OpenAccountRequest request = new OpenAccountRequest(
                999999L,
                "ACC-02"
        );

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());

        assertThat(accountRepository.findByAccountNumber("ACC-02")).isEmpty();
    }

    @Test
    void shouldDepositMoney() throws Exception {
        Long id = extractId(openAccount());

        DepositAccountRequest request = new DepositAccountRequest(new BigDecimal("500"));

        mockMvc.perform(post("/accounts/{id}/deposit", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500));

        assertThat(accountRepository.findById(id))
                .isPresent()
                .get()
                .extracting(Account::getBalance)
                .asInstanceOf(InstanceOfAssertFactories.BIG_DECIMAL)
                .isEqualByComparingTo("500");
    }

    @Test
    void shouldReturnNotFoundWhenDepositingToNonexistentAccount() throws Exception {
        DepositAccountRequest request = new DepositAccountRequest(new BigDecimal("500"));

        mockMvc.perform(post("/accounts/{id}/deposit", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    private Long extractId(MvcResult result) throws Exception {
        return ((Number) JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id"
        )).longValue();
    }

    private String extractAccountNumber(MvcResult result) throws Exception {
        return (JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.accountNumber"
        )).toString();
    }

    private MvcResult openAccount() throws Exception {
        OpenAccountRequest request = new OpenAccountRequest(
                testClientId,
                "ACC-01"
        );

        return mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
    }
}
