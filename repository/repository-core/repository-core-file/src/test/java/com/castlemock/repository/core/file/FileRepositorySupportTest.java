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

import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.repository.core.file.user.model.UserFile;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;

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

    @Test
    public void testSaveAndLoad() throws IOException {
        fileRepositorySupport.save(user("one"), directory.resolve("one.user").toString());
        fileRepositorySupport.save(user("two"), directory.resolve("two.user").toString());
        // Saved again: the file is replaced
        fileRepositorySupport.save(user("two"), directory.resolve("two.user").toString());

        final Collection<UserFile> users = fileRepositorySupport.load(UserFile.class, directory.toString(), ".user");

        Assertions.assertEquals(List.of("one", "two"), users.stream().map(UserFile::getId).sorted().toList());
        Assertions.assertEquals(List.of("one.user", "two.user"), fileNames());
    }

    @Test
    public void testSaveText() throws IOException {
        fileRepositorySupport.save(directory.toString(), "resource.wsdl", "first");
        fileRepositorySupport.save(directory.toString(), "resource.wsdl", "second");

        Assertions.assertEquals("second", fileRepositorySupport.load(directory.toString(), "resource.wsdl"));
        Assertions.assertEquals(List.of("resource.wsdl"), fileNames());
    }

    @Test
    public void testSaveFailsWithoutLeftover() throws IOException {
        // The name is taken by a directory that is not empty
        final Path folder = Files.createDirectory(directory.resolve("one.user"));
        Files.createFile(folder.resolve("file"));

        Assertions.assertThrows(IllegalStateException.class,
                () -> fileRepositorySupport.save(user("one"), folder.toString()));
        Assertions.assertThrows(IllegalStateException.class,
                () -> fileRepositorySupport.save(directory.toString(), "one.user", "text"));

        Assertions.assertEquals(List.of("one.user"), fileNames());
    }

    @Test
    public void testLoadSkipsAFileThatIsNotComplete() throws IOException {
        fileRepositorySupport.save(user("one"), directory.resolve("one.user").toString());
        // A file that was cut in the middle of the writing
        final String complete = Files.readString(directory.resolve("one.user"));
        Files.writeString(directory.resolve("cut.user"), complete.substring(0, complete.length() / 2));
        Files.writeString(directory.resolve("empty.user"), "");

        final Collection<UserFile> users = fileRepositorySupport.load(UserFile.class, directory.toString(), ".user");

        Assertions.assertEquals(List.of("one"), users.stream().map(UserFile::getId).toList());
        // The files stay where they are, somebody may want to look at them
        Assertions.assertEquals(List.of("cut.user", "empty.user", "one.user"), fileNames());
    }

    @Test
    public void testLoadRemovesHalfWrittenFiles() throws IOException {
        fileRepositorySupport.save(user("one"), directory.resolve("one.user").toString());
        Files.writeString(directory.resolve("two.user.0b4f6a52-1f0c-4c55-9a43-0d2b1c8e7f10.tmp"), "<user><id>tw");
        // Not a file of this repository
        Files.writeString(directory.resolve("notes.tmp"), "kept");

        final Collection<UserFile> users = fileRepositorySupport.load(UserFile.class, directory.toString(), ".user");

        Assertions.assertEquals(1, users.size());
        Assertions.assertEquals(List.of("notes.tmp", "one.user"), fileNames());
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private static UserFile user(final String id) {
        return UserFile.builder()
                .id(id)
                .username(id)
                .password("password")
                .status(Status.ACTIVE)
                .role(Role.READER)
                .created(new Date())
                .updated(new Date())
                .build();
    }


    /** A stored state with an entity does not read a file of the server (CASTLEMOCK-0072) */
    @Test
    public void testParseDoesNotReadExternalEntity() throws IOException {
        final Path secret = Files.writeString(directory.resolve("secret.txt"), "top-secret");
        fileRepositorySupport.save(user("one"), directory.resolve("one.user").toString());
        final String stored = Files.readString(directory.resolve("one.user"));
        final int root = stored.startsWith("<?xml") ? stored.indexOf("?>") + 2 : 0;
        final String content = (stored.substring(0, root) + "<!DOCTYPE user [<!ENTITY file SYSTEM \"" + secret.toUri()
                + "\">]>" + stored.substring(root)).replace(">one<", ">&file;<");
        Assertions.assertTrue(content.contains("&file;"), content);

        for (boolean strict : new boolean[]{false, true}) {
            try {
                final UserFile user = strict ? fileRepositorySupport.parseStrict(UserFile.class, content)
                        : fileRepositorySupport.parse(UserFile.class, content);
                Assertions.assertNotEquals("top-secret", user.getId());
                Assertions.assertNotEquals("top-secret", user.getUsername());
            } catch (IllegalStateException | IllegalArgumentException refused) {
                // Refused is as good as not read
            }
        }
    }

}
