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



package com.castlemock.web.core.backup;

import com.castlemock.model.core.project.OverviewProject;
import com.castlemock.model.core.service.project.ExportedProject;
import com.castlemock.model.core.service.project.ProjectServiceFacade;
import com.castlemock.repository.backup.RepositoryStores;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockBackupTest {

    @TempDir
    Path data;

    /** The projects as the facade has them: "type/id" with the exported project */
    private final Map<String, String> projects = new LinkedHashMap<>();
    private final Map<String, String> users = new LinkedHashMap<>();
    private final List<String> calls = new ArrayList<>();
    private MockBackup backup;

    @BeforeEach
    void setup() {
        backup = new MockBackup(data.toString(), "", 2, 24, "true", "test", new Facade(), null);
        backup.register("UserFile", new RepositoryStores.Store() {
            @Override
            public Map<String, String> all() {
                return new LinkedHashMap<>(users);
            }

            @Override
            public void restore(final String content) {
                users.put(content.replaceAll("(?s).*<id>([^<]*)</id>.*", "$1"), content);
            }
        });
        projects.put("rest/p1", "<restExportContainer><project><id>p1</id><name>Shop</name></project><body>one</body></restExportContainer>");
        projects.put("soap/p2", "<soapExportContainer><project><id>p2</id><name>Bank</name></project></soapExportContainer>");
        users.put("u1", "<user><id>u1</id><username>tina</username><password>$2a$10$hash</password></user>");
    }

    @Test
    @DisplayName("A missing resource or a project that cannot be exported does not stop the backup: it is left out and named")
    void testLeftOut() throws IOException {
        projects.put("soap/p2", "<soapExportContainer><project><id>p2</id><name>Bank</name></project><missingWsdl/></soapExportContainer>");
        projects.put("rest/p3", "<restExportContainer><project><id>p3</id><name>Broken</name></project><broken/></restExportContainer>");

        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final MockBackup.Manifest manifest = backup.write(output, "admin");
        assertEquals(List.of("p1", "p2"), manifest.projects().stream().map(MockBackup.ProjectLine::id).sorted().toList());
        assertEquals(2, manifest.leftOut().size());
        assertTrue(manifest.leftOut().stream().anyMatch(line -> line.contains("Bank.wsdl") && line.contains("missing")));
        assertTrue(manifest.leftOut().stream().anyMatch(line -> line.contains("project Broken (p3) is left out")));
        assertEquals(manifest.leftOut(), backup.info().leftOut());

        // The plan of the file says what it does not have; the restore works with the rest
        final MockBackup.Plan plan = backup.plan(new ByteArrayInputStream(output.toByteArray()));
        assertEquals(manifest.leftOut(), plan.leftOut());
        assertEquals(List.of(MockBackup.Action.SAME, MockBackup.Action.SAME), plan.projects().stream().map(MockBackup.PlanLine::action).toList());
        final MockBackup.Restored restored = backup.restore(plan.token(), true, null, "admin");
        assertEquals(0, restored.projectsAdded() + restored.projectsReplaced());
    }

    @Test
    @DisplayName("A backup holds the projects, the users and the settings, and restoring it right away changes nothing")
    void testBackupAndSame() throws IOException {
        Files.writeString(data.resolve("contact.properties"), "name=Mock team");
        Files.writeString(data.resolve("usage.json"), "{}");
        Files.createDirectories(data.resolve("token"));
        Files.writeString(data.resolve("token").resolve("tokens.xml"), "secret");

        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final MockBackup.Manifest manifest = backup.write(output, "admin");
        assertEquals(2, manifest.projects().size());
        assertEquals(List.of("tina"), manifest.users());
        assertEquals(List.of("contact.properties"), manifest.settings());
        assertEquals(List.of("usage.json"), manifest.files());
        assertTrue(manifest.leftOut().isEmpty());

        final MockBackup.Plan plan = backup.plan(new ByteArrayInputStream(output.toByteArray()));
        assertEquals("admin", plan.createdBy());
        assertTrue(Stream.of(plan.projects(), plan.users(), plan.settings()).flatMap(List::stream)
                .allMatch(line -> line.action() == MockBackup.Action.SAME));

        final MockBackup.Restored restored = backup.restore(plan.token(), true, null, "admin");
        assertEquals(0, restored.projectsAdded() + restored.projectsReplaced() + restored.users() + restored.settings());
        assertNull(restored.before());
        assertTrue(calls.isEmpty());
    }

    @Test
    @DisplayName("A backup without the users holds no password hash, and its restore leaves the users as they are (CASTLEMOCK-0064)")
    void testBackupWithoutUsers() throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final MockBackup.Manifest manifest = backup.write(output, "admin", false);
        assertEquals(2, manifest.projects().size());
        assertTrue(manifest.users().isEmpty());
        // Not one byte of the file is a hash or the name of a user
        final StringBuilder content = new StringBuilder();
        try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(new ByteArrayInputStream(output.toByteArray()))) {
            for (java.util.zip.ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                assertFalse(entry.getName().startsWith("users/"), entry.getName());
                content.append(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        assertFalse(content.toString().contains("$2a$10$hash"));
        assertFalse(content.toString().contains("tina"));

        // The same call with the users has them, as before
        final ByteArrayOutputStream whole = new ByteArrayOutputStream();
        assertEquals(List.of("tina"), backup.write(whole, "admin", true).users());

        // The users of the server are not touched by a restore of the file without them
        users.put("u2", "<user><id>u2</id><username>new</username><password>$2a$10$other</password></user>");
        final MockBackup.Plan plan = backup.plan(new ByteArrayInputStream(output.toByteArray()));
        assertTrue(plan.users().isEmpty());
        final MockBackup.Restored restored = backup.restore(plan.token(), true, null, "admin");
        assertEquals(0, restored.users());
        assertEquals(2, users.size());
    }

    @Test
    @DisplayName("Only CASTLEMOCK_BACKUP_USERS=false leaves the users out of the scheduled backups")
    void testScheduledUsersSetting() {
        assertTrue(backup.info().users());
        for (final String value : new String[]{"", "yes", "flase", null}) {
            assertTrue(new MockBackup(data.toString(), "", 2, 24, value, "test", new Facade(), null).info().users(), value);
        }
        assertFalse(new MockBackup(data.toString(), "", 2, 24, " False ", "test", new Facade(), null).info().users());
    }

    @Test
    @DisplayName("A chosen project is restored alone; everything brings the rest back after a backup of the current state")
    void testRestore() throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        backup.write(output, "admin");

        projects.put("rest/p1", projects.get("rest/p1").replace("one", "damaged"));
        projects.remove("soap/p2");
        projects.put("rest/p3", "<restExportContainer><project><id>p3</id><name>Later</name></project></restExportContainer>");
        users.clear();
        Files.writeString(data.resolve("contact.properties"), "name=Wrong");

        MockBackup.Plan plan = backup.plan(new ByteArrayInputStream(output.toByteArray()));
        assertEquals(List.of(MockBackup.Action.REPLACE, MockBackup.Action.ADD),
                plan.projects().stream().map(MockBackup.PlanLine::action).toList());
        assertEquals(MockBackup.Action.ADD, plan.users().get(0).action());

        MockBackup.Restored restored = backup.restore(plan.token(), false, List.of("soap/p2"), "admin");
        assertEquals(1, restored.projectsAdded());
        assertEquals(0, restored.projectsReplaced());
        assertNull(restored.before());
        assertTrue(projects.containsKey("soap/p2"));
        assertTrue(projects.get("rest/p1").contains("damaged"));
        assertTrue(users.isEmpty());

        restored = backup.restore(plan.token(), true, null, "admin");
        assertEquals(0, restored.projectsAdded());
        assertEquals(1, restored.projectsReplaced());
        assertEquals(1, restored.users());
        assertNotNull(restored.before());
        assertTrue(Files.isRegularFile(Path.of(restored.before())));
        assertTrue(projects.get("rest/p1").contains("one"));
        assertEquals(List.of("import soap/p2", "delete rest/p1", "import rest/p1"), calls);
        // What was made after the backup stays
        assertTrue(projects.containsKey("rest/p3"));
        assertTrue(users.containsKey("u1"));
    }

    @Test
    @DisplayName("A project of the file that cannot be loaded leaves the project that is here as it was")
    void testBrokenProject() throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        projects.put("rest/p1", "BROKEN");
        backup.write(output, "admin");
        projects.put("rest/p1", "<restExportContainer><project><id>p1</id><name>Shop</name></project><body>current</body></restExportContainer>");

        final MockBackup.Plan plan = backup.plan(new ByteArrayInputStream(output.toByteArray()));
        final MockBackup.BackupException exception = assertThrows(MockBackup.BackupException.class,
                () -> backup.restore(plan.token(), false, List.of("rest/p1"), "admin"));
        assertTrue(exception.getMessage().contains("left as it was"));
        assertTrue(projects.get("rest/p1").contains("current"));
    }

    @Test
    @DisplayName("Two exported projects are the same when only the order of their parts differs")
    void testSameProject() {
        final String first = "<c><project><id>p</id></project><responses><r><id>1</id><body>a b</body></r><r><id>2</id></r></responses></c>";
        final String second = "<c>\n <responses><r><id>2</id></r><r><body>a b</body><id>1</id></r></responses><project><id>p</id></project></c>";
        assertTrue(MockBackup.sameProject(first, second));
        assertTrue(MockBackup.sameProject(first, first.replace("<id>2</id>", "<id>2</id><currentResponseSequenceIndex>3</currentResponseSequenceIndex>")));
        assertFalse(MockBackup.sameProject(first, first.replace("a b", "a  b")));
        assertFalse(MockBackup.sameProject(first, first.replace("<r><id>2</id></r>", "")));
        assertFalse(MockBackup.sameProject(first, "not xml"));
    }

    @Test
    @DisplayName("A file that is not a backup is refused with the reason, and so is a restore without a known upload")
    void testRefused() {
        assertThrows(MockBackup.BackupException.class,
                () -> backup.plan(new ByteArrayInputStream("not a zip".getBytes(StandardCharsets.UTF_8))));
        assertThrows(MockBackup.BackupException.class, () -> backup.restore("unknown", true, null, "admin"));
        assertThrows(MockBackup.BackupException.class, () -> backup.writeScheduled("admin"));
        assertFalse(backup.info().scheduled());
    }

    private final class Facade implements ProjectServiceFacade {

        @Override
        public void initiate() {
        }

        @Override
        public List<OverviewProject> findAll() {
            return projects.entrySet().stream()
                    .map(entry -> OverviewProject.builder()
                            .type(entry.getKey().split("/")[0])
                            .id(entry.getKey().split("/")[1])
                            .name(entry.getValue().replaceAll("(?s).*<name>([^<]*)</name>.*", "$1"))
                            .created(new Date())
                            .updated(new Date())
                            .build())
                    .toList();
        }

        @Override
        public Optional<String> exportProject(final String type, final String projectId) {
            return Optional.ofNullable(projects.get(type + "/" + projectId));
        }

        @Override
        public Optional<ExportedProject> exportProjectForBackup(final String type, final String projectId) {
            final String project = projects.get(type + "/" + projectId);
            if (project != null && project.contains("<broken/>")) {
                throw new IllegalStateException("Unable to find the following file: x.xml");
            }
            return Optional.ofNullable(project).map(content -> new ExportedProject(content,
                    content.contains("<missingWsdl/>") ? List.of("The WSDL resource Bank.wsdl (r1) of the SOAP project Bank (p2) is left out: the file of its content is missing") : List.of()));
        }

        @Override
        public void importProject(final String type, final String exportedProject) {
            if ("BROKEN".equals(exportedProject)) {
                throw new IllegalStateException("Unable to deserialize");
            }
            final String pending = exportedProject.replaceAll("(?s).*<project><id>([^<]*)</id>.*", "$1");
            calls.add("import " + type + "/" + pending);
            projects.put(type + "/" + pending, exportedProject);
        }

        @Override
        public void deleteProject(final String type, final String projectId) {
            calls.add("delete " + type + "/" + projectId);
            projects.remove(type + "/" + projectId);
        }
    }

}
