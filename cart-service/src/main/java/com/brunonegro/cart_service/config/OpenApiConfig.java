package com.brunonegro.cart_service.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

// Datos generales de la documentación. El servidor es relativo para que "Try it out" pase por el api-gateway
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Carritos", description = "Los carritos de compra de clientes e invitados.", version = "1.0"),
        servers = @Server(url = "/cart-service"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Pegar la llave de acceso (token) que devuelve el ingreso")
public class OpenApiConfig {

    // Cuerpo del 429 que responde el api-gateway (RateLimitFilter)
    public record RateLimitResponse(String message) {
    }
}
