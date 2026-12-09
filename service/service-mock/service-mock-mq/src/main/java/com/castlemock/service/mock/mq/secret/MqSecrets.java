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

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The passwords of the brokers. A password is kept in a file of its own, next to the projects and
 * not in them: it is not part of a project that is read, exported, copied to git or kept in the
 * history, and it is never written to the log. Only the connection to the broker reads it.
 * @since 2.2
 */
@Component
public class MqSecrets {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    @Value(value = "${base.file.directory}")
    private String baseDirectory;

    /** @return The password kept for the project, when there is one */
    public Optional<String> read(final String projectId) {
        final Path file = file(projectId);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("The password of the broker cannot be read", e);
        }
    }

    public boolean isSet(final String projectId) {
        return Files.isRegularFile(file(projectId));
    }

    /** Keeps the password; an empty one takes away what is kept */
    public void save(final String projectId, final String password) {
        final Path file = file(projectId);
        if (password == null || password.isEmpty()) {
            delete(projectId);
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, password, StandardCharsets.UTF_8);
            try {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException e) {
                // A file system without such permissions keeps the file as it is
            }
        } catch (IOException e) {
            throw new UncheckedIOException("The password of the broker cannot be kept", e);
        }
    }

    public void delete(final String projectId) {
        try {
            Files.deleteIfExists(file(projectId));
        } catch (IOException e) {
            throw new UncheckedIOException("The password of the broker cannot be taken away", e);
        }
    }

    private Path file(final String projectId) {
        if (projectId == null || !ID.matcher(projectId).matches()) {
            throw new IllegalArgumentException("Not the id of a project");
        }
        return Path.of(baseDirectory, "mq", "secret", projectId + ".secret");
    }
}
