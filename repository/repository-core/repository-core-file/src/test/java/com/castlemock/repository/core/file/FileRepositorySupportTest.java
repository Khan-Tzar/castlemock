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

package com.castlemock.repository.core.file;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class FileRepositorySupportTest {

    private final FileRepositorySupport fileRepositorySupport = new FileRepositorySupport();

    @TempDir
    private Path directory;

    @Test
    public void testDelete() throws IOException {
        final Path file = Files.createFile(directory.resolve("response.res"));

        fileRepositorySupport.delete(file.toString());

        Assertions.assertFalse(Files.exists(file));
    }

    @Test
    public void testDeleteInDirectory() throws IOException {
        final Path file = Files.createFile(directory.resolve("response.res"));

        fileRepositorySupport.delete(directory.toString(), "response.res");

        Assertions.assertFalse(Files.exists(file));
    }

    @Test
    public void testDeleteMissingFile() {
        final Path file = directory.resolve("missing.res");

        Assertions.assertDoesNotThrow(() -> fileRepositorySupport.delete(file.toString()));
        Assertions.assertDoesNotThrow(() -> fileRepositorySupport.delete(directory.toString(), "missing.res"));
    }

    @Test
    public void testDeleteFails() throws IOException {
        // A directory that is not empty cannot be deleted
        final Path folder = Files.createDirectory(directory.resolve("folder"));
        Files.createFile(folder.resolve("response.res"));

        final IllegalStateException exception = Assertions.assertThrows(IllegalStateException.class,
                () -> fileRepositorySupport.delete(folder.toString()));

        Assertions.assertTrue(exception.getMessage().contains(folder.toString()));
        Assertions.assertNotNull(exception.getCause());
        Assertions.assertTrue(Files.exists(folder));
    }

}
