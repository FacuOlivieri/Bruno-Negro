package com.brunonegro.client_service.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Builder
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginDTO {

    @NotBlank private String email;
    @NotBlank private String password;

}
