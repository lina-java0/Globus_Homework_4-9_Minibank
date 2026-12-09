package com.minibank.service;

import com.minibank.dto.client.response.ClientResponse;
import com.minibank.exception.custom_exceptions.ClientNotFoundException;
import com.minibank.exception.custom_exceptions.EmailAlreadyExistsException;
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
public class ClientServiceTest {

    @Mock
    private ClientRepository clientRepository;

    @InjectMocks
    private ClientService clientService;

    @Test
    void whenGetClientByIdShouldReturnClient() {
        Long clientId = 1L;
        Client client = new Client("John", "john@mail.com");

        when(clientRepository.findWithAccountsById(clientId)).thenReturn(Optional.of(client));

        ClientResponse response = clientService.getClientById(clientId);

        assertNotNull(response);
        assertEquals("John", response.name());
        assertEquals("john@mail.com", response.email());
        assertTrue(response.accounts().isEmpty());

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
    void whenGetClientByEmailShouldReturnClient() {
        String email = "john@mail.com";
        Client client = new Client("John", email);

        when(clientRepository.findWithAccountsByEmail(email)).thenReturn(Optional.of(client));

        ClientResponse response = clientService.getClientByEmail(email);

        assertNotNull(response);
        assertEquals("John", response.name());
        assertEquals(email, response.email());
        assertTrue(response.accounts().isEmpty());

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

        assertNotNull(registeredClient);
        assertEquals(name, registeredClient.getName());
        assertEquals(email, registeredClient.getEmail());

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
