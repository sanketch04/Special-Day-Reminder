package com.sdr.allUtils;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.servlet.http.HttpServletRequest;

import org.springframework.web.multipart.MultipartFile;

/**
 * Accepts only decodable JPEG/PNG images, enforces size/dimension limits,
 * assigns a server-generated name, and re-encodes to PNG to discard metadata
 * and trailing/polyglot payloads.
 */
public final class ProfileImageUtil {

    private static final long MAX_FILE_SIZE = 2L * 1024L * 1024L;
    private static final int MAX_DIMENSION = 4096;
    private static final long MAX_PIXELS = 16L * 1024L * 1024L;

    private ProfileImageUtil() {
    }

    public static String saveImage(
            MultipartFile upload,
            HttpServletRequest request,
            String relativeDirectory) throws IOException {

        if (upload == null || upload.isEmpty()) {
            return null;
        }
        if (upload.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("Image must be 2 MB or smaller.");
        }

        // Only application-controlled upload locations are accepted.
        if (relativeDirectory == null
                || !relativeDirectory.matches("(uploads/(profile|admin)|assets/festivals/[a-z]+)")) {
            throw new IllegalArgumentException("Invalid image destination.");
        }

        String webRoot = request.getServletContext().getRealPath("/");
        if (webRoot == null) {
            throw new IOException("The web application storage path is unavailable.");
        }

        Path root = Paths.get(webRoot).toAbsolutePath().normalize();
        Path directory = root.resolve(relativeDirectory).normalize();
        if (!directory.startsWith(root)) {
            throw new IllegalArgumentException("Invalid image destination.");
        }
        Files.createDirectories(directory);

        byte[] bytes = upload.getBytes();
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                throw new IllegalArgumentException("The uploaded file is not a supported image.");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Only valid JPEG and PNG images are accepted.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!"jpeg".equals(format) && !"jpg".equals(format) && !"png".equals(format)) {
                    throw new IllegalArgumentException("Only JPEG and PNG images are accepted.");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0
                        || width > MAX_DIMENSION
                        || height > MAX_DIMENSION
                        || (long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException("Image dimensions are too large.");
                }

                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw new IllegalArgumentException("The uploaded file is not a valid image.");
                }

                String fileName = UUID.randomUUID().toString().replace("-", "") + ".png";
                Path destination = directory.resolve(fileName).normalize();
                if (!destination.startsWith(directory)) {
                    throw new IllegalArgumentException("Invalid image destination.");
                }
                if (!ImageIO.write(image, "png", destination.toFile())) {
                    throw new IOException("Image encoding is unavailable.");
                }
                return fileName;
            } finally {
                reader.dispose();
            }
        }
    }
}
