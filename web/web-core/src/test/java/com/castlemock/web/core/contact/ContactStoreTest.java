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


package com.castlemock.web.core.contact;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class ContactStoreTest {

    @TempDir
    Path directory;

    @Test
    public void testNothingSet() {
        final Contact contact = new ContactStore(directory.toString(), "", "").read();
        Assertions.assertTrue(contact.isEmpty());
        Assertions.assertEquals("", contact.name());
        Assertions.assertEquals("", contact.email());
    }

    @Test
    public void testSavedContactSurvivesANewStore() {
        new ContactStore(directory.toString(), "", "").save(new Contact("  Екип DevOps ", " devops@example.com "));

        final Contact contact = new ContactStore(directory.toString(), "", "").read();
        Assertions.assertEquals("Екип DevOps", contact.name());
        Assertions.assertEquals("devops@example.com", contact.email());
        Assertions.assertTrue(Files.isRegularFile(directory.resolve("contact.properties")));
        Assertions.assertFalse(Files.exists(directory.resolve("contact.properties.tmp")));
    }

    @Test
    public void testSettingsFillTheEmptyFields() {
        final ContactStore store = new ContactStore(directory.toString(), "Ops", "ops@example.com");
        Assertions.assertEquals(new Contact("Ops", "ops@example.com"), store.read());

        // What an administrator typed wins, an empty field falls back to the setting
        Assertions.assertEquals(new Contact("DevOps", "ops@example.com"), store.save(new Contact("DevOps", "")));
        Assertions.assertEquals(new Contact("Ops", "team@example.com"), store.save(new Contact("", "team@example.com")));
    }

    @Test
    public void testBothFieldsCanBeEmptied() {
        final ContactStore store = new ContactStore(directory.toString(), "", "");
        store.save(new Contact("DevOps", "devops@example.com"));
        Assertions.assertTrue(store.save(new Contact("", "")).isEmpty());
        Assertions.assertTrue(store.save(new Contact(null, null)).isEmpty());
    }

    @Test
    public void testWhatIsNotAnAddressIsRefused() {
        final ContactStore store = new ContactStore(directory.toString(), "", "");
        for (final String email : new String[]{"devops", "a@b", "a b@example.com", "a@example.com, b@example.com",
                "a@example.com?subject=x", "<script>@example.com", "a@example.com\nBcc: x@example.com", "x".repeat(250) + "@example.com"}) {
            Assertions.assertThrows(IllegalArgumentException.class, () -> store.save(new Contact("DevOps", email)), email);
        }
        Assertions.assertThrows(IllegalArgumentException.class, () -> store.save(new Contact("x".repeat(101), "")));
        Assertions.assertThrows(IllegalArgumentException.class, () -> store.save(new Contact("Dev\nOps", "")));
        Assertions.assertTrue(store.read().isEmpty());
    }

    @Test
    public void testFileEditedByHand() throws Exception {
        Files.writeString(directory.resolve("contact.properties"), "name=DevOps\nemail=not an address\n", StandardCharsets.UTF_8);
        Assertions.assertEquals(new Contact("DevOps", ""), new ContactStore(directory.toString(), "", "").read());

        // A setting that is not valid is left out as well
        Assertions.assertEquals(new Contact("DevOps", ""), new ContactStore(directory.toString(), "", "nobody").read());
    }

}
