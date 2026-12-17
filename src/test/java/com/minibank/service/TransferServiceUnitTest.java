package com.minibank.service;

import com.minibank.config.minibank_properties.MiniBankProperties;
import com.minibank.dto.account.response.AccountResponse;
import com.minibank.exception.custom_exceptions.AccountNotFoundException;
import com.minibank.exception.custom_exceptions.InsufficientFundsException;
import com.minibank.exception.custom_exceptions.LargeTransferException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/***
 * В данном тесте реализованы все требуемые виды проверок:
 * успешный перевод, недостаточно средств, несуществующий счет, перевод выше порога "крупного перевода" из модуля 7.2
 */

@ExtendWith(MockitoExtension.class)
public class TransferServiceUnitTest {

    @Mock
    private AccountService accountService;

    @Mock
    private MiniBankProperties properties;

    @InjectMocks
    private TransferService transferService;

    private Long fromAccountId;
    private Long toAccountId;

    private AccountResponse fromAccount;
    private AccountResponse toAccount;

    @BeforeEach
    void setUp() {
        fromAccountId = 1L;
        toAccountId = 2L;
        Long clientId = 1L;

        fromAccount = new AccountResponse(fromAccountId, clientId, "ACC-1", new BigDecimal("6000"));
        toAccount = new AccountResponse(toAccountId, clientId, "ACC-2", new BigDecimal("500"));
    }

    @Test
    void whenTransferShouldTransferMoneyBetweenAccounts() {
        BigDecimal amount = new BigDecimal("100");

        when(accountService.getAccountById(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountById(toAccountId)).thenReturn(toAccount);
        when(properties.getLargeTransferAmountThreshold()).thenReturn(new BigDecimal("5000"));

        transferService.transfer(fromAccountId, toAccountId, amount);

        verify(accountService).updateBalance(fromAccountId, new BigDecimal("5900"));
        verify(accountService).recordTransaction(fromAccountId, new BigDecimal("-100"), "TRANSFER_OUT");

        verify(accountService).updateBalance(toAccountId, new BigDecimal("600"));
        verify(accountService).recordTransaction(toAccountId, amount, "TRANSFER_IN");

        verify(accountService).getAccountById(fromAccountId);
        verify(accountService).getAccountById(toAccountId);
        verify(properties).getLargeTransferAmountThreshold();
        verifyNoMoreInteractions(accountService, properties);
    }

    @Test
    void whenTransferWithInsufficientFundsShouldThrowInsufficientFundsException() {
        BigDecimal amount = new BigDecimal("10000");

        when(accountService.getAccountById(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountById(toAccountId)).thenReturn(toAccount);

        assertThrows(
                InsufficientFundsException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount)
        );

        verify(accountService).getAccountById(fromAccountId);
        verify(accountService).getAccountById(toAccountId);
        verifyNoMoreInteractions(accountService, properties);
    }

    @Test
    void whenTransferToNonexistentAccountShouldThrowAccountNotFoundException() {
        BigDecimal amount = new BigDecimal("100");

        when(accountService.getAccountById(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountById(toAccountId)).thenThrow(new AccountNotFoundException("Account not found"));

        assertThrows(
                AccountNotFoundException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount)
        );

        verify(accountService).getAccountById(fromAccountId);
        verify(accountService).getAccountById(toAccountId);
        verifyNoMoreInteractions(accountService, properties);
    }

    @Test
    void whenTransferExceedsLargeTransferThresholdShouldThrowLargeTransferException() {
        BigDecimal amount = new BigDecimal("5000");

        when(accountService.getAccountById(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountById(toAccountId)).thenReturn(toAccount);
        when(properties.getLargeTransferAmountThreshold()).thenReturn(new BigDecimal("5000"));

        assertThrows(
                LargeTransferException.class,
                () -> transferService.transfer(fromAccountId, toAccountId, amount)
        );

        verify(accountService).getAccountById(fromAccountId);
        verify(accountService).getAccountById(toAccountId);
        verify(properties).getLargeTransferAmountThreshold();
        verifyNoMoreInteractions(accountService, properties);
    }

    @Test
    void whenTransferIsBelowLargeTransferThresholdShouldSucceed() {
        BigDecimal amount = new BigDecimal("4999.99");

        when(accountService.getAccountById(fromAccountId)).thenReturn(fromAccount);
        when(accountService.getAccountById(toAccountId)).thenReturn(toAccount);
        when(properties.getLargeTransferAmountThreshold()).thenReturn(new BigDecimal("5000"));

        transferService.transfer(fromAccountId, toAccountId, amount);

        verify(accountService).updateBalance(fromAccountId, new BigDecimal("1000.01"));
        verify(accountService).recordTransaction(fromAccountId, new BigDecimal("-4999.99"), "TRANSFER_OUT");

        verify(accountService).updateBalance(toAccountId, new BigDecimal("5499.99"));
        verify(accountService).recordTransaction(toAccountId, amount, "TRANSFER_IN");

        verify(accountService).getAccountById(fromAccountId);
        verify(accountService).getAccountById(toAccountId);
        verify(properties).getLargeTransferAmountThreshold();
        verifyNoMoreInteractions(accountService, properties);
    }
}
