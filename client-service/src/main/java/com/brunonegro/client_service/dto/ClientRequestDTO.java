package com.brunonegro.client_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientRequestDTO {

    @NotBlank private String firstName;
    @NotBlank private String surname;
    @Email @NotBlank private String email;
    // No constraint here: update treats a blank password as "keep the current one"; ClientService checks it per case
    private String password;
    @NotBlank private String cellPhone;
    @NotBlank private String address;
}
