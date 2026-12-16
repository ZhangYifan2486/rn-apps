package com.example.javacustom.service;

import com.example.javacustom.support.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PropertyIconServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesValidatedRasterImageWithGeneratedName() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", output);
        PropertyIconService service = new PropertyIconService(temporaryDirectory.toString());

        String url = service.upload(new MockMultipartFile(
                "file", "user-name.png", "image/png", output.toByteArray()));

        assertTrue(url.matches("/public/property-icons/[0-9a-f-]{36}\\.png"));
        Path storedFile = temporaryDirectory.resolve(Path.of(url).getFileName());
        assertTrue(Files.exists(storedFile));
        assertEquals(output.size(), Files.size(storedFile));
    }

    @Test
    void rejectsFilesWhoseContentIsNotAnImage() {
        PropertyIconService service = new PropertyIconService(temporaryDirectory.toString());
        MockMultipartFile fakeImage = new MockMultipartFile(
                "file", "image.png", "image/png", "not an image".getBytes());

        assertThrows(BusinessException.class, () -> service.upload(fakeImage));
    }
}
