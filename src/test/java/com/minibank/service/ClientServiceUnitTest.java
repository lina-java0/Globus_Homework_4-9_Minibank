package com.minibank.service;

import com.minibank.dto.client.response.ClientResponse;
import com.minibank.exception.custom_exceptions.ClientNotFoundException;
import com.minibank.exception.custom_exceptions.EmailAlreadyExistsException;
import com.minibank.model.Account;
import com.minibank.model.Client;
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
 * В ходе выполнения модуля 7.1 была устранена циклическая зависимость между ClientService и AccountService.
 * В текущей архитектуре ClientService взаимодействует только с ClientRepository,
 * используя запросы с загрузкой счетов клиента (findWithAccountsById, findWithAccountsByEmail).
 * Поэтому зависимость от AccountService отсутствует на уровне конструктора
 * и не может возникнуть в рамках текущей реализации без изменения архитектуры
 */

@ExtendWith(MockitoExtension.class)
public class ClientServiceUnitTest {

    @Mock
    private ClientRepository clientRepository;

    @InjectMocks
    private ClientService clientService;

    @Test
    void whenGetClientByIdWithoutAccountsShouldReturnClientWithoutAccounts() {
        Long clientId = 1L;
        Client client = new Client("John", "john@mail.com");

        when(clientRepository.findWithAccountsById(clientId)).thenReturn(Optional.of(client));

        ClientResponse clientResponse = clientService.getClientById(clientId);

        assertNotNull(clientResponse);
        assertEquals("John", clientResponse.name());
        assertEquals("john@mail.com", clientResponse.email());
        assertTrue(clientResponse.accounts().isEmpty());

        verify(clientRepository).findWithAccountsById(clientId);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenGetClientByIdWithAccountsShouldReturnClientWithAccounts() {
        Long clientId = 1L;
        Client client = new Client("John", "john@mail.com");
        Account firstAccount = new Account(client, "ACC-1", new BigDecimal("1000.00"));
        Account secondAccount = new Account(client, "ACC-2", new BigDecimal("2500.00"));

        client.getAccounts().add(firstAccount);
        client.getAccounts().add(secondAccount);

        when(clientRepository.findWithAccountsById(clientId)).thenReturn(Optional.of(client));

        ClientResponse clientResponse = clientService.getClientById(clientId);

        assertNotNull(clientResponse);
        assertEquals("John", clientResponse.name());
        assertEquals("john@mail.com", clientResponse.email());

        assertEquals(2, clientResponse.accounts().size());

        assertEquals("ACC-1", clientResponse.accounts().get(0).accountNumber());
        assertEquals(new BigDecimal("1000.00"), clientResponse.accounts().get(0).balance());

        assertEquals("ACC-2", clientResponse.accounts().get(1).accountNumber());
        assertEquals(new BigDecimal("2500.00"), clientResponse.accounts().get(1).balance());

        verify(clientRepository).findWithAccountsById(clientId);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenGetClientByNonexistentIdShouldThrowClientNotFoundException() {
        Long clientId = 999L;

        when(clientRepository.findWithAccountsById(clientId)).thenReturn(Optional.empty());

        assertThrows(
                ClientNotFoundException.class,
                () -> clientService.getClientById(clientId)
        );

        verify(clientRepository).findWithAccountsById(clientId);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenGetClientByEmailWithoutAccountsShouldReturnClientWithoutAccounts() {
        String email = "john@mail.com";
        Client client = new Client("John", email);

        when(clientRepository.findWithAccountsByEmail(email)).thenReturn(Optional.of(client));

        ClientResponse clientResponse = clientService.getClientByEmail(email);

        assertNotNull(clientResponse);
        assertEquals("John", clientResponse.name());
        assertEquals(email, clientResponse.email());
        assertTrue(clientResponse.accounts().isEmpty());

        verify(clientRepository).findWithAccountsByEmail(email);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenGetClientByEmailWithAccountsShouldReturnClientWithAccounts() {
        String email = "john@mail.com";
        Client client = new Client("John", "john@mail.com");
        Account firstAccount = new Account(client, "ACC-1", new BigDecimal("1000.00"));
        Account secondAccount = new Account(client, "ACC-2", new BigDecimal("2500.00"));

        client.getAccounts().add(firstAccount);
        client.getAccounts().add(secondAccount);

        when(clientRepository.findWithAccountsByEmail(email)).thenReturn(Optional.of(client));

        ClientResponse clientResponse = clientService.getClientByEmail(email);

        assertNotNull(clientResponse);
        assertEquals("John", clientResponse.name());
        assertEquals("john@mail.com", clientResponse.email());

        assertEquals(2, clientResponse.accounts().size());

        assertEquals("ACC-1", clientResponse.accounts().get(0).accountNumber());
        assertEquals(new BigDecimal("1000.00"), clientResponse.accounts().get(0).balance());

        assertEquals("ACC-2", clientResponse.accounts().get(1).accountNumber());
        assertEquals(new BigDecimal("2500.00"), clientResponse.accounts().get(1).balance());

        verify(clientRepository).findWithAccountsByEmail(email);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenGetClientByNonexistentEmailShouldThrowClientNotFoundException() {
        String email = "unknown@mail.com";

        when(clientRepository.findWithAccountsByEmail(email)).thenReturn(Optional.empty());

        assertThrows(
                ClientNotFoundException.class,
                () -> clientService.getClientByEmail(email)
        );

        verify(clientRepository).findWithAccountsByEmail(email);
        verifyNoMoreInteractions(clientRepository);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void whenCheckClientByEmailShouldReturnExpectedResult(boolean exists) {
        String email = "john@mail.com";

        when(clientRepository.existsByEmail(email)).thenReturn(exists);

        boolean result = clientService.existsClientByEmail(email);

        assertEquals(exists, result);

        verify(clientRepository).existsByEmail(email);
        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenRegisterClientShouldReturnNewClient() {
        String name = "John";
        String email = "john@mail.com";

        when(clientRepository.save(any(Client.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Client registeredClient = clientService.registerClient(name, email);

        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
        verify(clientRepository).save(clientCaptor.capture());
        Client savedClient = clientCaptor.getValue();

        // Проверка механики метода
        assertNotNull(registeredClient);
        assertEquals(name, registeredClient.getName());
        assertEquals(email, registeredClient.getEmail());

        // Проверка результата
        assertEquals(name, savedClient.getName());
        assertEquals(email, savedClient.getEmail());

        verifyNoMoreInteractions(clientRepository);
    }

    @Test
    void whenRegisterClientWithExistingEmailShouldThrowEmailAlreadyExistsException() {
        String name = "John";
        String email = "john@mail.com";

        when(clientRepository.save(any(Client.class))).thenThrow(new DataIntegrityViolationException("Duplicate email"));

        assertThrows(
                EmailAlreadyExistsException.class,
                () -> clientService.registerClient(name, email)
        );

        verify(clientRepository).save(any(Client.class));
        verifyNoMoreInteractions(clientRepository);
    }
}
