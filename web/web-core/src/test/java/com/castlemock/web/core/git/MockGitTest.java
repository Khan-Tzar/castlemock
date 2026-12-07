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


package com.castlemock.web.core.git;

import com.castlemock.repository.history.ChangeContext;
import com.castlemock.repository.history.RepositoryChangeListener.Change;
import com.castlemock.repository.history.RepositoryChangeListener.Restorer;
import com.castlemock.repository.history.RepositoryChangeListener.State;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockGitTest {

    @TempDir
    Path temporary;

    private Path remote;
    private final Map<String, Map<String, String>> stored = new ConcurrentHashMap<>();
    private MockGit mockGit;

    @BeforeEach
    void setUp() throws Exception {
        remote = temporary.resolve("remote.git");
        Git.init().setBare(true).setDirectory(remote.toFile()).setInitialBranch("main").call().close();
        store("SoapProjectFile", "p1", GitTreeTest.soapProject("p1", "Shop"));
        store("SoapPortFile", "po1", GitTreeTest.port("po1", "OrderPort", "p1"));
        store("SoapOperationFile", "o1", GitTreeTest.operation("o1", "GetOrder", "po1", ""));
        mockGit = start("mocks");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        mockGit.stop();
    }

    private MockGit start(final String branch) {
        final MockGit started = new MockGit(temporary.resolve("data").resolve("git"), remote.toUri().toString(), branch, "castlemock", "",
                3600, 3600, type -> new TreeMap<>(stored.getOrDefault(type, Map.of())), (type, id) -> null,
                user -> "ann".equals(user) ? "ann@example.com" : null);
        GitTree.TYPES.keySet().forEach(type -> started.register(type, new Fake(type)));
        started.started();
        started.writeEverything();
        return started;
    }

    /** Stores what a load from git gives, as a file repository would */
    private final class Fake implements Restorer {

        private final String type;

        private Fake(final String type) {
            this.type = type;
        }

        @Override
        public void restore(final State state) {
            final String content = state.content();
            store(type, content.substring(content.indexOf("<id>") + 4, content.indexOf("</id>")), state);
        }

        @Override
        public boolean exists(final String id) {
            return stored.getOrDefault(type, Map.of()).containsKey(id);
        }

        @Override
        public String check(final State state) {
            if (state.content().contains("<status>BROKEN</status>")) {
                throw new IllegalArgumentException("BROKEN is not a status");
            }
            return state.content();
        }

        @Override
        public void delete(final String id) {
            stored.getOrDefault(type, new ConcurrentHashMap<>()).remove(id);
        }
    }

    private interface Edit {
        void apply(Path folder) throws Exception;
    }

    /** Somebody else changes the branch: a commit of the given author, pushed */
    private void pushed(final String author, final Edit edit) throws Exception {
        final Path other = Files.createTempDirectory(temporary, "clone");
        try (Git git = Git.cloneRepository().setURI(remote.toUri().toString()).setDirectory(other.toFile()).setBranch("mocks").call()) {
            edit.apply(other);
            git.add().addFilepattern(".").call();
            git.add().addFilepattern(".").setUpdate(true).call();
            git.commit().setMessage("By " + author).setAuthor(author, author + "@example.com").setSign(Boolean.FALSE).call();
            git.push().call();
        }
    }

    private String storedOf(final String type, final String id) {
        return stored.getOrDefault(type, Map.of()).get(id);
    }

    private MockGit.Managed managedShop() {
        final List<MockGit.Managed> managed = mockGit.status().managed();
        assertEquals(1, managed.size());
        return managed.get(0);
    }

    private void store(final String type, final String id, final State state) {
        stored.computeIfAbsent(type, key -> new ConcurrentHashMap<>()).put(id, state.content());
    }

    private void change(final String type, final String id, final State before, final State after) {
        if (after == null) {
            stored.get(type).remove(id);
        } else {
            store(type, id, after);
        }
        mockGit.changed(new Change(type, id, before, after));
    }

    private static void loggedIn(final String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "x", List.of()));
    }

    private List<RevCommit> commits(final String branch) throws Exception {
        try (Git git = Git.open(remote.toFile())) {
            final List<RevCommit> commits = new ArrayList<>();
            if (git.getRepository().resolve("refs/heads/" + branch) != null) {
                git.log().add(git.getRepository().resolve("refs/heads/" + branch)).call().forEach(commits::add);
            }
            return commits;
        }
    }

    private List<String> files(final String branch) throws Exception {
        try (Git git = Git.open(remote.toFile())) {
            final Repository repository = git.getRepository();
            final List<String> files = new ArrayList<>();
            try (TreeWalk walk = new TreeWalk(repository)) {
                walk.addTree(commits(branch).get(0).getTree());
                walk.setRecursive(true);
                while (walk.next()) {
                    files.add(walk.getPathString());
                }
            }
            return files;
        }
    }

    @Test
    @DisplayName("At the start every project is written to the branch, also into an empty repository")
    void firstWrite() throws Exception {
        final List<RevCommit> commits = commits("mocks");
        assertEquals(1, commits.size());
        assertEquals("Castle Mock wrote every project", commits.get(0).getFullMessage());
        assertEquals("Castle Mock", commits.get(0).getAuthorIdent().getName());
        assertEquals(List.of("README.md", "soap/Shop/OrderPort/GetOrder/operation.xml", "soap/Shop/OrderPort/port.xml",
                "soap/Shop/project.xml"), files("mocks"));
        final MockGit.Status status = mockGit.status();
        assertTrue(status.enabled());
        assertEquals(3, status.objects());
        assertEquals(0, status.unpushed());
        assertNull(status.lastError());
        assertNotNull(status.lastPushAt());
    }

    @Test
    @DisplayName("A change is one commit with the user as the author and a message that names the project and the object")
    void oneCommitPerChange() throws Exception {
        loggedIn("ann");
        change("SoapMockResponseFile", "r1", null, GitTreeTest.response("r1", "Found", "o1", "<a/>"));
        loggedIn("bob");
        final State before = GitTreeTest.response("r1", "Found", "o1", "<a/>");
        change("SoapMockResponseFile", "r1", before, GitTreeTest.response("r1", "Found", "o1", "<b/>"));
        assertEquals(2, mockGit.status().pending());
        mockGit.flush();

        final List<RevCommit> commits = commits("mocks");
        assertEquals(3, commits.size());
        assertEquals("Changed the SOAP mock response \"Shop / OrderPort / GetOrder / Found\"", commits.get(0).getFullMessage());
        assertEquals("bob", commits.get(0).getAuthorIdent().getName());
        assertEquals("bob@castlemock.invalid", commits.get(0).getAuthorIdent().getEmailAddress());
        assertEquals("Added the SOAP mock response \"Shop / OrderPort / GetOrder / Found\"", commits.get(1).getFullMessage());
        assertEquals("ann", commits.get(1).getAuthorIdent().getName());
        assertEquals("ann@example.com", commits.get(1).getAuthorIdent().getEmailAddress());
        assertTrue(files("mocks").contains("soap/Shop/OrderPort/GetOrder/responses/Found.xml"));
        assertEquals(0, mockGit.status().pending());
        assertEquals(0, mockGit.status().unpushed());
    }

    @Test
    @DisplayName("What one step of a user changes is one commit, and what a mock call counts is none")
    void oneCommitPerStep() throws Exception {
        loggedIn("ann");
        final State operation = GitTreeTest.operation("o1", "GetOrder", "po1", "");
        change("SoapOperationFile", "o1", operation, GitTreeTest.operation("o1", "GetOrder", "po1",
                "\n  <currentResponseSequenceIndex>3</currentResponseSequenceIndex>"));
        mockGit.flush();
        assertEquals(1, commits("mocks").size());

        assertTrue(ChangeContext.begin("DeleteSoapProject", false));
        try {
            change("SoapOperationFile", "o1", operation, null);
            change("SoapPortFile", "po1", GitTreeTest.port("po1", "OrderPort", "p1"), null);
            change("SoapProjectFile", "p1", GitTreeTest.soapProject("p1", "Shop"), null);
        } finally {
            ChangeContext.end();
        }
        mockGit.flush();

        final List<RevCommit> commits = commits("mocks");
        assertEquals(2, commits.size());
        assertEquals("Deleted the SOAP project \"Shop\"", commits.get(0).getFullMessage());
        assertEquals(List.of("README.md"), files("mocks"));
    }

    @Test
    @DisplayName("A repository that cannot be reached does not stop the changes: the commits are pushed later")
    void pushedLater() throws Exception {
        final Path away = temporary.resolve("away.git");
        Files.move(remote, away);
        loggedIn("ann");
        change("SoapMockResponseFile", "r1", null, GitTreeTest.response("r1", "Found", "o1", "<a/>"));
        mockGit.flush();
        assertEquals(1, mockGit.status().unpushed());
        assertNotNull(mockGit.status().lastError());

        Files.move(away, remote);
        change("SoapMockResponseFile", "r2", null, GitTreeTest.response("r2", "Missing", "o1", "<b/>"));
        mockGit.flush();

        assertEquals(3, commits("mocks").size());
        assertEquals(0, mockGit.status().unpushed());
        assertNull(mockGit.status().lastError());
    }

    @Test
    @DisplayName("What somebody else pushed to the branch stays in its history, and the projects are written again as Castle Mock has them")
    void changedBySomebodyElse() throws Exception {
        final Path other = temporary.resolve("other");
        try (Git git = Git.cloneRepository().setURI(remote.toUri().toString()).setDirectory(other.toFile()).setBranch("mocks").call()) {
            Files.writeString(other.resolve("soap/Shop/OrderPort/port.xml"), "changed by hand");
            Files.writeString(other.resolve("NOTES.md"), "ours");
            git.add().addFilepattern(".").call();
            git.commit().setMessage("By hand").setSign(Boolean.FALSE).call();
            git.push().call();
        }
        loggedIn("ann");
        change("SoapMockResponseFile", "r1", null, GitTreeTest.response("r1", "Found", "o1", "<a/>"));
        mockGit.flush();

        final List<String> messages = commits("mocks").stream().map(RevCommit::getShortMessage).toList();
        assertTrue(messages.contains("By hand"), messages.toString());
        assertTrue(messages.contains("Added the SOAP mock response \"Shop / OrderPort / GetOrder / Found\""), messages.toString());
        assertEquals("Castle Mock wrote every project after the branch was changed in the repository", messages.get(0));
        assertTrue(files("mocks").containsAll(List.of("NOTES.md", "soap/Shop/OrderPort/GetOrder/responses/Found.xml")));
        assertEquals(0, mockGit.status().unpushed());
        assertNull(mockGit.status().lastError());
    }

    @Test
    @DisplayName("After a restart nothing is written when nothing changed, and what changed while it was stopped is")
    void restart() throws Exception {
        mockGit.stop();
        mockGit = start("mocks");
        assertEquals(1, commits("mocks").size());

        mockGit.stop();
        store("SoapPortFile", "po1", GitTreeTest.port("po1", "Orders", "p1"));
        mockGit = start("mocks");
        assertEquals(2, commits("mocks").size());
        assertTrue(files("mocks").contains("soap/Shop/Orders/GetOrder/operation.xml"));
        assertFalse(files("mocks").contains("soap/Shop/OrderPort/port.xml"));
    }

    private static final String OPERATION = "soap/Shop/OrderPort/GetOrder/operation.xml";

    @Test
    @DisplayName("A project managed in git: what is merged into the branch is loaded, with the author of the commit")
    void loadedFromGit() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> mockGit.manage("soap", "nope", true));
        mockGit.manage("soap", "p1", true);
        assertTrue(mockGit.managed("soap", "p1"));
        assertFalse(mockGit.managed("rest", "p1"));
        assertEquals("soap/Shop", mockGit.folder("soap", "p1"));
        assertNull(managedShop().refused());

        pushed("dev", folder -> {
            Files.writeString(folder.resolve(OPERATION), Files.readString(folder.resolve(OPERATION)).replace("MOCKED", "DISABLED"));
            final Path responses = Files.createDirectories(folder.resolve("soap/Shop/OrderPort/GetOrder/responses"));
            // A copied file names another operation: the folder decides
            Files.writeString(responses.resolve("Hello.settings.xml"),
                    "<soapMockResponse><id>r9</id><name>Hello</name><operationId>elsewhere</operationId><status>ENABLED</status></soapMockResponse>");
            Files.writeString(responses.resolve("Hello.xml"), "<hello/>");
        });
        mockGit.pollNow();

        assertTrue(storedOf("SoapOperationFile", "o1").contains("<status>DISABLED</status>"));
        assertTrue(storedOf("SoapOperationFile", "o1").contains("<currentResponseSequenceIndex>0</currentResponseSequenceIndex>"));
        final String response = storedOf("SoapMockResponseFile", "r9");
        assertNotNull(response);
        assertTrue(response.contains("<operationId>o1</operationId>"), response);
        assertTrue(response.contains("<body>&lt;hello/&gt;</body>"), response);
        final MockGit.Managed shop = managedShop();
        assertNull(shop.refused());
        assertNotNull(shop.loadedCommit());
        assertEquals("Shop", shop.name());
        // Castle Mock did not write the project back
        assertEquals("dev", commits("mocks").get(0).getAuthorIdent().getName());

        // A change made in Castle Mock is not written for a project managed in git
        change("SoapPortFile", "po1", GitTreeTest.port("po1", "OrderPort", "p1"), GitTreeTest.port("po1", "Renamed", "p1"));
        mockGit.flush();
        assertEquals("dev", commits("mocks").get(0).getAuthorIdent().getName());

        // Without the mark, Castle Mock writes it again
        mockGit.manage("soap", "p1", false);
        assertTrue(mockGit.status().managed().isEmpty());
        assertTrue(files("mocks").contains("soap/Shop/Renamed/port.xml"));
    }

    @Test
    @DisplayName("A change that cannot be loaded is refused with the reason and the file, and the project stays as it was")
    void refused() throws Exception {
        mockGit.manage("soap", "p1", true);
        final String before = storedOf("SoapOperationFile", "o1");

        pushed("dev", folder -> Files.writeString(folder.resolve(OPERATION), "<soapOperation><id>o1</id>"));
        mockGit.pollNow();
        assertEquals(before, storedOf("SoapOperationFile", "o1"));
        String refused = managedShop().refused();
        assertTrue(refused.startsWith(OPERATION + ": the file is not XML"), refused);
        assertNotNull(managedShop().refusedCommit());

        pushed("dev", folder -> Files.writeString(folder.resolve(OPERATION),
                "<soapOperation><id>o1</id><name>GetOrder</name><status>BROKEN</status></soapOperation>"));
        mockGit.pollNow();
        refused = managedShop().refused();
        assertEquals(OPERATION + ": BROKEN is not a status", refused);

        pushed("dev", folder -> Files.delete(folder.resolve("soap/Shop/OrderPort/port.xml")));
        mockGit.pollNow();
        assertEquals("soap/Shop/OrderPort: the folder has no port.xml", managedShop().refused());

        pushed("dev", folder -> {
            Files.writeString(folder.resolve("soap/Shop/OrderPort/port.xml"),
                    "<soapPort><id>po1</id><name>OrderPort</name><uri>OrderPort</uri></soapPort>");
            Files.writeString(folder.resolve(OPERATION),
                    "<soapOperation><id>o1</id><name>GetOrder</name><status>DISABLED</status></soapOperation>");
            Files.writeString(Files.createDirectories(folder.resolve("soap/Shop/OrderPort/GetOrder/responses")).resolve("stray.txt"), "?");
        });
        mockGit.pollNow();
        assertEquals(before, storedOf("SoapOperationFile", "o1"));
        assertEquals("soap/Shop/OrderPort/GetOrder/responses/stray.txt: the file belongs to no mock response. "
                + "A mock response is <name>.settings.xml with its body in <name>.xml, <name>.json or <name>.txt", managedShop().refused());

        pushed("dev", folder -> Files.delete(folder.resolve("soap/Shop/OrderPort/GetOrder/responses/stray.txt")));
        mockGit.pollNow();
        assertNull(managedShop().refused());
        assertTrue(storedOf("SoapOperationFile", "o1").contains("<status>DISABLED</status>"));
        assertTrue(storedOf("SoapOperationFile", "o1").contains("<portId>po1</portId>"));
    }

    @Test
    @DisplayName("What is deleted in the branch is deleted, an id of another project is refused, and the password of an address stays")
    void deletedAndAddresses() throws Exception {
        store("SoapProjectFile", "p2", GitTreeTest.soapProject("p2", "Other"));
        store("SoapPortFile", "po2", GitTreeTest.port("po2", "OtherPort", "p2"));
        final State operation = GitTreeTest.operation("o1", "GetOrder", "po1", "");
        change("SoapOperationFile", "o1", operation, GitTreeTest.operation("o1", "GetOrder", "po1",
                "\n  <forwardedEndpoint>https://user:secret@host/x</forwardedEndpoint>"));
        mockGit.flush();
        mockGit.manage("soap", "p1", true);

        pushed("dev", folder -> Files.writeString(folder.resolve(OPERATION),
                Files.readString(folder.resolve(OPERATION)).replace("MOCKED", "DISABLED")));
        mockGit.pollNow();
        assertNull(managedShop().refused());
        assertTrue(storedOf("SoapOperationFile", "o1").contains("https://user:secret@host/x"));
        assertTrue(storedOf("SoapOperationFile", "o1").contains("DISABLED"));

        pushed("dev", folder -> Files.writeString(folder.resolve(OPERATION),
                Files.readString(folder.resolve(OPERATION)).replace("***@host", "***@elsewhere")));
        mockGit.pollNow();
        assertTrue(managedShop().refused().contains("hides a user and password with ***"), managedShop().refused());

        pushed("dev", folder -> Files.writeString(folder.resolve("soap/Shop/OrderPort/port.xml"),
                "<soapPort><id>po2</id><name>OrderPort</name><uri>OrderPort</uri></soapPort>"));
        mockGit.pollNow();
        assertTrue(managedShop().refused().contains("the id po2 is an object of another project"), managedShop().refused());

        pushed("dev", folder -> {
            Files.writeString(folder.resolve("soap/Shop/OrderPort/port.xml"),
                    "<soapPort><id>po1</id><name>OrderPort</name><uri>OrderPort</uri></soapPort>");
            try (java.util.stream.Stream<Path> walk = Files.walk(folder.resolve("soap/Shop/OrderPort/GetOrder"))) {
                for (final Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        });
        mockGit.pollNow();
        assertNull(managedShop().refused());
        assertNull(storedOf("SoapOperationFile", "o1"));
        assertNotNull(storedOf("SoapPortFile", "po1"));
        assertNotNull(storedOf("SoapPortFile", "po2"));

        // The mark stays after a restart
        mockGit.stop();
        mockGit = start("mocks");
        assertTrue(mockGit.managed("soap", "p1"));
    }

    @Test
    @DisplayName("Without an address nothing is done")
    void off() {
        final MockGit off = new MockGit(temporary.resolve("off"), " ", "main", "", "", 10, 60, type -> Map.of(), (type, id) -> null, user -> null);
        off.started();
        assertFalse(off.tracks("SoapProjectFile"));
        assertFalse(off.status().enabled());
        off.stop();
        assertFalse(Files.exists(temporary.resolve("off")));
    }
}
