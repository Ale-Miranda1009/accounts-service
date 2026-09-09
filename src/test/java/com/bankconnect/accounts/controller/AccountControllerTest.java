package com.bankconnect.accounts.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bankconnect.accounts.dto.AccountRequest;
import com.bankconnect.accounts.dto.AccountResponse;
import com.bankconnect.accounts.dto.AccountStatusRequest;
import com.bankconnect.accounts.entity.AccountStatus;
import com.bankconnect.accounts.exception.BusinessException;
import com.bankconnect.accounts.exception.ResourceNotFoundException;
import com.bankconnect.accounts.service.AccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccountService accountService;

    @Test
    @DisplayName("POST /accounts devuelve 201 con la cuenta creada")
    void createShouldReturnCreated() throws Exception {
        AccountRequest request = new AccountRequest("ES-0001", new BigDecimal("1500.00"), 1L);
        AccountResponse response = new AccountResponse(10L, "ES-0001", new BigDecimal("1500.00"),
                AccountStatus.ACTIVE, 1L, "Ana Martinez", LocalDateTime.now());
        when(accountService.create(any(AccountRequest.class))).thenReturn(response);

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.accountNumber").value("ES-0001"))
                .andExpect(jsonPath("$.customerName").value("Ana Martinez"));
    }

    @Test
    @DisplayName("POST /accounts devuelve 400 y el detalle de los campos invalidos")
    void createShouldReturnBadRequestOnInvalidPayload() throws Exception {
        AccountRequest request = new AccountRequest("", new BigDecimal("-10.00"), null);

        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.accountNumber").exists())
                .andExpect(jsonPath("$.fieldErrors.initialBalance").exists())
                .andExpect(jsonPath("$.fieldErrors.customerId").exists());

        verify(accountService, never()).create(any(AccountRequest.class));
    }

    @Test
    @DisplayName("GET /accounts/{id} devuelve 404 cuando la cuenta no existe")
    void findByIdShouldReturnNotFound() throws Exception {
        when(accountService.findById(99L)).thenThrow(ResourceNotFoundException.of("Cuenta", 99L));

        mockMvc.perform(get("/accounts/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/accounts/99"))
                .andExpect(jsonPath("$.message").value("Cuenta no encontrado con id: 99"));
    }

    @Test
    @DisplayName("POST /accounts devuelve 400 cuando el cuerpo no es un JSON valido")
    void createShouldReturnBadRequestOnMalformedJson() throws Exception {
        mockMvc.perform(post("/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ esto no es json }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(accountService, never()).create(any(AccountRequest.class));
    }

    @Test
    @DisplayName("GET /accounts/{id} devuelve 400 cuando el id no es un numero")
    void findByIdShouldReturnBadRequestOnInvalidId() throws Exception {
        mockMvc.perform(get("/accounts/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("PATCH /accounts/{id}/status devuelve 200 con el estado nuevo")
    void changeStatusShouldReturnUpdatedAccount() throws Exception {
        AccountStatusRequest request = new AccountStatusRequest(AccountStatus.DELETED);
        AccountResponse response = new AccountResponse(1L, "ES-0001", BigDecimal.ZERO,
                AccountStatus.DELETED, 1L, "Ana Martinez", LocalDateTime.now());
        when(accountService.changeStatus(any(Long.class), any(AccountStatusRequest.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/accounts/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELETED"));
    }

    @Test
    @DisplayName("PATCH /accounts/{id}/status devuelve 422 si la cuenta todavia tiene saldo")
    void changeStatusShouldReturnUnprocessableWhenBalanceRemains() throws Exception {
        AccountStatusRequest request = new AccountStatusRequest(AccountStatus.DELETED);
        when(accountService.changeStatus(any(Long.class), any(AccountStatusRequest.class)))
                .thenThrow(new BusinessException("No se puede eliminar la cuenta 1 porque todavia tiene saldo"));

        mockMvc.perform(patch("/accounts/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    @DisplayName("PATCH /accounts/{id}/status devuelve 400 si no se envia el estado")
    void changeStatusShouldReturnBadRequestWhenStatusMissing() throws Exception {
        mockMvc.perform(patch("/accounts/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status").exists());

        verify(accountService, never()).changeStatus(any(Long.class), any(AccountStatusRequest.class));
    }
}
