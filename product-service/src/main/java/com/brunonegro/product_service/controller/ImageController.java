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

@RestController
@RequestMapping("/api/products/images")
public class ImageController {

    @Autowired
    private ImageService imageService;

    ///////////////////////////////////      POST       ///////////////////////////////////

    //Devuelve solo el nombre del archivo: la direccion publica la arma quien llama
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(@RequestParam("file") MultipartFile file) {
        return Map.of("fileName", imageService.save(file));
    }

    ///////////////////////////////////      GET     ///////////////////////////////////

    //El nombre es un UUID que no se reutiliza, por eso el navegador puede guardarla un mes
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
