package com.brunonegro.product_service.controller;

import com.brunonegro.product_service.service.ImageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;
import com.brunonegro.product_service.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Fotos de productos", description = "Subir y mostrar las fotos de los productos")
@RestController
@RequestMapping("/api/products/images")
public class ImageController {

    @Autowired
    private ImageService imageService;

    ///////////////////////////////////      POST       ///////////////////////////////////

    //Devuelve solo el nombre del archivo: la direccion publica la arma quien llama
    @Operation(summary = "Subir una foto",
            description = "Guarda una imagen PNG, JPG, GIF o WEBP de hasta 5 MB. Devuelve el nombre del archivo guardado (fileName).")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Foto guardada")
    @ApiResponse(responseCode = "400", description = "No se eligió un archivo o no es una imagen válida",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Falta iniciar sesión o la sesión venció",
            content = @Content)
    @ApiResponse(responseCode = "403", description = "La cuenta no es de administrador",
            content = @Content)
    @ApiResponse(responseCode = "413", description = "La imagen pesa más de 5 MB",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    // springdoc anuncia JSON si no hay consumes: sin esto "Try it out" no puede mandar el archivo
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = "multipart/form-data",
            schemaProperties = @SchemaProperty(name = "file", schema = @Schema(type = "string", format = "binary"))))
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(@RequestParam("file") MultipartFile file) {
        return Map.of("fileName", imageService.save(file));
    }

    ///////////////////////////////////      GET     ///////////////////////////////////

    //El nombre es un UUID que no se reutiliza, por eso el navegador puede guardarla un mes
    @Operation(summary = "Ver una foto",
            description = "Devuelve la imagen a partir del nombre del archivo.")
    @ApiResponse(responseCode = "200", description = "La imagen",
            content = @Content(mediaType = "image/*", schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "404", description = "No existe esa foto",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{name:.+}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Resource> find(@PathVariable String name) {
        Resource image = imageService.load(name);
        return ResponseEntity.ok()
                .contentType(imageService.mediaType(name))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(image);
    }
}
