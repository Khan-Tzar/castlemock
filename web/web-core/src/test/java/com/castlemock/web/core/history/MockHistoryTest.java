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


package com.castlemock.web.core.history;

import com.castlemock.repository.history.ChangeContext;
import com.castlemock.repository.history.RepositoryChangeListener.Change;
import com.castlemock.repository.history.RepositoryChangeListener.Restorer;
import com.castlemock.repository.history.RepositoryChangeListener.State;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockHistoryTest {

    private static final long DAY = 86_400_000L;

    @TempDir
    Path folder;

    private final AtomicLong now = new AtomicLong(200 * DAY);
    private MockHistory history;
    /** What the repositories hold: type:id and the stored state */
    private final Map<String, State> stored = new HashMap<>();

    @BeforeEach
    void setup() {
        history = history();
    }

    private MockHistory history() {
        final MockHistory created = new MockHistory(folder, 90, now::get);
        for (final String type : List.of("SoapProjectFile", "SoapPortFile", "SoapOperationFile", "SoapMockResponseFile")) {
            created.register(type, new Restorer() {
                @Override
                public void restore(final State state) {
                    final String id = MockHistory.fields(state).get("id");
                    save(created, type, id, state.content());
                }

                @Override
                public boolean exists(final String id) {
                    return stored.containsKey(type + ":" + id);
                }
            });
        }
        return created;
    }

    private void save(final MockHistory target, final String type, final String id, final String content) {
        final State after = content == null ? null : new State(content, null);
        final State before = content == null ? stored.remove(type + ":" + id) : stored.put(type + ":" + id, after);
        target.changed(new Change(type, id, before, after));
        now.addAndGet(1000);
    }

    private void save(final String type, final String id, final String content) {
        save(history, type, id, content);
    }

    private static String project(final String name) {
        return "<soapProject><id>P1</id><name>" + name + "</name><updated>" + System.nanoTime() + "</updated></soapProject>";
    }

    private static String port() {
        return "<soapPort><id>T1</id><name>Port</name><projectId>P1</projectId></soapPort>";
    }

    private static String operation(final int sequence) {
        return "<soapOperation><id>O1</id><name>Add</name><portId>T1</portId>"
                + "<currentResponseSequenceIndex>" + sequence + "</currentResponseSequenceIndex></soapOperation>";
    }

    private static String response(final String id, final String status, final String body) {
        return "<soapMockResponse><id>" + id + "</id><name>Answer " + id + "</name><operationId>O1</operationId><status>" + status
                + "</status><body>" + body + "</body><httpHeaders><httpHeader><name>A</name><value>1</value></httpHeader>"
                + "<httpHeader><name>B</name><value>2</value></httpHeader></httpHeaders></soapMockResponse>";
    }

    private void tree() {
        save("SoapProjectFile", "P1", project("Bank"));
        save("SoapPortFile", "T1", port());
        save("SoapOperationFile", "O1", operation(0));
        save("SoapMockResponseFile", "R1", response("R1", "ENABLED", "one"));
    }

    @Test
    @DisplayName("Created, changed, switched and deleted are told apart, with the place of the object")
    void testActions() {
        tree();
        save("SoapMockResponseFile", "R1", response("R1", "ENABLED", "two"));
        save("SoapMockResponseFile", "R1", response("R1", "DISABLED", "two"));
        save("SoapMockResponseFile", "R1", null);

        final List<MockHistory.Entry> entries = history.ofObject("soap", "mockresponse", "R1");
        assertEquals(List.of(MockHistory.Action.DELETED, MockHistory.Action.SWITCHED, MockHistory.Action.CHANGED, MockHistory.Action.CREATED),
                entries.stream().map(MockHistory.Entry::action).toList());
        assertEquals("ENABLED → DISABLED", entries.get(1).summary());
        assertEquals(List.of("body"), entries.get(2).fields());
        assertEquals("P1", entries.get(0).projectId());
        assertEquals("Bank / Port / Add / Answer R1", entries.get(0).path());
        assertEquals(7, history.ofProject("SOAP", "P1", 100).size());
    }

    @Test
    @DisplayName("A save that changes nothing, or only the counter of the calls, is not a change")
    void testNotAChange() {
        tree();
        save("SoapOperationFile", "O1", operation(5));
        save("SoapProjectFile", "P1", project("Bank"));

        assertEquals(1, history.ofObject("soap", "operation", "O1").size());
        assertEquals(1, history.ofObject("soap", "project", "P1").size());
    }

    @Test
    @DisplayName("An import is named, and an object saved before its project finds the project later")
    void testImport() {
        ChangeContext.begin("ImportSoapProjectInput", false);
        try {
            save("SoapMockResponseFile", "R1", response("R1", "ENABLED", "one"));
            save("SoapOperationFile", "O1", operation(0));
            save("SoapPortFile", "T1", port());
            save("SoapProjectFile", "P1", project("Bank"));
        } finally {
            ChangeContext.end();
        }
        final List<MockHistory.Entry> entries = history.ofProject("soap", "P1", 100);
        assertEquals(4, entries.size());
        assertTrue(entries.stream().allMatch(entry -> entry.action() == MockHistory.Action.IMPORTED));
        assertEquals("Bank / Port / Add / Answer R1", entries.get(3).path());
        assertEquals(1, history.latest("", "ban", null, null, 100).stream().filter(entry -> entry.level().equals("PORT")).count());
    }

    @Test
    @DisplayName("One change shows the fields before and after, two versions are compared")
    void testDetailAndCompare() {
        tree();
        save("SoapMockResponseFile", "R1", response("R1", "ENABLED", "two"));
        save("SoapMockResponseFile", "R1", response("R1", "DISABLED", "three"));
        final List<MockHistory.Entry> entries = history.ofObject("soap", "mockresponse", "R1");

        final MockHistory.Detail detail = history.detail(entries.get(1).id());
        final MockHistory.Row body = detail.rows().stream().filter(row -> row.field().equals("body")).findFirst().orElseThrow();
        assertEquals("one", body.before());
        assertEquals("two", body.after());
        assertTrue(body.changed());
        assertTrue(detail.rows().stream().anyMatch(row -> row.field().equals("httpHeaders.httpHeader[2].name") && !row.changed()));

        final MockHistory.Detail compared = history.compare(entries.get(0).id(), entries.get(2).id());
        assertEquals(List.of("status", "body"), compared.rows().stream().filter(MockHistory.Row::changed).map(MockHistory.Row::field).toList());
        final String other = history.ofObject("soap", "port", "T1").get(0).id();
        assertThrows(MockHistory.HistoryException.class, () -> history.compare(entries.get(0).id(), other));
        assertThrows(MockHistory.HistoryException.class, () -> history.detail("../../etc"));
    }

    @Test
    @DisplayName("An earlier version is put back and the restore is a change of its own")
    void testRestoreVersion() {
        tree();
        save("SoapMockResponseFile", "R1", response("R1", "DISABLED", "two"));
        final String first = history.ofObject("soap", "mockresponse", "R1").get(1).id();

        final MockHistory.Restored restored = history.restore(first);

        assertEquals(1, restored.objects());
        assertEquals("one", MockHistory.fields(stored.get("SoapMockResponseFile:R1")).get("body"));
        final MockHistory.Entry newest = history.ofObject("soap", "mockresponse", "R1").get(0);
        assertEquals(MockHistory.Action.RESTORED, newest.action());
        assertEquals(List.of("status", "body"), newest.fields());
        assertNull(ChangeContext.current());
        assertEquals(0, history.restore(first).objects());
    }

    @Test
    @DisplayName("A deleted object comes back with what was deleted with it, and not without its parent")
    void testRestoreDeleted() {
        tree();
        save("SoapMockResponseFile", "R2", response("R2", "ENABLED", "second"));
        ChangeContext.begin("DeleteSoapPortInput", false);
        try {
            save("SoapMockResponseFile", "R1", null);
            save("SoapMockResponseFile", "R2", null);
            save("SoapOperationFile", "O1", null);
            save("SoapPortFile", "T1", null);
        } finally {
            ChangeContext.end();
        }
        final String deletedResponse = history.ofObject("soap", "mockresponse", "R1").get(0).id();
        final MockHistory.HistoryException refused = assertThrows(MockHistory.HistoryException.class, () -> history.restore(deletedResponse));
        assertTrue(refused.getMessage().contains("operation"));

        final String deletedPort = history.ofObject("soap", "port", "T1").get(0).id();
        final MockHistory.Restored restored = history.restore(deletedPort);

        assertEquals(4, restored.objects());
        assertTrue(stored.containsKey("SoapPortFile:T1"));
        assertTrue(stored.containsKey("SoapOperationFile:O1"));
        assertTrue(stored.containsKey("SoapMockResponseFile:R2"));
    }

    @Test
    @DisplayName("The history is read again after a start and the old days are deleted")
    void testReadAndClean() throws Exception {
        tree();
        now.addAndGet(50 * DAY);
        save("SoapMockResponseFile", "R1", response("R1", "DISABLED", "one"));

        MockHistory again = history();
        assertEquals(5, again.ofProject("soap", "P1", 100).size());
        assertEquals("one", again.detail(again.ofObject("soap", "mockresponse", "R1").get(1).id()).rows().stream()
                .filter(row -> row.field().equals("body")).findFirst().orElseThrow().after());
        // A new change after the start goes on in the file of the day
        save(again, "SoapMockResponseFile", "R1", response("R1", "ENABLED", "one"));
        assertEquals(3, again.ofObject("soap", "mockresponse", "R1").size());

        now.addAndGet(50 * DAY);
        again.clean();
        assertEquals(2, again.ofProject("soap", "P1", 100).size());
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
        assertFalse(again.ofObject("soap", "mockresponse", "R1").isEmpty());
    }

    @Test
    void stopEndsTheThreadOfTheCleaning() throws Exception {
        final MockHistory started = new MockHistory(folder.resolve("own").toString(), 90);
        final Thread cleaner = cleaner();
        org.junit.jupiter.api.Assertions.assertNotNull(cleaner, "the cleaning runs on a thread of its own");

        started.stop();
        cleaner.join(5000);

        assertFalse(cleaner.isAlive());
    }

    @Test
    void stopDoesNothingWhenTheHistoryIsOff() {
        new MockHistory(folder.resolve("off").toString(), 0).stop();
    }

    private static Thread cleaner() throws InterruptedException {
        // The thread is created with the first task, so it may show a moment later
        for (int attempt = 0; attempt < 50; attempt++) {
            for (final Thread thread : Thread.getAllStackTraces().keySet()) {
                if ("mock-history-cleaner".equals(thread.getName()) && thread.isAlive()) {
                    return thread;
                }
            }
            Thread.sleep(20);
        }
        return null;
    }
}
