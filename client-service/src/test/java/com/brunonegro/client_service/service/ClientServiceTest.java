package com.brunonegro.client_service.service;

import com.brunonegro.client_service.dto.ClientRequestDTO;
import com.brunonegro.client_service.exception.InvalidPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class ClientServiceTest {

    @InjectMocks
    private ClientService clientService;

    @Test
    void createRejectsShortPassword() {
        ClientRequestDTO request = ClientRequestDTO.builder().email("ana@mail.com").password("1234567").build();

        assertThrows(InvalidPasswordException.class, () -> clientService.create(request));
    }
}
