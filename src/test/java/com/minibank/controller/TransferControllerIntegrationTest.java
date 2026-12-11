package com.minibank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.builder.AccountTestDataBuilder;
import com.minibank.builder.ClientTestDataBuilder;
import com.minibank.dto.transfer.TransferRequest;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.service.AccountService;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(
        scripts = "/sql/clean-db.sql",
        executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD
)
public class TransferControllerIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("minibank_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ClientRepository clientRepository;

    @MockitoSpyBean
    private AccountRepository accountRepositorySpy;

    private Long fromAccountId;
    private Long toAccountId;

    private final BigDecimal initialBalance = new BigDecimal("1000");

    @BeforeEach
    void setUp() {
        Client client = new ClientTestDataBuilder().build();
        Client savedClient = clientRepository.save(client);

        Account fromAccount = new AccountTestDataBuilder()
                .client(savedClient)
                .accountNumber("ACC-FROM")
                .balance(BigDecimal.ZERO)
                .build();

        Account toAccount = new AccountTestDataBuilder()
                .client(savedClient)
                .accountNumber("ACC-TO")
                .balance(BigDecimal.ZERO)
                .build();

        Account savedFromAccount = accountRepository.save(fromAccount);
        Account savedToAccount = accountRepository.save(toAccount);

        fromAccountId = savedFromAccount.getId();
        toAccountId = savedToAccount.getId();

        accountService.deposit(fromAccountId, initialBalance);
    }

    @Test
    void shouldTransferMoney() throws Exception {
        TransferRequest request = new TransferRequest(
                fromAccountId,
                toAccountId,
                new BigDecimal("300")
        );

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Transfer successful"));

        assertBalances("700", "300");
    }

    @Test
    void shouldNotTransferMoneyWhenInsufficientFunds() throws Exception {
        TransferRequest request = new TransferRequest(
                fromAccountId,
                toAccountId,
                new BigDecimal("2000")
        );

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        assertBalancesUnchanged();
    }

    @Test
    void shouldRollbackTransferWhenExceptionOccursAfterDebit() throws Exception {
        TransferRequest request = new TransferRequest(
                fromAccountId,
                toAccountId,
                new BigDecimal("300")
        );

        AtomicInteger saveCounter = new AtomicInteger();

        doAnswer(invocation -> {
            if (saveCounter.incrementAndGet() == 3) throw new RuntimeException("Error!");
            return invocation.callRealMethod();
        }).when(accountRepositorySpy).save(any(Account.class));

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isInternalServerError());

        assertBalancesUnchanged();
    }

    private void assertBalancesUnchanged() {
        assertBalances(String.valueOf(initialBalance), "0");
    }

    private void assertBalances(String fromBalance, String toBalance) {
        assertBalance(fromAccountId, fromBalance);
        assertBalance(toAccountId, toBalance);
    }

    private void assertBalance(Long accountId, String expectedBalance) {
        assertThat(accountRepository.findById(accountId))
                .isPresent()
                .get()
                .extracting(Account::getBalance)
                .asInstanceOf(InstanceOfAssertFactories.BIG_DECIMAL)
                .isEqualByComparingTo(expectedBalance);
    }
}




