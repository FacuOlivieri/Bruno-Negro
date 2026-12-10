package com.brunonegro.auth_service.controller;

import com.brunonegro.auth_service.dto.AuthenticationRequest;
import com.brunonegro.auth_service.dto.AuthenticationResponseDTO;
import com.brunonegro.auth_service.service.UserDetailsServiceImp;
import com.brunonegro.auth_service.utils.JwtUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import com.brunonegro.auth_service.config.OpenApiConfig.RateLimitResponse;
import com.brunonegro.auth_service.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Ingreso del administrador", description = "Entrar y salir del panel de administración")
@RestController
public class AuthenticationController {

    @Autowired
    private UserDetailsServiceImp userDetailService;

    // false only to serve over plain HTTP on a host other than localhost
    @Value("${COOKIE_SECURE:true}")
    private boolean cookieSecure;

    @Operation(summary = "Ingresar como administrador",
            description = "Se envían usuario y contraseña. Devuelve la llave de acceso (token).")
    @ApiResponse(responseCode = "200", description = "Ingreso correcto")
    @ApiResponse(responseCode = "400", description = "Los datos enviados no se pueden leer",
            content = @Content)
    @ApiResponse(responseCode = "401", description = "El usuario o la contraseña no son correctos, o la cuenta está bloqueada",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @PostMapping("/auth/login")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public AuthenticationResponseDTO login(@RequestBody AuthenticationRequest authenticationRequest,
                                           HttpServletResponse response) {
        AuthenticationResponseDTO login = userDetailService.login(authenticationRequest);
        setTokenCookie(response, login.getToken(), Duration.ofMillis(JwtUtils.DURACION_TOKEN_MS));
        return login;
    }

    // The browser cannot delete an HttpOnly cookie. DELETE, so another site cannot trigger it with a form
    @Operation(summary = "Cerrar la sesión",
            description = "Borra la llave de acceso guardada en el navegador.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @DeleteMapping("/auth/logout")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        setTokenCookie(response, "", Duration.ZERO);
    }

    // api-gateway turns this cookie into the Authorization header
    private void setTokenCookie(HttpServletResponse response, String token, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from("bn_admin_token", token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString());
    }
}
