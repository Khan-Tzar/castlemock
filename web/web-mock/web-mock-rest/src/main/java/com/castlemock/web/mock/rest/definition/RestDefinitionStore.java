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


package com.castlemock.web.mock.rest.definition;

import com.castlemock.model.mock.rest.RestDefinitionType;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The definition files (OpenAPI, Swagger, WADL, RAML) that the REST projects were created from.
 * A file is kept when it is uploaded; a file with the name of a kept one replaces it.
 *
 * <p>Folder: <code>rest-definition/&lt;project id&gt;</code> in the data folder, with the files
 * and an index.</p>
 *
 * @since 1.86
 */
@Component
public final class RestDefinitionStore {

    /** A kept file. The content is read with {@link #content(String, String)} */
    public record Entry(String id, String name, RestDefinitionType type, long uploaded, String username, long size) {
    }

    /** A file that is not kept, with the reason for the user */
    public static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public Refused(final String message) {
            super(message);
        }
    }

    static final int MAX_FILES = 20;
    static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final String FOLDER = "rest-definition";
    private static final String INDEX = "index.json";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final char[] LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final Logger LOGGER = LoggerFactory.getLogger(RestDefinitionStore.class);

    private final Path folder;
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();
    private final SecureRandom random = new SecureRandom();
    // Without a folder (tests, parts built by hand) the files live here
    private final Map<String, List<Entry>> memoryIndex = new ConcurrentHashMap<>();
    private final Map<String, String> memoryContent = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> versions = new ConcurrentHashMap<>();

    public RestDefinitionStore() {
        this.folder = null;
    }

    @Autowired
    public RestDefinitionStore(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.folder = Path.of(baseFileDirectory, FOLDER);
    }

    /** Changes with every change of the files of the project: what was built from them is built again */
    public long version(final String projectId) {
        return versions.computeIfAbsent(projectId, id -> new AtomicLong()).get();
    }

    public synchronized List<Entry> list(final String projectId) {
        if (projectId == null || !ID.matcher(projectId).matches()) {
            return List.of();
        }
        if (folder == null) {
            return List.copyOf(memoryIndex.getOrDefault(projectId, List.of()));
        }
        final Path index = folder.resolve(projectId).resolve(INDEX);
        if (!Files.isRegularFile(index)) {
            return List.of();
        }
        try {
            return List.copyOf(mapper.readValue(index.toFile(), new TypeReference<List<Entry>>() { }));
        } catch (JacksonException exception) {
            LOGGER.warn("Unable to read the definition files of the project {}: {}", projectId, exception.toString());
            return List.of();
        }
    }

    public synchronized Optional<String> content(final String projectId, final String id) {
        if (id == null || !ID.matcher(id).matches() || list(projectId).stream().noneMatch(entry -> entry.id().equals(id))) {
            return Optional.empty();
        }
        if (folder == null) {
            return Optional.ofNullable(memoryContent.get(projectId + "/" + id));
        }
        try {
            return Optional.of(Files.readString(folder.resolve(projectId).resolve(id + ".def"), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            LOGGER.warn("Unable to read the definition file {} of the project {}: {}", id, projectId, exception.toString());
            return Optional.empty();
        }
    }

    /**
     * Keeps a file with the project. A kept file with the same name is replaced.
     *
     * @throws Refused When the file is too large or the project keeps too many files already
     */
    public synchronized Entry keep(final String projectId, final String name, final RestDefinitionType type,
                                   final String content, final String username) {
        if (projectId == null || !ID.matcher(projectId).matches()) {
            throw new Refused("The id of the project is not valid");
        }
        if (content == null || content.isBlank()) {
            throw new Refused("The definition file is empty");
        }
        final byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) {
            throw new Refused("The definition file is larger than " + MAX_BYTES / 1024 / 1024 + " MB");
        }
        final String clean = clean(name);
        final List<Entry> entries = new ArrayList<>(list(projectId));
        final Optional<Entry> same = entries.stream().filter(entry -> entry.name().equalsIgnoreCase(clean)).findFirst();
        if (same.isEmpty() && entries.size() >= MAX_FILES) {
            throw new Refused("The project keeps " + MAX_FILES + " definition files already. Delete one that is not used any more.");
        }
        final Entry entry = new Entry(same.map(Entry::id).orElseGet(this::newId), clean, type, System.currentTimeMillis(),
                clean(username), bytes.length);
        same.ifPresent(entries::remove);
        entries.add(entry);
        try {
            if (folder == null) {
                memoryContent.put(projectId + "/" + entry.id(), content);
            } else {
                Files.createDirectories(folder.resolve(projectId));
                Files.write(folder.resolve(projectId).resolve(entry.id() + ".def"), bytes);
            }
            write(projectId, entries);
        } catch (IOException exception) {
            throw new Refused("The definition file cannot be written: " + exception.getMessage());
        }
        return entry;
    }

    public synchronized boolean delete(final String projectId, final String id) {
        final List<Entry> entries = new ArrayList<>(list(projectId));
        if (id == null || !entries.removeIf(entry -> entry.id().equals(id))) {
            return false;
        }
        try {
            write(projectId, entries);
            if (folder == null) {
                memoryContent.remove(projectId + "/" + id);
            } else {
                Files.deleteIfExists(folder.resolve(projectId).resolve(id + ".def"));
            }
        } catch (IOException exception) {
            LOGGER.warn("Unable to delete the definition file {} of the project {}: {}", id, projectId, exception.toString());
        }
        return true;
    }

    /** The project is deleted: its files go with it */
    public synchronized void deleteProject(final String projectId) {
        if (projectId == null || !ID.matcher(projectId).matches()) {
            return;
        }
        memoryIndex.remove(projectId);
        memoryContent.keySet().removeIf(key -> key.startsWith(projectId + "/"));
        changed(projectId);
        if (folder == null || !Files.isDirectory(folder.resolve(projectId))) {
            return;
        }
        try (Stream<Path> files = Files.list(folder.resolve(projectId))) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
            Files.deleteIfExists(folder.resolve(projectId));
        } catch (IOException exception) {
            LOGGER.warn("Unable to delete the definition files of the project {}: {}", projectId, exception.toString());
        }
    }

    private void write(final String projectId, final List<Entry> entries) throws IOException {
        if (folder == null) {
            memoryIndex.put(projectId, List.copyOf(entries));
        } else {
            final Path index = folder.resolve(projectId).resolve(INDEX);
            Files.createDirectories(index.getParent());
            final Path temporary = index.resolveSibling(INDEX + ".tmp");
            try {
                mapper.writeValue(temporary.toFile(), entries);
            } catch (JacksonException exception) {
                // Unchecked in Jackson 3: the callers handle a file that cannot be written as an IOException
                throw new IOException(exception.getOriginalMessage(), exception);
            }
            Files.move(temporary, index, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        }
        changed(projectId);
    }

    private void changed(final String projectId) {
        versions.computeIfAbsent(projectId, id -> new AtomicLong()).incrementAndGet();
    }

    private String newId() {
        final StringBuilder id = new StringBuilder();
        for (int index = 0; index < 8; index++) {
            id.append(LETTERS[random.nextInt(LETTERS.length)]);
        }
        return id.toString();
    }

    /** A name for the page and for a download: the last part of a path, without control characters */
    /** The name that a file is kept under: an upload with this name replaces the kept file with it */
    public static String nameOf(final String name) {
        return clean(name);
    }

    private static String clean(final String name) {
        String clean = name == null ? "" : name.replace('\\', '/');
        clean = clean.substring(clean.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\"<>]", "_").trim();
        if (clean.length() > 120) {
            clean = clean.substring(0, 120);
        }
        return clean.isEmpty() ? "definition" : clean;
    }

}
