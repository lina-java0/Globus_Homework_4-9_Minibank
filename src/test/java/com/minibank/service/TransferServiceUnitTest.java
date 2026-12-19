package com.minibank.service;

import com.minibank.config.minibank_properties.MiniBankProperties;
import com.minibank.dto.account.response.AccountResponse;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.dto.kafka.TransactionEventType;
import com.minibank.exception.custom_exceptions.AccountNotFoundException;
import com.minibank.exception.custom_exceptions.InsufficientFundsException;
import com.minibank.exception.custom_exceptions.LargeTransferException;
import com.minibank.kafka.transaction_events.TransactionEventProducer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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

    @Mock
    private TransactionEventProducer eventProducer;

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

        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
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

        triggerAfterCommit();
        verifyPublishedEvent(amount);

        verifyNoMoreInteractions(accountService, properties, eventProducer);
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

        verifyNoInteractions(eventProducer);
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

        verifyNoInteractions(eventProducer);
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

        verifyNoInteractions(eventProducer);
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

        triggerAfterCommit();
        verifyPublishedEvent(amount);

        verifyNoMoreInteractions(accountService, properties, eventProducer);
    }

    private void triggerAfterCommit() {
        TransactionSynchronizationManager
                .getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);
    }

    private void verifyPublishedEvent(BigDecimal expectedAmount) {
        ArgumentCaptor<TransactionEvent> eventCaptor = ArgumentCaptor.forClass(TransactionEvent.class);
        verify(eventProducer).send(eventCaptor.capture());
        TransactionEvent event = eventCaptor.getValue();

        assertNotNull(event.eventId());
        assertEquals(TransactionEventType.TRANSFER, event.type());
        assertEquals(fromAccountId, event.fromAccountId());
        assertEquals(toAccountId, event.toAccountId());
        assertEquals(expectedAmount, event.amount());
        assertNotNull(event.timestamp());
    }
}
