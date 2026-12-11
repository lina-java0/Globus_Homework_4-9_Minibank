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
 * AccountService отвечает за операции с отдельным счетом и не дублирует бизнес-логику перевода.
 * Поэтому сценарии списания при достаточном и недостаточном балансе проверяются в TransferServiceUnitTest
 */

@ExtendWith(MockitoExtension.class)
public class AccountServiceUnitTest {

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void whenGetAccountByIdShouldReturnAccount() {
        Long accountId = 1L;
        String accountNumber = "ACC-1";
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, BigDecimal.ONE);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        AccountResponse response = accountService.getAccountById(accountId);

        assertNotNull(response);
        assertEquals(accountNumber, response.accountNumber());
        assertEquals(BigDecimal.ONE, response.balance());

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenGetAccountByNonexistentIdShouldThrowAccountNotFoundException() {
        Long accountId = 1L;
        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.getAccountById(accountId)
        );

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenGetAccountByAccountNumberShouldReturnAccount() {
        String accountNumber = "ACC-1";
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, BigDecimal.ONE);

        when(accountRepository.findByAccountNumber(accountNumber)).thenReturn(Optional.of(account));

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
        String accountNumber = "ACC-1";

        when(accountRepository.existsByAccountNumber(accountNumber)).thenReturn(expected);

        boolean result = accountService.existsAccountByAccountNumber(accountNumber);

        assertEquals(expected, result);

        verify(accountRepository).existsByAccountNumber(accountNumber);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenOpenAccountWithExistingClientShouldReturnNewAccount() {
        Long clientId = 1L;
        String accountNumber = "ACC-1";
        Client client = new Client("Test user", "test_user@gmail.ru");

        when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account result = accountService.openAccount(clientId, accountNumber);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        // Проверка работы механики метода
        assertNotNull(result);
        assertEquals(accountNumber, result.getAccountNumber());
        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertSame(client, result.getClient());

        // Проверка сохраняемого результата
        assertEquals(accountNumber, savedAccount.getAccountNumber());
        assertEquals(BigDecimal.ZERO, savedAccount.getBalance());
        assertSame(client, savedAccount.getClient());

        verify(clientRepository).findById(clientId);
        verifyNoMoreInteractions(clientRepository, accountRepository);
    }

    @Test
    void whenOpenAccountWithExistingAccountNumberShouldThrowAccountAlreadyExistsException() {
        Long clientId = 1L;
        String accountNumber = "ACC-1";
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
    void whenOpenAccountWithNonexistentClientShouldThrowClientNotFoundException() {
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
        Long accountId = 1L;
        String accountNumber = "ACC-1";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal depositAmount = new BigDecimal("50.00");
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, initialBalance);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountResponse response = accountService.deposit(accountId, depositAmount);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        Transaction transaction = savedAccount.getTransactions().getFirst();

        // Проверка работы механики метода
        assertEquals(new BigDecimal("150.00"), response.balance());

        // Проверка сохраняемого результата
        assertEquals(new BigDecimal("150.00"), savedAccount.getBalance());
        assertEquals(1, savedAccount.getTransactions().size());
        assertEquals(depositAmount, transaction.getAmount());
        assertEquals("DEPOSIT", transaction.getType());

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenDepositWithNonexistentAccountShouldThrowAccountNotFoundException() {
        Long accountId = 999L;
        BigDecimal depositAmount = new BigDecimal("50.00");

        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.deposit(accountId, depositAmount)
        );

        verify(accountRepository).findById(accountId);
        verify(accountRepository, never()).save(any());
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenUpdateBalanceShouldSaveAccountWithNewBalance() {
        Long accountId = 1L;
        String accountNumber = "ACC-1";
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
    void whenUpdateBalanceWithNonexistentAccountShouldThrowAccountNotFoundException() {
        Long accountId = 999L;
        BigDecimal newBalance = new BigDecimal("250.00");

        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.updateBalance(accountId, newBalance)
        );

        verify(accountRepository).findById(accountId);
        verify(accountRepository, never()).save(any());
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenRecordTransactionShouldAddTransactionToAccount() {
        Long accountId = 1L;
        String accountNumber = "ACC-1";
        BigDecimal initialBalance = new BigDecimal("100.00");
        BigDecimal transferAmount = new BigDecimal("50.00");
        String type = "TRANSFER_IN";
        Client client = new Client("Test user", "test_user@gmail.ru");
        Account account = new Account(client, accountNumber, initialBalance);

        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        accountService.recordTransaction(accountId, transferAmount, type);

        ArgumentCaptor<Account> captor = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(captor.capture());
        Account savedAccount = captor.getValue();

        Transaction transaction = savedAccount.getTransactions().getFirst();

        // Проверка, что при записи транзакции баланс не меняется
        assertEquals(initialBalance, savedAccount.getBalance());

        // Проверка результата записи транзакции
        assertEquals(1, savedAccount.getTransactions().size());
        assertEquals(transferAmount, transaction.getAmount());
        assertEquals(type, transaction.getType());

        verify(accountRepository).findById(accountId);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    void whenRecordTransactionWithNonexistentAccountShouldThrowAccountNotFoundException() {
        Long accountId = 999L;
        BigDecimal amount = new BigDecimal("100.00");
        String type = "TRANSFER_IN";

        when(accountRepository.findById(accountId)).thenReturn(Optional.empty());

        assertThrows(
                AccountNotFoundException.class,
                () -> accountService.recordTransaction(accountId, amount, type)
        );

        verify(accountRepository).findById(accountId);
        verify(accountRepository, never()).save(any());
        verifyNoMoreInteractions(accountRepository);
    }
}
