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


package com.castlemock.web.core.whatsnew;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.castlemock.web.core.help.Help;
import com.castlemock.web.core.help.HelpStore;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class WhatsNewStoreTest {

    @TempDir
    Path directory;

    private static final List<WhatsNew.Release> RELEASES = List.of(
            release("1.90"), release("2.2"), release("2.1"), release("2.10"), release("not a version"));

    private static WhatsNew.Release release(final String version) {
        return new WhatsNew.Release(version, List.of(new WhatsNew.Item("Feature of " + version, "Text", "")));
    }

    private WhatsNewStore store(final String version) {
        return new WhatsNewStore(directory.resolve(WhatsNewStore.FILE), version, RELEASES);
    }

    private static List<String> versions(final List<WhatsNew.Release> releases) {
        return releases.stream().map(WhatsNew.Release::version).toList();
    }

    @Test
    public void testANewUserSeesEveryVersionUpToTheRunningOneNewestFirst() {
        final WhatsNew whatsNew = store("2.2").read("anna");
        Assertions.assertEquals("2.2", whatsNew.version());
        Assertions.assertEquals(List.of("2.2", "2.1", "1.90"), versions(whatsNew.unseen()));
        Assertions.assertEquals(List.of("2.2", "2.1", "1.90"), versions(whatsNew.all()));
        Assertions.assertEquals("", whatsNew.note());
    }

    @Test
    public void testConfirmedOnceThenNotShownAgainForThatVersion() {
        Assertions.assertTrue(store("2.2").confirm("anna").unseen().isEmpty());
        // Another store reads the same file: after a restart it is still confirmed, and only for this user
        Assertions.assertTrue(store("2.2").read("anna").unseen().isEmpty());
        Assertions.assertEquals(3, store("2.2").read("boris").unseen().size());
        Assertions.assertEquals(3, store("2.2").read("anna").all().size());
        Assertions.assertFalse(Files.exists(directory.resolve(WhatsNewStore.FILE + ".tmp")));
    }

    @Test
    public void testAUserWhoMissedSeveralVersionsSeesAllOfThem() {
        store("1.90").confirm("anna");
        Assertions.assertEquals(List.of("2.10", "2.2", "2.1"), versions(store("2.10").read("anna").unseen()));
    }

    @Test
    public void testAnOlderVersionAfterANewerOneShowsNothing() {
        store("2.2").confirm("anna");
        Assertions.assertTrue(store("2.1").read("anna").unseen().isEmpty());
    }

    @Test
    public void testADevelopmentBuildRemembersTheNewestNotes() {
        Assertions.assertEquals(List.of("2.10", "2.2", "2.1", "1.90"), versions(store("Undefined").read("anna").unseen()));
        Assertions.assertTrue(store("Undefined").confirm("anna").unseen().isEmpty());
        Assertions.assertEquals(List.of("2.2", "2.1", "1.90"), versions(store("2.2-SNAPSHOT").read("boris").unseen()));
    }

    @Test
    public void testVersionsAreComparedNumberByNumber() {
        Assertions.assertTrue(WhatsNewStore.compare("2.10", "2.9") > 0);
        Assertions.assertTrue(WhatsNewStore.compare("1.91", "2.0") < 0);
        Assertions.assertEquals(0, WhatsNewStore.compare("2", "2.0"));
        Assertions.assertEquals(0, WhatsNewStore.compare("2.3-SNAPSHOT", "2.3"));
    }

    @Test
    public void testTheNoteIsKeptAndShownToEverybody() {
        Assertions.assertEquals("Ask the DevOps team\nto allow a host", store("2.2").saveNote("  Ask the DevOps team\r\nto allow a host \n"));
        Assertions.assertEquals("Ask the DevOps team\nto allow a host", store("2.2").read("boris").note());
        // Confirming keeps the note
        store("2.2").confirm("boris");
        Assertions.assertEquals("Ask the DevOps team\nto allow a host", store("2.2").read("boris").note());
        Assertions.assertEquals("", store("2.2").saveNote(""));
        Assertions.assertEquals("", store("2.2").saveNote(null));
    }

    @Test
    public void testANoteThatCannotBeKeptIsRefused() {
        final WhatsNewStore store = store("2.2");
        Assertions.assertThrows(IllegalArgumentException.class, () -> store.saveNote("x".repeat(WhatsNewStore.MAX_NOTE + 1)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> store.saveNote("bell\u0007"));
        Assertions.assertEquals("x".repeat(WhatsNewStore.MAX_NOTE), store.saveNote("x".repeat(WhatsNewStore.MAX_NOTE)));
    }

    @Test
    public void testAFileThatCannotBeReadShowsEverything() throws Exception {
        Files.write(directory.resolve(WhatsNewStore.FILE), new byte[]{'s', 'e', 'e', 'n', '.', 'a', '=', '\\', 'u', 'z', 'z'});
        Assertions.assertEquals(3, store("2.2").read("a").unseen().size());
        Files.writeString(directory.resolve(WhatsNewStore.FILE), "seen.a=garbage\nnote=Hello\n", StandardCharsets.UTF_8);
        Assertions.assertEquals(3, store("2.2").read("a").unseen().size());
        Assertions.assertEquals("Hello", store("2.2").read("a").note());
    }

    @Test
    public void testTheNotesThatComeWithTheApplicationAreRead() {
        final List<WhatsNew.Release> releases = WhatsNewStore.readNotes();
        Assertions.assertFalse(releases.isEmpty());
        final List<String> sections = new HelpStore("2.4").read().sections().stream().map(Help.Section::id).toList();
        for (final WhatsNew.Release release : releases) {
            Assertions.assertTrue(release.version().matches("\\d+(\\.\\d+)*"), release.version());
            for (final WhatsNew.Item item : release.items()) {
                Assertions.assertFalse(item.title().isBlank(), release.version());
                Assertions.assertFalse(item.text().isBlank(), release.version());
                // A link is a section of the help that comes with the same version
                Assertions.assertTrue(item.link().isEmpty() || sections.contains(item.link()), item.link());
            }
        }
    }

    @Test
    public void testAVersionWithoutItemsIsLeftOut() throws Exception {
        final List<WhatsNew.Release> releases = WhatsNewStore.parse(JsonMapper.builderWithJackson2Defaults().build().readTree(
                "{\"versions\":[{\"version\":\"2.3\",\"items\":[]},{\"version\":\"2.2\",\"items\":[{\"title\":\"T\",\"text\":\"X\"}]}]}"));
        Assertions.assertEquals(List.of("2.2"), versions(releases));
        Assertions.assertEquals("", releases.get(0).items().get(0).link());
    }
}
