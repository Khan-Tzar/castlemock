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


package com.castlemock.service.core.event;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

public class EventRetentionTest {

    private record Event(String id, String project, Date date) {
    }

    private static final long DAY = 86_400_000L;
    private static final long NOW = 1_800_000_000_000L;

    @TempDir
    Path directory;

    @Test
    public void testRuleIsKeptInTheDataFolder() {
        final EventRetention retention = new EventRetention(directory.toString());
        Assertions.assertTrue(retention.isEmpty());
        Assertions.assertEquals(Optional.of(new EventRetention.Rule(500, 7)), retention.set("SOAP", "p1", 500, 7));

        final EventRetention again = new EventRetention(directory.toString());
        Assertions.assertFalse(again.isEmpty());
        Assertions.assertEquals(Optional.of(new EventRetention.Rule(500, 7)), again.rule("SOAP", "p1"));
        // The same id in REST is another project
        Assertions.assertEquals(Optional.empty(), again.rule("REST", "p1"));

        Assertions.assertEquals(Optional.empty(), again.set("SOAP", "p1", null, null));
        Assertions.assertTrue(new EventRetention(directory.toString()).isEmpty());
    }

    @Test
    public void testWhatIsRefused() {
        final EventRetention retention = new EventRetention();
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("SOAP", "p1", 0, 7));
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("SOAP", "p1", 10_001, 7));
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("SOAP", "p1", 100, null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("SOAP", "p1", 100, 366));
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("SOAP", "../p1", 100, 7));
        Assertions.assertThrows(IllegalArgumentException.class, () -> retention.set("GRPC", "p1", 100, 7));
        Assertions.assertTrue(retention.isEmpty());
    }

    @Test
    public void testFileEditedByHand() throws Exception {
        Files.writeString(directory.resolve("event-retention.properties"), "SOAP.p1=200,3\nREST.p2=many\nREST.p3=5\nREST.p4=99999,1\n");
        final EventRetention retention = new EventRetention(directory.toString());
        Assertions.assertEquals(Optional.of(new EventRetention.Rule(200, 3)), retention.rule("SOAP", "p1"));
        Assertions.assertEquals(Optional.empty(), retention.rule("REST", "p2"));
        Assertions.assertEquals(Optional.empty(), retention.rule("REST", "p3"));
        Assertions.assertEquals(Optional.empty(), retention.rule("REST", "p4"));
    }

    @Test
    public void testProjectWithARuleKeepsItsOwnEvents() {
        final EventRetention retention = new EventRetention();
        retention.set("REST", "own", 3, 2);
        final List<Event> events = new ArrayList<>();
        // Five events of the project with a rule: one of them three days old
        events.add(new Event("o-old", "own", new Date(NOW - 3 * DAY)));
        for (int index = 1; index <= 4; index++) {
            events.add(new Event("o" + index, "own", new Date(NOW - index * 1000L)));
        }
        // Four events of the other projects, in a shared store of three
        for (int index = 1; index <= 4; index++) {
            events.add(new Event("s" + index, "other" + index, new Date(NOW - index * 1000L)));
        }

        // A new event of the project with the rule: the fourth and the one that is too old go
        Assertions.assertEquals(List.of("o4", "o-old"), ids(retention.toDelete("REST", "own", events, Event::project, Event::date, 3, NOW)));
        // A new event of another project: only the shared store is trimmed
        Assertions.assertEquals(List.of("s4"), ids(retention.toDelete("REST", "other1", events, Event::project, Event::date, 3, NOW)));
        // Enough room in the shared store: nothing goes, the events of the project with the rule do not count
        Assertions.assertEquals(List.of(), ids(retention.toDelete("REST", "other1", events, Event::project, Event::date, 4, NOW)));
    }

    private static List<String> ids(final List<Event> events) {
        return events.stream().map(Event::id).toList();
    }

}
