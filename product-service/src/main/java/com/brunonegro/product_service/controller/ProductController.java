package com.brunonegro.product_service.controller;

import com.brunonegro.product_service.dto.BulkDiscountRequestDTO;
import com.brunonegro.product_service.dto.BulkPriceRequestDTO;
import com.brunonegro.product_service.dto.ProductDTO;
import com.brunonegro.product_service.dto.ProductRequestDTO;
import com.brunonegro.product_service.dto.ProductSummaryDTO;
import com.brunonegro.product_service.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.brunonegro.product_service.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Productos", description = "Consultar y administrar los productos del catálogo")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService productService;

    ///////////////////////////////////      GET: Filtro de Productos COMPLETOS     ///////////////////////////////////

    @Operation(summary = "Ver todos los productos",
            description = "Muestra el catálogo completo, con precios y descuentos.")
    @ApiResponse(responseCode = "200", description = "Lista de productos")
    @GetMapping("/find/all")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findAll() {
        return productService.findAll();
    }

    @Operation(summary = "Ver un producto",
            description = "Muestra los datos de un producto según su número.")
    @ApiResponse(responseCode = "200", description = "El producto")
    @ApiResponse(responseCode = "404", description = "No existe ese producto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/{id}")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO findById(@PathVariable int id) {
        return productService.findById(id);
    }

    //Varios productos en una sola llamada (la usa cart-service). Los ids que no existen no vuelven
    //"/find/ids" es literal, asi que Spring lo prefiere antes que "/find/{id}"
    @Operation(summary = "Ver varios productos a la vez",
            description = "Muestra los productos pedidos. Los números que no existen no aparecen.")
    @ApiResponse(responseCode = "200", description = "Productos encontrados")
    @ApiResponse(responseCode = "400", description = "Faltan los números de producto o están mal escritos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/ids")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findAllByIds(@RequestParam List<Integer> ids) {
        return productService.findAllByIds(ids);
    }

    @Operation(summary = "Buscar un producto por su código",
            description = "Encuentra el producto que tiene ese código.")
    @ApiResponse(responseCode = "200", description = "El producto")
    @ApiResponse(responseCode = "400", description = "Falta el código",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No hay un producto con ese código",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/code")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO findByCode(@RequestParam String code) {
        return productService.findByCode(code);
    }


    @Operation(summary = "Buscar por categoría y marca",
            description = "Muestra los productos de una marca dentro de una categoría.")
    @ApiResponse(responseCode = "200", description = "Productos encontrados")
    @ApiResponse(responseCode = "400", description = "Falta la marca o la categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No hay productos con esa categoría y marca",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/filter")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findByCategoryAndBrand(@RequestParam String brand,
                                             @RequestParam String category) {
        return productService.findAllByCategoryAndBrand(category, brand);
    }

    @Operation(summary = "Ver los productos de una categoría",
            description = "Si la categoría existe pero está vacía, devuelve una lista vacía.")
    @ApiResponse(responseCode = "200", description = "Productos de la categoría")
    @ApiResponse(responseCode = "400", description = "Falta la categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No existe esa categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/category")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductDTO> findByCategory(@RequestParam String category) {
        return productService.findAllByCategory(category);
    }


    ///////////////////////////////////      GET: Filtro de Productos SUMMARY     ///////////////////////////////////

    @Operation(summary = "Ver la lista resumida de productos",
            description = "Solo código, nombre, precio y marca de cada producto.")
    @ApiResponse(responseCode = "200", description = "Lista resumida")
    @GetMapping("/find/summary/all")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<ProductSummaryDTO> findAllSummary() {
        return productService.findAllSummary();
    }

    @Operation(summary = "Ver el resumen de un producto",
            description = "Solo código, nombre, precio y marca de un producto.")
    @ApiResponse(responseCode = "200", description = "Resumen del producto")
    @ApiResponse(responseCode = "404", description = "No existe ese producto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/summary/{id}")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public ProductSummaryDTO findSummaryById(@PathVariable int id) {
        return productService.findSummaryById(id);
    }



    ///////////////////////////////////      POST       ///////////////////////////////////

    @Operation(summary = "Agregar un producto",
            description = "Carga un producto nuevo en el catálogo. Debe tener una categoría que ya exista.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Producto creado")
    @ApiResponse(responseCode = "400", description = "Los datos están incompletos o mal escritos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe la categoría indicada",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDTO create(@RequestBody ProductRequestDTO request) {
        return productService.create(request);
    }


    ///////////////////////////////////      PUT     ///////////////////////////////////

    @Operation(summary = "Cambiar un producto",
            description = "Reemplaza todos los datos de un producto.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Producto actualizado")
    @ApiResponse(responseCode = "400", description = "Los datos están incompletos o mal escritos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe el producto o la categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public ProductDTO update(@PathVariable int id, @RequestBody ProductRequestDTO request) {
        return productService.update(id, request);
    }

    //Cambios masivos por categoria o marca: devuelven cuantos productos cambiaron
    @Operation(summary = "Subir o bajar precios en grupo",
            description = "Cambia por porcentaje el precio de todos los productos de una categoría o de una marca (una de las dos). Un número positivo sube y uno negativo baja. Devuelve cuántos productos cambiaron.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Cantidad de productos cambiados")
    @ApiResponse(responseCode = "400", description = "El porcentaje no es válido, no se eligió solo categoría o solo marca, o algún producto quedaría sin precio",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe la categoría o no tiene productos para cambiar",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/bulk/prices")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public int updatePrices(@RequestBody BulkPriceRequestDTO request) {
        return productService.updatePrices(request);
    }

    @Operation(summary = "Cambiar descuentos en grupo",
            description = "Pone los descuentos a todos los productos de una categoría o de una marca (una de las dos). Un descuento vacío no se toca y en 0 se quita. Devuelve cuántos productos cambiaron.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Cantidad de productos cambiados")
    @ApiResponse(responseCode = "400", description = "No se cargó ningún descuento, alguno no está entre 0 y 100, o no se eligió solo categoría o solo marca",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe la categoría o no tiene productos para cambiar",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/bulk/discounts")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public int updateDiscounts(@RequestBody BulkDiscountRequestDTO request) {
        return productService.updateDiscounts(request);
    }

    @Operation(summary = "Borrar un producto",
            description = "Quita un producto del catálogo.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Producto borrado")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe ese producto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        productService.delete(id);
    }
}
