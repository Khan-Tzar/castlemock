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


package com.castlemock.app.config.monitoring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The data folder holds every project, user and event. When it cannot be read and written,
 * Castle Mock cannot serve, whatever else still answers.
 */
@Component("dataFolder")
public class DataFolderHealthIndicator implements HealthIndicator {

    private static final String PROBE = ".health-check";

    private final Path directory;

    public DataFolderHealthIndicator(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.directory = Path.of(baseFileDirectory);
    }

    @Override
    public Health health() {
        final Path probe = directory.resolve(PROBE);
        try {
            Files.createDirectories(directory);
            Files.writeString(probe, "ok", StandardCharsets.UTF_8);
            final boolean read = "ok".equals(Files.readString(probe, StandardCharsets.UTF_8));
            Files.deleteIfExists(probe);
            return (read ? Health.up() : Health.down().withDetail("reason", "What was written could not be read back"))
                    .withDetail("path", directory.toString())
                    .build();
        } catch (Exception exception) {
            return Health.down()
                    .withDetail("path", directory.toString())
                    .withDetail("reason", exception.toString())
                    .build();
        }
    }

}
