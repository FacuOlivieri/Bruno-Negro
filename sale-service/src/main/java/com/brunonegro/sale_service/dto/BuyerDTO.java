package com.brunonegro.sale_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

//Datos de contacto que manda quien compra (cliente o invitado); la venta los guarda como foto
@Getter @Setter @Builder @AllArgsConstructor @NoArgsConstructor
public class BuyerDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede pasar de 100 caracteres")
    private String firstName;

    @NotBlank(message = "El apellido es obligatorio")
    @Size(max = 100, message = "El apellido no puede pasar de 100 caracteres")
    private String surname;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email no es válido")
    @Size(max = 254, message = "El email no puede pasar de 254 caracteres")
    private String email;

    @NotBlank(message = "El teléfono es obligatorio")
    @Size(max = 30, message = "El teléfono no puede pasar de 30 caracteres")
    private String cellPhone;

    @NotBlank(message = "La dirección es obligatoria")
    @Size(max = 200, message = "La dirección no puede pasar de 200 caracteres")
    private String address;

}
