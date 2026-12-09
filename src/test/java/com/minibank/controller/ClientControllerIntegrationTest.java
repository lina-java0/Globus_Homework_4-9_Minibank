package com.minibank.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.minibank.dto.client.request.RegisterClientRequest;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class ClientControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private AccountRepository accountRepository;

    private Long testClientId;
    private String testEmail;

    @BeforeEach
    void setUp() {
        accountRepository.deleteAll();
        clientRepository.deleteAll();

        Client client = new Client("Test Client", "test@example.com");
        Client savedClient = clientRepository.save(client);

        testClientId = savedClient.getId();
        testEmail = savedClient.getEmail();
    }

    @Test
    void shouldGetClientById() throws Exception {
        mockMvc.perform(get("/clients/id/{id}", testClientId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testClientId))
                .andExpect(jsonPath("$.name").value("Test Client"))
                .andExpect(jsonPath("$.email").value(testEmail));

        assertThat(clientRepository.findById(testClientId)).isPresent();
    }

    @Test
    void shouldReturnNotFoundWhenClientDoesNotExist() throws Exception {
        mockMvc.perform(get("/clients/id/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldGetClientByEmail() throws Exception {
        mockMvc.perform(get("/clients/email/{email}", testEmail))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(testClientId))
                .andExpect(jsonPath("$.name").value("Test Client"))
                .andExpect(jsonPath("$.email").value(testEmail));
    }

    @Test
    void shouldReturnNotFoundWhenClientEmailDoesNotExist() throws Exception {
        mockMvc.perform(get("/clients/email/{email}", "unknown@example.com"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnTrueWhenClientExists() throws Exception {
        mockMvc.perform(get("/clients/exists")
                        .param("email", testEmail))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true));
    }

    @Test
    void shouldReturnFalseWhenClientDoesNotExist() throws Exception {
        mockMvc.perform(get("/clients/exists")
                        .param("email", "unknown@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false));
    }

    @Test
    void shouldRegisterClient() throws Exception {
        RegisterClientRequest request = new RegisterClientRequest(
                "New Client",
                "new@example.com"
        );

        MvcResult result = mockMvc.perform(post("/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("New Client"))
                .andExpect(jsonPath("$.email").value("new@example.com"))
                .andReturn();

        Long id = extractId(result);

        assertThat(clientRepository.findById(id)).isPresent();
    }

    @Test
    void shouldReturnConflictWhenRegisteringClientWithExistingEmail() throws Exception {
        RegisterClientRequest request = new RegisterClientRequest(
                "Another Client",
                testEmail
        );

        mockMvc.perform(post("/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        assertThat(clientRepository.findAll()).hasSize(1);
    }

    private Long extractId(MvcResult result) throws Exception {
        return ((Number) JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id"
        )).longValue();
    }
}
