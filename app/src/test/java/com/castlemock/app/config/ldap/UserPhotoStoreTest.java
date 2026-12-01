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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class UserPhotoStoreTest {

    @TempDir
    Path directory;

    @Test
    public void testALargePictureIsScaledDown() throws Exception {
        final UserPhotoStore store = new UserPhotoStore(directory);
        store.save("abc123", picture(1200, 1600, "jpg"));

        final BufferedImage stored = ImageIO.read(new ByteArrayInputStream(store.find("abc123").orElseThrow()));
        Assertions.assertEquals(96, stored.getWidth());
        Assertions.assertEquals(UserPhotoStore.SIZE, stored.getHeight());
    }

    @Test
    public void testASmallPictureIsNotEnlarged() throws Exception {
        final UserPhotoStore store = new UserPhotoStore(directory);
        store.save("abc123", picture(40, 30, "png"));

        final BufferedImage stored = ImageIO.read(new ByteArrayInputStream(store.find("abc123").orElseThrow()));
        Assertions.assertEquals(40, stored.getWidth());
        Assertions.assertEquals(30, stored.getHeight());
    }

    @Test
    public void testNoPictureTakesTheStoredOneAway() throws Exception {
        final UserPhotoStore store = new UserPhotoStore(directory);
        store.save("abc123", picture(40, 30, "jpg"));
        store.save("abc123", null);
        Assertions.assertTrue(store.find("abc123").isEmpty());

        store.save("abc123", picture(40, 30, "jpg"));
        store.save("abc123", "not a picture".getBytes());
        Assertions.assertTrue(store.find("abc123").isEmpty());

        store.save("abc123", picture(40, 30, "jpg"));
        store.delete("abc123");
        Assertions.assertTrue(store.find("abc123").isEmpty());
    }

    @Test
    public void testAValueThatIsTooLargeIsNotAPhoto() {
        Assertions.assertNull(UserPhotoStore.scale(new byte[UserPhotoStore.MAX_SOURCE_BYTES + 1]));
        Assertions.assertNull(UserPhotoStore.scale(new byte[0]));
    }

    @Test
    public void testAnIdCannotLeaveTheDirectory() throws Exception {
        final Path inside = Files.createDirectory(directory.resolve("photos"));
        final UserPhotoStore store = new UserPhotoStore(inside);

        store.save("../escaped", picture(40, 30, "jpg"));
        store.save("a/b", picture(40, 30, "jpg"));

        Assertions.assertTrue(store.find("../escaped").isEmpty());
        Assertions.assertFalse(Files.exists(directory.resolve("escaped.jpg")));
        try (java.util.stream.Stream<Path> files = Files.list(inside)) {
            Assertions.assertEquals(0, files.count());
        }
    }

    private static byte[] picture(final int width, final int height, final String format) throws Exception {
        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, format, output);
        return output.toByteArray();
    }

}
