package com.brunonegro.sale_service.controller;

import com.brunonegro.sale_service.dto.BuyerDTO;
import com.brunonegro.sale_service.dto.SaleDTO;
import com.brunonegro.sale_service.model.Sale;
import com.brunonegro.sale_service.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import com.brunonegro.sale_service.config.OpenApiConfig.RateLimitResponse;
import com.brunonegro.sale_service.exception.ErrorHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Ventas", description = "Confirmar compras y consultar las ventas")
@RestController
@RequestMapping("/api/sales")
public class SaleController {

    @Autowired
    private SaleService saleService;

    @Operation(summary = "Ver todas las ventas",
            description = "Muestra todas las ventas. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Lista de ventas")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @GetMapping("/find/all")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public List<SaleDTO> findAll() {
        return saleService.findAll();
    }

    @Operation(summary = "Ver una venta",
            description = "Muestra el detalle de una venta. Solo para el administrador.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "La venta")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe esa venta",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @GetMapping("/find/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public SaleDTO findById(@PathVariable Long id) {
        return saleService.findById(id);
    }

    // Clients and guests both buy. cart-service decides whose cart it is: the forwarded token only reads (and empties) the caller's own cart
    @Operation(summary = "Confirmar una compra",
            description = "Convierte un carrito en una venta con los datos de quien compra, y vacía el carrito. "
                    + "Si ese mismo contenido ya se compró, devuelve la venta existente.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Compra registrada")
    @ApiResponse(responseCode = "400", description = "El carrito está vacío o faltan datos del comprador",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "El carrito es de otra persona",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese carrito",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "409", description = "Un producto del carrito ya no está disponible, o el pedido ya se registró",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "429", description = "Demasiados intentos seguidos: hay que esperar unos minutos",
            content = @Content(schema = @Schema(implementation = RateLimitResponse.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @PostMapping("/create")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleDTO create(@RequestParam Long idCarrito, @Valid @RequestBody BuyerDTO buyer) {
        return saleService.save(idCarrito, buyer);
    }

    @Operation(summary = "Corregir una venta",
            description = "Vuelve a armar la venta con el contenido del carrito indicado (idCart). Los datos del comprador no cambian.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Venta actualizada")
    @ApiResponse(responseCode = "400", description = "Los datos están mal escritos o el carrito está vacío",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe la venta o el carrito",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "409", description = "Un producto del carrito ya no está disponible",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "502", description = "Otra parte del sistema respondió mal",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @ApiResponse(responseCode = "503", description = "Otra parte del sistema no está disponible: probar más tarde",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @PutMapping("/update/{idSale}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public SaleDTO update(@PathVariable Long idSale, @RequestBody SaleDTO sale) {
        return saleService.update(idSale, sale);
    }

    @Operation(summary = "Borrar una venta",
            description = "Elimina una venta del registro.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Venta borrada")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe esa venta",
            content = @Content(schema = @Schema(implementation = ErrorHandler.class)))
    @DeleteMapping("/delete/{idSale}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long idSale) {
        saleService.delete(idSale);

    }
}
