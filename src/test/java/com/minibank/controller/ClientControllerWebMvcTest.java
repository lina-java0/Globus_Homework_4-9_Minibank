package com.minibank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.builder.ClientTestDataBuilder;
import com.minibank.dto.client.request.RegisterClientRequest;
import com.minibank.dto.client.response.ClientResponse;
import com.minibank.exception.ExceptionMapper;
import com.minibank.model.Client;
import com.minibank.service.ClientService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClientController.class)
@ActiveProfiles("test")
public class ClientControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ClientService clientService;

    @MockitoBean
    private ExceptionMapper exceptionMapper;

    @Test
    void shouldGetClientById() throws Exception {
        ClientResponse response = new ClientResponse(1L, "Test Client", "test@example.com", List.of());

        when(clientService.getClientById(1L)).thenReturn(response);

        mockMvc.perform(get("/clients/id/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Test Client"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(clientService).getClientById(1L);
        verifyNoMoreInteractions(clientService);
    }

    @Test
    void shouldGetClientByEmail() throws Exception {
        ClientResponse response = new ClientResponse(1L, "Test Client", "test@example.com", List.of());

        when(clientService.getClientByEmail("test@example.com")).thenReturn(response);

        mockMvc.perform(get("/clients/email/{email}", "test@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Test Client"))
                .andExpect(jsonPath("$.email").value("test@example.com"));

        verify(clientService).getClientByEmail("test@example.com");
        verifyNoMoreInteractions(clientService);
    }

    @ParameterizedTest
    @CsvSource({
            "test@example.com, true",
            "unknown@example.com, false"
    })
    void shouldReturnCorrectExistenceStatus(String email, boolean expectedExists) throws Exception {
        when(clientService.existsClientByEmail(email)).thenReturn(expectedExists);

        mockMvc.perform(get("/clients/exists")
                        .param("email", email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(expectedExists));

        verify(clientService).existsClientByEmail(email);
        verifyNoMoreInteractions(clientService);
    }

    @Test
    void shouldRegisterClient() throws Exception {
        String name = "New Client";
        String email = "new@example.com";

        RegisterClientRequest request = new RegisterClientRequest(name, email);

        Client client = new ClientTestDataBuilder()
                .name(name)
                .email(email)
                .build();

        when(clientService.registerClient(name, email)).thenReturn(client);

        mockMvc.perform(post("/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.accounts").isEmpty());

        verify(clientService).registerClient(name, email);
        verifyNoMoreInteractions(clientService);
    }
}
