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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Keeps the contact of the team that runs Castle Mock in the data folder, so that it survives a
 * restart and a new version. A field that is empty in the file is taken from the settings
 * (CASTLEMOCK_CONTACT_NAME, CASTLEMOCK_CONTACT_EMAIL).
 */
@Component
public class ContactStore {

    public static final int MAX_NAME = 100;
    public static final int MAX_EMAIL = 254;

    private static final Logger LOGGER = LoggerFactory.getLogger(ContactStore.class);
    private static final String FILE = "contact.properties";
    private static final String NAME = "name";
    private static final String EMAIL = "email";
    // One address, nothing that a mail program or a page could read as more than that
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");

    private final Path file;
    private final Contact defaults;

    @Autowired
    public ContactStore(@Value("${base.file.directory}") final String baseFileDirectory,
                        @Value("${castlemock.contact.name:}") final String defaultName,
                        @Value("${castlemock.contact.email:}") final String defaultEmail) {
        this.file = Path.of(baseFileDirectory, FILE);
        // A setting that is not a valid value is left out, it must not break the pages
        this.defaults = new Contact(
                isValidName(clean(defaultName)) ? clean(defaultName) : "",
                isValidEmail(clean(defaultEmail)) ? clean(defaultEmail) : "");
    }

    /**
     * @return What the pages show: the stored value of each field, or the setting when the stored one is empty
     */
    public synchronized Contact read() {
        final Contact stored = readStored();
        return new Contact(
                stored.name().isEmpty() ? defaults.name() : stored.name(),
                stored.email().isEmpty() ? defaults.email() : stored.email());
    }

    /**
     * @throws IllegalArgumentException When the name or the address cannot be kept, with the reason
     */
    public synchronized Contact save(final Contact contact) {
        final String name = clean(contact.name());
        final String email = clean(contact.email());
        if (CONTROL.matcher(contact.name()).find() || !isValidName(name)) {
            throw new IllegalArgumentException("The name of the team can have up to " + MAX_NAME + " characters and no line breaks");
        }
        if (!isValidEmail(email)) {
            throw new IllegalArgumentException("The e-mail address is not valid");
        }
        final Properties properties = new Properties();
        properties.setProperty(NAME, name);
        properties.setProperty(EMAIL, email);
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "The contact of the team that runs Castle Mock");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save the contact in " + file, exception);
        }
        return read();
    }

    private Contact readStored() {
        if (!Files.isRegularFile(file)) {
            return new Contact("", "");
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Unable to read the contact from {}, it is shown as not set: {}", file, exception.toString());
            return new Contact("", "");
        }
        // The file can be edited by hand: what is not valid is not shown
        final String name = clean(properties.getProperty(NAME, ""));
        final String email = clean(properties.getProperty(EMAIL, ""));
        return new Contact(isValidName(name) ? name : "", isValidEmail(email) ? email : "");
    }

    private static String clean(final String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isValidName(final String name) {
        return name.length() <= MAX_NAME && !CONTROL.matcher(name).find();
    }

    private static boolean isValidEmail(final String email) {
        return email.isEmpty() || (email.length() <= MAX_EMAIL && EMAIL_PATTERN.matcher(email).matches());
    }

}
