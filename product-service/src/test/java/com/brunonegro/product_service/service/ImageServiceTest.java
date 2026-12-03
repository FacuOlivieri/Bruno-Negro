package com.brunonegro.product_service.service;

import com.brunonegro.product_service.exception.ImageNotFoundException;
import com.brunonegro.product_service.exception.InvalidImageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};

    @TempDir
    Path dir;

    private ImageService imageService;

    @BeforeEach
    void setUp() {
        imageService = new ImageService(dir.toString());
    }

    @Test
    void save_guardaLaImagenConNombrePropioYLaPuedeLeer() throws Exception {
        String name = imageService.save(new MockMultipartFile("file", "foto de mi compu.png", "image/png", PNG));

        assertThat(name).matches("[0-9a-f-]{36}[.]png");
        assertThat(Files.readAllBytes(dir.resolve(name))).isEqualTo(PNG);
        assertThat(imageService.load(name).exists()).isTrue();
        assertThat(imageService.mediaType(name)).isEqualTo(MediaType.IMAGE_PNG);
    }

    @Test
    void save_decidePorElContenidoYNoPorLoQueDiceElCliente() {
        String name = imageService.save(new MockMultipartFile("file", "x.png", "image/png", JPG));

        assertThat(name).endsWith(".jpg");
    }

    @Test
    void save_rechazaUnArchivoQueNoEsImagenAunqueSeLlamePng() {
        byte[] html = "<script>alert(1)</script>".getBytes();

        assertThatThrownBy(() -> imageService.save(new MockMultipartFile("file", "x.png", "image/png", html)))
                .isInstanceOf(InvalidImageException.class);
    }

    @Test
    void save_rechazaUnArchivoVacio() {
        assertThatThrownBy(() -> imageService.save(new MockMultipartFile("file", "x.png", "image/png", new byte[0])))
                .isInstanceOf(InvalidImageException.class);
    }

    @Test
    void load_noSirveRutasNiNombresQueNoGeneroElServicio() throws Exception {
        Files.write(dir.resolve("secreto.png"), PNG);

        assertThatThrownBy(() -> imageService.load("../application.yaml")).isInstanceOf(ImageNotFoundException.class);
        assertThatThrownBy(() -> imageService.load("secreto.png")).isInstanceOf(ImageNotFoundException.class);
        assertThatThrownBy(() -> imageService.load("11111111-1111-1111-1111-111111111111.png"))
                .isInstanceOf(ImageNotFoundException.class);
    }
}
