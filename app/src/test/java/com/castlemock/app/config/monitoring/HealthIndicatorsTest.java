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

import com.castlemock.model.core.service.project.ProjectServiceFacade;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.core.env.Environment;

import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class HealthIndicatorsTest {

    @TempDir
    Path directory;

    @Test
    public void testDataFolder() throws Exception {
        final Health up = new DataFolderHealthIndicator(directory.toString()).health();
        Assertions.assertEquals(Status.UP, up.getStatus());
        // Nothing is left behind
        try (var files = Files.list(directory)) {
            Assertions.assertEquals(0, files.count());
        }

        // A file where the folder should be: nothing can be written there
        final Path file = Files.writeString(directory.resolve("file"), "x");
        final Health down = new DataFolderHealthIndicator(file.resolve("data").toString()).health();
        Assertions.assertEquals(Status.DOWN, down.getStatus());
        Assertions.assertNotNull(down.getDetails().get("reason"));
    }

    @Test
    public void testMocks() {
        final ProjectServiceFacade facade = Mockito.mock(ProjectServiceFacade.class);
        Mockito.when(facade.findAll()).thenReturn(List.of());
        Assertions.assertEquals(Status.UP, new MocksHealthIndicator(facade).health().getStatus());

        Mockito.when(facade.findAll()).thenThrow(new IllegalStateException("broken"));
        Assertions.assertEquals(Status.DOWN, new MocksHealthIndicator(facade).health().getStatus());
    }

    @Test
    public void testLdapServersNeverMakeTheHealthDown() throws Exception {
        // A port that nothing listens on
        final int deadPort;
        try (ServerSocket unused = new ServerSocket(0)) {
            deadPort = unused.getLocalPort();
        }
        try (ServerSocket alive = new ServerSocket(0)) {
            final Environment environment = Mockito.mock(Environment.class);
            Mockito.when(environment.getProperty("castlemock.ldap.url", "")).thenReturn(
                    "ldap://localhost:" + alive.getLocalPort() + "/dc=example,dc=com ldap://localhost:" + deadPort);

            final Health health = new LdapServersHealthIndicator(environment).health();

            Assertions.assertEquals(Status.UP, health.getStatus());
            Assertions.assertEquals("UP", health.getDetails().get("ldap://localhost:" + alive.getLocalPort()));
            Assertions.assertTrue(String.valueOf(health.getDetails().get("ldap://localhost:" + deadPort)).startsWith("DOWN"));
            Assertions.assertEquals("1 of 2", health.getDetails().get("reachable"));
        }
    }

}
