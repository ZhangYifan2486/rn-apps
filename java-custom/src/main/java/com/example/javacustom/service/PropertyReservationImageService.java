package com.example.javacustom.service;

import com.example.javacustom.config.WebMvcConfig;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.UUID;

/**
 * 校验并保存预定物品图片，文件存放在 java-custom/public/images 下。
 */
@Service
public class PropertyReservationImageService {

    private static final long MAX_FILE_SIZE = 5_000_000;
    private static final int MAX_IMAGE_DIMENSION = 4096;
    private static final String URL_PREFIX = "/public/images/";

    private final Path imageDirectory;

    public PropertyReservationImageService(
            @Value("${app.property-reservation-image-directory:}") String directory) {
        Path configuredPath = (directory == null || directory.isBlank())
                ? WebMvcConfig.resolvePublicDir().resolve("images")
                : Paths.get(directory);
        this.imageDirectory = configuredPath.isAbsolute()
                ? configuredPath.normalize()
                : WebMvcConfig.resolveModuleDir().resolve(configuredPath).normalize();
    }

    public String upload(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请选择物品图片");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "物品图片不能超过 5 MB");
        }

        byte[] content = file.getBytes();
        if (content.length == 0 || content.length > MAX_FILE_SIZE) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "物品图片大小无效");
        }
        String extension = detectExtension(content);
        validateImage(content);

        String fileName = UUID.randomUUID() + extension;
        Files.createDirectories(imageDirectory);
        Files.write(imageDirectory.resolve(fileName), content, StandardOpenOption.CREATE_NEW);
        return URL_PREFIX + fileName;
    }

    private String detectExtension(byte[] content) {
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89
                && content[1] == 0x50
                && content[2] == 0x4E
                && content[3] == 0x47
                && content[4] == 0x0D
                && content[5] == 0x0A
                && content[6] == 0x1A
                && content[7] == 0x0A) {
            return ".png";
        }
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (content.length >= 6) {
            String signature = new String(content, 0, 6, StandardCharsets.US_ASCII);
            if ("GIF87a".equals(signature) || "GIF89a".equals(signature)) {
                return ".gif";
            }
        }
        throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "仅支持 PNG、JPG 或 GIF 格式的图片");
    }

    private void validateImage(byte[] content) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) {
                throw invalidImage();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidImage();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) {
                    throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                            "图片的宽高不能超过 " + MAX_IMAGE_DIMENSION + " 像素");
                }
                if (reader.read(0) == null) {
                    throw invalidImage();
                }
            } finally {
                reader.dispose();
            }
        } catch (IIOException e) {
            throw invalidImage();
        } catch (IOException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "图片读取失败");
        }
    }

    private BusinessException invalidImage() {
        return new BusinessException(ApiResponse.CODE_BAD_REQUEST, "图片内容无效或无法识别");
    }
}
