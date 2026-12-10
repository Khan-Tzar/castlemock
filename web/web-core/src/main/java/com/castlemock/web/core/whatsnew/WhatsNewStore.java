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

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * The "What's new" notice: the notes of each version come with the application, the versions each
 * user has confirmed and the local note of the administrators are kept in one file of the data folder.
 * A user sees the notes of every version after the one they confirmed last, up to the running one;
 * a user who has never confirmed one sees the notes of every version in the list.
 */
@Component
public class WhatsNewStore {

    public static final String FILE = "whats-new.properties";
    public static final int MAX_NOTE = 2000;
    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsNewStore.class);
    private static final String NOTES = "/castlemock/whats-new.json";
    private static final String NOTE = "note";
    private static final String SEEN = "seen.";
    // Line breaks and tabs are part of a note, any other control character is not
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\r\\t]]");
    private static final Pattern VERSION = Pattern.compile("\\d+(\\.\\d+){0,3}");

    private final Path file;
    private final String version;
    private final List<WhatsNew.Release> releases;

    @Autowired
    public WhatsNewStore(@Value("${base.file.directory}") final String baseFileDirectory,
                         @Value("${app.version:Undefined}") final String version) {
        this(Path.of(baseFileDirectory, FILE), version, readNotes());
    }

    WhatsNewStore(final Path file, final String version, final List<WhatsNew.Release> releases) {
        this.file = file;
        this.version = version == null ? "" : version.trim();
        // Only the versions up to the running one, newest first; a version that is not a number is left out
        this.releases = releases.stream()
                .filter(release -> release.version() != null && VERSION.matcher(release.version()).matches())
                .filter(release -> compare(release.version(), this.version) <= 0)
                .sorted(Comparator.comparing(WhatsNew.Release::version, WhatsNewStore::compare).reversed())
                .toList();
    }

    /**
     * @param username The user who asks
     * @return The notes for this user
     */
    public synchronized WhatsNew read(final String username) {
        final Properties properties = load();
        final String seen = properties.getProperty(SEEN + username, "").trim();
        final List<WhatsNew.Release> unseen = seen.isEmpty() || !VERSION.matcher(seen).matches()
                ? releases
                : releases.stream().filter(release -> compare(release.version(), seen) > 0).toList();
        return new WhatsNew(version, unseen, releases, cleanNote(properties.getProperty(NOTE, "")));
    }

    /**
     * The user has read the notice: it is not shown to them again until a newer version runs.
     */
    public synchronized WhatsNew confirm(final String username) {
        final Properties properties = load();
        if (VERSION.matcher(version).matches()) {
            properties.setProperty(SEEN + username, version);
        } else if (!releases.isEmpty()) {
            // A build without a number (a development build) remembers the newest notes it has
            properties.setProperty(SEEN + username, releases.get(0).version());
        }
        store(properties);
        return read(username);
    }

    /**
     * @return The note as it is kept
     * @throws IllegalArgumentException When the note cannot be kept, with the reason
     */
    public synchronized String saveNote(final String note) {
        final String value = note == null ? "" : note.replace("\r\n", "\n").strip();
        if (value.length() > MAX_NOTE || CONTROL.matcher(value).find()) {
            throw new IllegalArgumentException("The note can have up to " + MAX_NOTE + " characters");
        }
        final Properties properties = load();
        properties.setProperty(NOTE, value);
        store(properties);
        return value;
    }

    /**
     * Compares two versions number by number: 2.10 is newer than 2.9, 2.0 is the same as 2.
     */
    static int compare(final String first, final String second) {
        final String[] a = first.split("[.-]");
        final String[] b = second.split("[.-]");
        for (int index = 0; index < Math.max(a.length, b.length); index++) {
            final int difference = Long.compare(number(a, index), number(b, index));
            if (difference != 0) {
                return difference;
            }
        }
        return 0;
    }

    private static long number(final String[] parts, final int index) {
        if (index >= parts.length) {
            return 0;
        }
        try {
            return Long.parseLong(parts[index]);
        } catch (NumberFormatException exception) {
            // 2.3-SNAPSHOT is 2.3 here; Undefined is newer than every version, so a build without one shows every note
            return index == 0 ? Long.MAX_VALUE : 0;
        }
    }

    private static String cleanNote(final String note) {
        final String value = note.strip();
        return value.length() > MAX_NOTE || CONTROL.matcher(value).find() ? "" : value;
    }

    private Properties load() {
        final Properties properties = new Properties();
        if (!Files.isRegularFile(file)) {
            return properties;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Unable to read {}, the notice is shown as if nothing was confirmed: {}", file, exception.toString());
            return new Properties();
        }
        return properties;
    }

    private void store(final Properties properties) {
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "The local note of the \"What's new\" notice and the version each user confirmed last");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to save " + file, exception);
        }
    }

    static List<WhatsNew.Release> readNotes() {
        try (InputStream input = WhatsNewStore.class.getResourceAsStream(NOTES)) {
            if (input == null) {
                LOGGER.warn("The notes of the versions ({}) are missing, the \"What's new\" notice is empty", NOTES);
                return List.of();
            }
            return parse(JsonMapper.builderWithJackson2Defaults().build().readTree(input));
        } catch (IOException exception) {
            LOGGER.warn("Unable to read the notes of the versions ({}), the \"What's new\" notice is empty: {}", NOTES, exception.toString());
            return List.of();
        }
    }

    static List<WhatsNew.Release> parse(final JsonNode root) {
        final List<WhatsNew.Release> releases = new ArrayList<>();
        for (final JsonNode release : root.path("versions")) {
            final List<WhatsNew.Item> items = new ArrayList<>();
            for (final JsonNode item : release.path("items")) {
                items.add(new WhatsNew.Item(item.path("title").asString(""), item.path("text").asString(""), item.path("link").asString("")));
            }
            if (!items.isEmpty()) {
                releases.add(new WhatsNew.Release(release.path("version").asString(""), List.copyOf(items)));
            }
        }
        return releases;
    }
}
