package com.brunonegro.client_service.controller;

import com.brunonegro.client_service.config.SecurityConfig;
import com.brunonegro.client_service.dto.ClientDTO;
import com.brunonegro.client_service.exception.InvalidPasswordException;
import com.brunonegro.client_service.service.ClientService;
import com.brunonegro.client_service.utils.JwtUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClientController.class)
@Import(SecurityConfig.class)
class ClientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClientService clientService;

    @MockitoBean
    private JwtUtils jwtUtils;

    @Test
    @WithMockUser(username = "client-1")
    void ownerReadsOwnProfile() throws Exception {
        when(clientService.findById(1L)).thenReturn(ClientDTO.builder().idClient(1L).build());

        mockMvc.perform(get("/api/clients/find/1"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "client-2")
    void anotherClientIsForbiddenNotServerError() throws Exception {
        mockMvc.perform(get("/api/clients/find/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void signUpWithoutPasswordIsBadRequest() throws Exception {
        when(clientService.create(any())).thenThrow(new InvalidPasswordException("La contraseña es obligatoria."));

        mockMvc.perform(post("/api/clients/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Ana","surname":"Paz","email":"ana@mail.com",
                                 "cellPhone":"11","address":"Calle 1"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La contraseña es obligatoria."));
    }

    @Test
    void signUpWithBlankFieldsReportsTheFailingFields() throws Exception {
        mockMvc.perform(post("/api/clients/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"","surname":"Paz","email":"no-es-un-email",
                                 "password":"12345678","cellPhone":"11","address":"Calle 1"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("firstName")))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("email")));
    }
}
