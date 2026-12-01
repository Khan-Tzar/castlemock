/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castlemock.app.config.ldap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Keeps the photos of the users that come from the directory, one small JPEG file for each user.
 * A photo in the directory can be large, so it is scaled down once, when it is read at the login,
 * and the pages get the small one.
 */
public class UserPhotoStore {

    /** The longer side of a stored photo, in pixels */
    static final int SIZE = 128;
    /** A larger value of the attribute is not taken for a photo */
    static final int MAX_SOURCE_BYTES = 2 * 1024 * 1024;
    /** A picture with more pixels than this is not decoded */
    static final long MAX_SOURCE_PIXELS = 6000L * 6000L;

    private static final Logger LOGGER = LoggerFactory.getLogger(UserPhotoStore.class);
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final String EXTENSION = ".jpg";

    private final Path directory;

    public UserPhotoStore(final Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    /**
     * Stores the photo of the user. A value that is not a picture takes the stored photo away,
     * the same as no value.
     *
     * @param source The picture as it is in the directory, null when the user has none
     */
    public void save(final String userId, final byte[] source) {
        final Optional<Path> file = file(userId);
        if (file.isEmpty()) {
            return;
        }
        final byte[] photo = source == null ? null : scale(source);
        try {
            if (photo == null) {
                Files.deleteIfExists(file.get());
                return;
            }
            if (Files.exists(file.get()) && java.util.Arrays.equals(Files.readAllBytes(file.get()), photo)) {
                return;
            }
            Files.createDirectories(directory);
            // Written next to the file and moved, so a page never reads half a picture
            final Path temporary = Files.createTempFile(directory, userId, ".tmp");
            try {
                Files.write(temporary, photo);
                Files.move(temporary, file.get(), StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException exception) {
            LOGGER.warn("Unable to store the photo of the user with the id {}: {}", userId, exception.toString());
        }
    }

    public Optional<byte[]> find(final String userId) {
        final Optional<Path> file = file(userId);
        if (file.isEmpty() || !Files.isRegularFile(file.get())) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(file.get()));
        } catch (IOException exception) {
            LOGGER.warn("Unable to read the photo of the user with the id {}: {}", userId, exception.toString());
            return Optional.empty();
        }
    }

    public void delete(final String userId) {
        final Optional<Path> file = file(userId);
        if (file.isEmpty()) {
            return;
        }
        try {
            Files.deleteIfExists(file.get());
        } catch (IOException exception) {
            LOGGER.warn("Unable to delete the photo of the user with the id {}: {}", userId, exception.toString());
        }
    }

    // The id becomes a file name, so only an id that cannot leave the directory is used
    private Optional<Path> file(final String userId) {
        if (userId == null || !SAFE_ID.matcher(userId).matches()) {
            return Optional.empty();
        }
        return Optional.of(directory.resolve(userId + EXTENSION));
    }

    /**
     * @return The picture as a JPEG with the longer side of at most {@link #SIZE} pixels, null
     * when the bytes are not a picture that can be read
     */
    static byte[] scale(final byte[] source) {
        if (source.length == 0 || source.length > MAX_SOURCE_BYTES) {
            return null;
        }
        try {
            final BufferedImage image = read(source);
            if (image == null) {
                return null;
            }
            final double factor = Math.min(1.0, (double) SIZE / Math.max(image.getWidth(), image.getHeight()));
            final int width = Math.max(1, (int) Math.round(image.getWidth() * factor));
            final int height = Math.max(1, (int) Math.round(image.getHeight() * factor));
            // JPEG has no transparency, so the picture is drawn on white
            final BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            final Graphics2D graphics = scaled.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, width, height);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.drawImage(image.getScaledInstance(width, height, java.awt.Image.SCALE_SMOOTH), 0, 0, null);
            } finally {
                graphics.dispose();
            }
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            return ImageIO.write(scaled, "jpg", output) ? output.toByteArray() : null;
        } catch (IOException | RuntimeException exception) {
            LOGGER.debug("A photo from the directory cannot be read as a picture: {}", exception.toString());
            return null;
        }
    }

    // The size is read before the pixels, a small file can describe a picture that fills the memory
    private static BufferedImage read(final byte[] source) throws IOException {
        try (javax.imageio.stream.ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(source))) {
            final java.util.Iterator<javax.imageio.ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            final javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_SOURCE_PIXELS) {
                    return null;
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

}
