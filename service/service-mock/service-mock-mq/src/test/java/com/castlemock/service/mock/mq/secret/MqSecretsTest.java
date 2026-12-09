/*
 * Copyright 2015 Karl Dahlgren
 *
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
package com.castlemock.service.mock.mq.secret;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqSecretsTest {

    @TempDir
    Path folder;

    private MqSecrets secrets;

    @BeforeEach
    void setup() {
        secrets = new MqSecrets();
        ReflectionTestUtils.setField(secrets, "baseDirectory", folder.toString());
    }

    @Test
    @DisplayName("A password is kept in a file that only the owner reads, and read back as it was")
    void testSaveAndRead() throws Exception {
        assertFalse(secrets.isSet("project1"));
        assertEquals(Optional.empty(), secrets.read("project1"));

        secrets.save("project1", "p@ss word=\"1\"");

        assertTrue(secrets.isSet("project1"));
        assertEquals(Optional.of("p@ss word=\"1\""), secrets.read("project1"));
        final Path file = folder.resolve("mq").resolve("secret").resolve("project1.secret");
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
    }

    @Test
    @DisplayName("An empty password takes the kept one away")
    void testEmptyTakesAway() {
        secrets.save("project1", "one");
        secrets.save("project1", "");
        assertFalse(secrets.isSet("project1"));
        secrets.save("project1", "two");
        secrets.delete("project1");
        assertFalse(secrets.isSet("project1"));
    }

    @Test
    @DisplayName("What is not the id of a project is refused: no file outside the folder")
    void testBadId() {
        assertThrows(IllegalArgumentException.class, () -> secrets.save("../../etc/x", "one"));
        assertThrows(IllegalArgumentException.class, () -> secrets.read("a/b"));
        assertThrows(IllegalArgumentException.class, () -> secrets.isSet(null));
    }
}
