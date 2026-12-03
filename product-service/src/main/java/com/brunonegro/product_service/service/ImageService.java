package com.brunonegro.product_service.service;

import com.brunonegro.product_service.exception.ImageNotFoundException;
import com.brunonegro.product_service.exception.InvalidImageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ImageService {

    private static final Map<String, MediaType> TYPES = Map.of(
            "png", MediaType.IMAGE_PNG,
            "jpg", MediaType.IMAGE_JPEG,
            "gif", MediaType.IMAGE_GIF,
            "webp", MediaType.parseMediaType("image/webp"));

    //Solo se sirven los nombres que genera save(): un UUID y una extension conocida, nunca una ruta
    private static final Pattern NAME = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|gif|webp)");

    private final Path dir;

    public ImageService(@Value("${app.upload-dir:uploads}") String dir) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
    }


    ///////////////////////////////// SAVE //////////////////////////////

    //Guarda la imagen con un nombre propio y devuelve ese nombre
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("Elegi una imagen para subir");
        }
        try {
            byte[] content = file.getBytes();
            String extension = detectExtension(content);
            if (extension == null) {
                throw new InvalidImageException("El archivo no es una imagen valida (se aceptan PNG, JPG, GIF y WEBP)");
            }
            String name = UUID.randomUUID() + "." + extension;
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), content);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la imagen", e);
        }
    }


    ///////////////////////////////// LOAD //////////////////////////////

    public Resource load(String name) {
        if (!NAME.matcher(name).matches()) {
            throw new ImageNotFoundException(name);
        }
        Path file = dir.resolve(name);
        if (!Files.isRegularFile(file)) {
            throw new ImageNotFoundException(name);
        }
        return new FileSystemResource(file);
    }

    public MediaType mediaType(String name) {
        return TYPES.get(name.substring(name.lastIndexOf('.') + 1));
    }


    ///////////////////////////////// Helpers //////////////////////////////

    //El tipo se decide por los primeros bytes del archivo: el Content-Type y el nombre los manda el cliente y se pueden falsear
    private String detectExtension(byte[] b) {
        if (startsWith(b, 0x89, 'P', 'N', 'G')) return "png";
        if (startsWith(b, 0xFF, 0xD8, 0xFF)) return "jpg";
        if (startsWith(b, 'G', 'I', 'F', '8')) return "gif";
        if (b.length >= 12 && startsWith(b, 'R', 'I', 'F', 'F')
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }

    private boolean startsWith(byte[] content, int... prefix) {
        if (content.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if ((content[i] & 0xFF) != prefix[i]) return false;
        }
        return true;
    }
}
