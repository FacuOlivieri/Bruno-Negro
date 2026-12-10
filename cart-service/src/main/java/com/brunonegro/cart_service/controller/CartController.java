package com.brunonegro.cart_service.controller;

import com.brunonegro.cart_service.dto.CartDTO;
import com.brunonegro.cart_service.dto.CartProductRequestDTO;
import com.brunonegro.cart_service.dto.CartRequestDTO;
import com.brunonegro.cart_service.service.CartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.brunonegro.cart_service.config.OpenApiConfig.RateLimitResponse;
import com.brunonegro.cart_service.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Carritos", description = "Armar el carrito de compra antes de pagar")
@RestController
@RequestMapping("/api/carts")
public class CartController {

    @Autowired
    private CartService cartService;

    // A client can reach only its own cart (token subject is "client-{id}"), a guest only the one it created ("guest-{uuid}"); an admin can reach any

    ///////////////////////////////////      GET     ///////////////////////////////////

    @Operation(summary = "Ver todos los carritos",
            description = "Muestra todos los carritos. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Lista de carritos")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<CartDTO> findAll() {
        return cartService.findAll();
    }

    @Operation(summary = "Ver un carrito",
            description = "Muestra los productos del carrito con precios y total actuales.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "El carrito")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona o no existe",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese carrito (solo lo ve el administrador)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#id, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO findById(@PathVariable Long id) {
        return cartService.findById(id);
    }

    @Operation(summary = "Ver el carrito de un cliente",
            description = "Busca el carrito por el número de cliente.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "El carrito del cliente")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta pertenece a otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "Ese cliente todavía no tiene carrito",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/user")
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #idUser")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO findByIdUser(@RequestParam Long idUser) {
        return cartService.findByIdUser(idUser);
    }


    ///////////////////////////////////      POST       ///////////////////////////////////

    @Operation(summary = "Crear un carrito",
            description = "Abre un carrito vacío. Un cliente indica su número (idUser); un invitado lo deja vacío.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Carrito creado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "No se puede crear un carrito a nombre de otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese cliente",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/create")
    // A guest may create a cart only without idUser: it can never open one for a client id
    @PreAuthorize("hasRole('ADMIN') or authentication.name == 'client-' + #request.idUser or (hasRole('GUEST') and #request.idUser == null)")
    @ResponseStatus(HttpStatus.CREATED)
    public CartDTO create(@RequestBody CartRequestDTO request, Authentication authentication) {
        return cartService.create(request, authentication.getName());
    }


    ///////////////////////////////////      PUT     ///////////////////////////////////

    @Operation(summary = "Agregar un producto al carrito",
            description = "Suma un producto. Si ya estaba, aumenta la cantidad.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Carrito actualizado")
    @ApiResponse(responseCode = "400", description = "La cantidad debe ser mayor que cero",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona o no existe",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe el carrito o el producto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/add/{idCart}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO addProductToCart(@PathVariable Long idCart, @RequestBody CartProductRequestDTO productRequest) {
        return cartService.addProductToCart(idCart, productRequest);
    }


    ///////////////////////////////////      DELETE     ///////////////////////////////////

    @Operation(summary = "Borrar un carrito",
            description = "Elimina el carrito completo.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Carrito borrado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona o no existe",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese carrito (solo lo ve el administrador)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#id, authentication.name)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        cartService.delete(id);
    }

    @Operation(summary = "Vaciar un carrito",
            description = "Quita todos los productos, pero el carrito sigue existiendo.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Carrito vaciado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona o no existe",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese carrito (solo lo ve el administrador)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/clear/{idCart}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@PathVariable Long idCart) {
        cartService.clear(idCart);
    }

    @Operation(summary = "Quitar un producto del carrito",
            description = "Saca ese producto del carrito.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Carrito actualizado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona o no existe",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe el carrito o el producto no está en él",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/delete/{idCart}/product/{idProduct}")
    @PreAuthorize("hasRole('ADMIN') or @cartService.isOwner(#idCart, authentication.name)")
    @ResponseStatus(HttpStatus.OK)
    public CartDTO deleteProductFromList(@PathVariable Long idCart, @PathVariable Long idProduct) {
        return cartService.deleteProductFromList(idCart, idProduct);
    }
}