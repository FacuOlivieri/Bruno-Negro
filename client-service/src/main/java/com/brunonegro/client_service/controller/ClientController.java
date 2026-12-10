package com.brunonegro.client_service.controller;

import com.brunonegro.client_service.dto.ClientRequestDTO;
import com.brunonegro.client_service.dto.ClientDTO;
import com.brunonegro.client_service.dto.ClientForSaleResponseDTO;
import com.brunonegro.client_service.dto.LoginDTO;
import com.brunonegro.client_service.dto.LoginResponseDTO;
import com.brunonegro.client_service.service.ClientService;
import com.brunonegro.client_service.utils.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import com.brunonegro.client_service.config.OpenApiConfig.RateLimitResponse;
import com.brunonegro.client_service.exception.ClientNotFoundResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Clientes", description = "Crear la cuenta, ingresar y ver o cambiar los datos personales")
@RestController
@RequestMapping("/api/clients")
public class ClientController {

    @Autowired
    private ClientService clientService;

    @Autowired
    private JwtUtils jwtUtils;

    // false only to serve over plain HTTP on a host other than localhost
    @Value("${COOKIE_SECURE:true}")
    private boolean cookieSecure;


    /////////////////////// Get ///////////////////////


    @Operation(summary = "Ver todos los clientes",
            description = "Muestra la lista completa de clientes. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Lista de clientes")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<ClientDTO> findAll() {
        return clientService.findAll();
    }

    // The "Mi cuenta" screen reads the client's own profile (token subject is "client-{id}")
    @Operation(summary = "Ver los datos de un cliente",
            description = "Muestra los datos de una cuenta. Cada cliente ve solo la suya; el administrador, cualquiera.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Datos del cliente")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta pertenece a otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese cliente",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientDTO findById(@PathVariable long id) {
        return clientService.findById(id);
    }

    // cart-service and sale-service call it forwarding the caller's token. It never returns the email
    @Operation(summary = "Ver los datos de un cliente para una venta",
            description = "Muestra nombre, teléfono y dirección, sin el email. Lo usan el carrito y las ventas.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Datos de contacto del cliente")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta pertenece a otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese cliente",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @GetMapping("/find/{id}/for-sale")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientForSaleResponseDTO findForSaleById(@PathVariable long id) {
        return clientService.findForSaleById(id);
    }

    @Operation(summary = "Buscar un cliente por su email",
            description = "Encuentra la cuenta que usa ese email. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Datos del cliente")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe un cliente con ese email",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @GetMapping("/find/email")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public Optional<ClientDTO> findByEmail(@RequestParam String email) {
        return clientService.findByEmail(email);
    }






    /////////////////////// Post ///////////////////////




    @Operation(summary = "Crear una cuenta",
            description = "Registra un cliente nuevo. La contraseña debe tener al menos 8 caracteres.")
    @ApiResponse(responseCode = "201", description = "Cuenta creada")
    @ApiResponse(responseCode = "400", description = "Falta un dato, el email está mal escrito o la contraseña es muy corta",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "409", description = "Ya hay una cuenta con ese email",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @PostMapping("/create")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDTO create(@Valid @RequestBody ClientRequestDTO request) {
        return clientService.create(request);
    }

    @Operation(summary = "Ingresar a la cuenta",
            description = "Se envían email y contraseña. Devuelve los datos del cliente y la llave de acceso (token).")
    @ApiResponse(responseCode = "200", description = "Ingreso correcto")
    @ApiResponse(responseCode = "400", description = "Falta el email o la contraseña",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "401", description = "El email o la contraseña no son correctos",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @PostMapping("/loginRequest")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public LoginResponseDTO loginRequest(@Valid @RequestBody LoginDTO login, HttpServletResponse response){
        LoginResponseDTO result = clientService.loginAutentification(login);
        setTokenCookie(response, "bn_client_token", result.getToken(), Duration.ofMillis(JwtUtils.DURACION_TOKEN_MS));
        return result;
    }

    // A visitor without an account gets a guest token in its own cookie (7 days) so it can use the cart
    @Operation(summary = "Entrar como invitado",
            description = "Permite usar el carrito y comprar sin crear una cuenta. La llave de acceso queda guardada en el navegador.")
    @ApiResponse(responseCode = "204", description = "Listo, ya se puede comprar como invitado")
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @PostMapping("/guest")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guest(HttpServletResponse response) {
        setTokenCookie(response, "bn_guest_token", jwtUtils.guestTokenCreation(),
                Duration.ofMillis(JwtUtils.DURACION_TOKEN_INVITADO_MS));
    }

    /////////////////////// Put ///////////////////////


    // A client can edit only its own account (token subject is "client-{id}"); an admin can edit any
    @Operation(summary = "Cambiar los datos de una cuenta",
            description = "Actualiza los datos del cliente. Si la contraseña se deja vacía, se mantiene la actual.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Datos actualizados")
    @ApiResponse(responseCode = "400", description = "Falta un dato, el email está mal escrito o la contraseña es muy corta",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta pertenece a otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese cliente",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @ApiResponse(responseCode = "409", description = "Ese email ya lo usa otra cuenta",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #id")
    @ResponseStatus(HttpStatus.OK)
    public ClientDTO update(@PathVariable long id, @Valid @RequestBody ClientRequestDTO request) {
        return clientService.update(id, request);
    }



    /////////////////////// Delete ///////////////////////


    @Operation(summary = "Borrar un cliente",
            description = "Elimina la cuenta de un cliente. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Cliente borrado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese cliente",
            content = @Content(schema = @Schema(implementation = ClientNotFoundResponse.class)))
    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        clientService.delete(id);
    }

    // The browser cannot delete an HttpOnly cookie. DELETE, so another site cannot trigger it with a form
    @Operation(summary = "Cerrar la sesión",
            description = "Borra la llave de acceso guardada en el navegador.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @DeleteMapping("/logout")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        setTokenCookie(response, "bn_client_token", "", Duration.ZERO);
    }


    // api-gateway turns these cookies into the Authorization header
    private void setTokenCookie(HttpServletResponse response, String name, String token, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString());
    }
}
