package com.brunonegro.product_service.controller;

import com.brunonegro.product_service.dto.CategoryDTO;
import com.brunonegro.product_service.dto.CategoryRequestDTO;
import com.brunonegro.product_service.service.ICategoryService;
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

@Tag(name = "Categorías", description = "Consultar y administrar las categorías de productos")
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    @Autowired
    private ICategoryService categoryService;

    ///////////////////////////////////      GET     ///////////////////////////////////

    @Operation(summary = "Ver todas las categorías",
            description = "Muestra la lista de categorías.")
    @ApiResponse(responseCode = "200", description = "Lista de categorías")
    @GetMapping("/find/all")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public List<CategoryDTO> findAll() {
        return categoryService.findAll();
    }

    @Operation(summary = "Ver una categoría",
            description = "Muestra una categoría según su número.")
    @ApiResponse(responseCode = "200", description = "La categoría")
    @ApiResponse(responseCode = "404", description = "No existe esa categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/find/{id}")
    @PreAuthorize("permitAll()")
    @ResponseStatus(HttpStatus.OK)
    public CategoryDTO findById(@PathVariable int id) {
        return categoryService.findById(id);
    }


    ///////////////////////////////////      POST       ///////////////////////////////////

    @Operation(summary = "Crear una categoría",
            description = "Agrega una categoría nueva. El nombre se guarda en mayúsculas.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Categoría creada")
    @ApiResponse(responseCode = "400", description = "Falta el nombre",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDTO create(@RequestBody CategoryRequestDTO request) {
        return categoryService.create(request);
    }


    ///////////////////////////////////      PUT     ///////////////////////////////////

    @Operation(summary = "Cambiar el nombre de una categoría",
            description = "Actualiza el nombre de una categoría.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Categoría actualizada")
    @ApiResponse(responseCode = "400", description = "Falta el nombre",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe esa categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/update/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.OK)
    public CategoryDTO update(@PathVariable int id, @RequestBody CategoryRequestDTO request) {
        return categoryService.update(id, request);
    }


    ///////////////////////////////////      DELETE     ///////////////////////////////////

    @Operation(summary = "Borrar una categoría",
            description = "Solo se puede borrar una categoría que no tenga productos.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Categoría borrada")
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "No existe esa categoría",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "La categoría todavía tiene productos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) {
        categoryService.delete(id);
    }
}
