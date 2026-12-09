package com.minibank.service;

import com.minibank.dto.account.response.AccountResponse;
import com.minibank.exception.custom_exceptions.AccountAlreadyExistsException;
import com.minibank.exception.custom_exceptions.AccountNotFoundException;
import com.minibank.exception.custom_exceptions.ClientNotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/***
 * Проверка достаточности средств при списании реализована на уровне TransferService,
 * поскольку именно он отвечает за бизнес-операцию перевода между счетами.
 * AccountService отвечает за операции с отдельным счётом и не дублирует бизнес-логику перевода.
 * Поэтому сценарии списания при достаточном и недостаточном балансе проверяются в TransferServiceTest
 */

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void whenGetAccountByIdShouldReturnAccount() {
        Long id = 9L;
        String accountNumber = "ACC-1";
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, BigDecimal.ONE);

        when(accountRepository.findById(id)).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountById(id);

        assertNotNull(response);
        assertEquals(accountNumber, response.accountNumber());
        assertEquals(BigDecimal.ONE, response.balance());

        verify(accountRepository).findById(id);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenGetAccountByNonexistentIdShouldThrowAccountNotFoundException() {
        Long id = 9L;
        when(accountRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.getAccountById(id)
        );

        verify(accountRepository).findById(id);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenGetAccountByAccountNumberShouldReturnAccount() {
        String accountNumber = "ACC-9";
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, BigDecimal.ONE);

        when(accountRepository.findByAccountNumber(accountNumber))
                .thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountByAccountNumber(accountNumber);

        assertNotNull(response);
        assertEquals(accountNumber, response.accountNumber());
        assertEquals(BigDecimal.ONE, response.balance());

        verify(accountRepository).findByAccountNumber(accountNumber);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenGetAccountByNonexistentAccountNumberShouldThrowAccountNotFoundException() {
        String accountNumber = "ACC-999";

        when(accountRepository.findByAccountNumber(accountNumber)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.getAccountByAccountNumber(accountNumber)
        );

        verify(accountRepository).findByAccountNumber(accountNumber);
        verifyNoMoreInteractions(accountRepository);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void whenCheckAccountNumberExistsShouldReturnExpectedResult(boolean expected) {
        String accountNumber = "ACC-9";

        when(accountRepository.existsByAccountNumber(accountNumber)).thenReturn(expected);

        boolean result = accountService.existsAccountByAccountNumber(accountNumber);

        assertEquals(expected, result);

        verify(accountRepository).existsByAccountNumber(accountNumber);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenOpenAccountWithClientExistShouldReturnNewAccount() {
        Long clientId = 9L;
        String accountNumber = "ACC-9";

        Client client = new Client("Test user", "test_user@gmail.ru");

        when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account result = accountService.openAccount(clientId, accountNumber);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        assertNotNull(result);
        assertEquals(accountNumber, result.getAccountNumber());
        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertSame(client, result.getClient());

        assertEquals(accountNumber, savedAccount.getAccountNumber());
        assertEquals(BigDecimal.ZERO, savedAccount.getBalance());
        assertSame(client, savedAccount.getClient());

        verify(clientRepository).findById(clientId);
        verifyNoMoreInteractions(clientRepository, accountRepository);
    }

    @Test
    void whenOpenAccountWithExistingAccountNumberShouldThrowAccountAlreadyExistsException() {
        Long clientId = 9L;
        String accountNumber = "ACC-9";

        Client client = new Client("Test user", "test_user@gmail.ru");

        when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        when(accountRepository.save(any(Account.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate account number"));

        assertThrows(
                AccountAlreadyExistsException.class,
                () -> accountService.openAccount(clientId, accountNumber)
        );

        verify(clientRepository).findById(clientId);
        verify(accountRepository).save(any(Account.class));
        verifyNoMoreInteractions(clientRepository, accountRepository);
    }

    @Test
    void whenOpenAccountWithClientDoesNotExistShouldThrowClientNotFoundException() {
        Long clientId = 999L;
        String accountNumber = "ACC-999";

        when(clientRepository.findById(clientId)).thenReturn(Optional.empty());

        assertThrows(
                ClientNotFoundException.class,
                () -> accountService.openAccount(clientId, accountNumber)
        );

        verify(clientRepository).findById(clientId);
        verify(accountRepository, never()).save(any());
        verifyNoMoreInteractions(clientRepository, accountRepository);
    }

    @Test
    void whenDepositShouldIncreaseBalanceAndRecordTransaction() {
        Long id = 9L;
        String accountNumber = "ACC-9";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal depositAmount = new BigDecimal("50.00");

        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, initialBalance);

        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = accountService.deposit(id, depositAmount);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        Transaction transaction = savedAccount.getTransactions().getFirst();

        assertEquals(new BigDecimal("150.00"), savedAccount.getBalance());
        assertEquals(new BigDecimal("150.00"), response.balance());

        assertEquals(1, savedAccount.getTransactions().size());
        assertEquals(depositAmount, transaction.getAmount());
        assertEquals("DEPOSIT", transaction.getType());

        verify(accountRepository).findById(id);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenUpdateBalanceShouldSaveAccountWithNewBalance() {
        Long accountId = 9L;
        String accountNumber = "ACC-9";
        BigDecimal newBalance = new BigDecimal("250.00");

        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, BigDecimal.ZERO);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        accountService.updateBalance(accountId, newBalance);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        assertEquals(newBalance, savedAccount.getBalance());

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenRecordTransactionShouldAddTransactionToAccount() {
        Long accountId = 9L;
        String accountNumber = "ACC-9";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal amount = new BigDecimal("50.00");
        String type = "TRANSFER_IN";

        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, initialBalance);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        accountService.recordTransaction(accountId, amount, type);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        Transaction transaction = savedAccount.getTransactions().getFirst();

        assertEquals(initialBalance, savedAccount.getBalance());
        assertEquals(1, savedAccount.getTransactions().size());
        assertEquals(amount, transaction.getAmount());
        assertEquals(type, transaction.getType());

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }
}
