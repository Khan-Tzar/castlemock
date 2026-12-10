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


package com.castlemock.web.core.definition;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The setting of a project that says what happens with a request that does not match the definition
 * (WSDL, OpenAPI) of the project. A project without a setting is {@link Mode#OFF}: it answers as it
 * always did, and nothing is checked.
 *
 * @since 1.86
 */
@Component
public final class DefinitionChecks {

    public enum Mode {
        /** Nothing is checked */
        OFF,
        /** The request is answered as usual, the event says what did not match */
        WARN,
        /** The request is refused with the reason */
        REFUSE
    }

    /** A list of problems is never longer than this: the first ones tell what is wrong */
    public static final int MAX_PROBLEMS = 10;
    private static final int MAX_PROBLEM_LENGTH = 400;
    private static final String FILE = "definition-checks.json";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Logger LOGGER = LoggerFactory.getLogger(DefinitionChecks.class);

    private final Path file;
    private final Map<String, Mode> modes = new ConcurrentHashMap<>();
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

    /** For tests and for the parts that are built by hand: nothing is kept in a file */
    public DefinitionChecks() {
        this.file = null;
    }

    @Autowired
    public DefinitionChecks(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.file = Path.of(baseFileDirectory, FILE);
        read();
    }

    /**
     * @param kind REST or SOAP
     */
    public Mode mode(final String kind, final String projectId) {
        if (modes.isEmpty() || kind == null || projectId == null) {
            return Mode.OFF;
        }
        return modes.getOrDefault(key(kind, projectId), Mode.OFF);
    }

    /**
     * @throws IllegalArgumentException When the kind, the id or the mode cannot be used, with the reason
     */
    public synchronized Mode set(final String kind, final String projectId, final Mode mode) {
        final String name = kind == null ? "" : kind.toUpperCase(Locale.ROOT);
        if (!"REST".equals(name) && !"SOAP".equals(name)) {
            throw new IllegalArgumentException("The kind is REST or SOAP");
        }
        if (projectId == null || !ID.matcher(projectId).matches()) {
            throw new IllegalArgumentException("The id of the project is not valid");
        }
        if (mode == null) {
            throw new IllegalArgumentException("The mode is OFF, WARN or REFUSE");
        }
        if (mode == Mode.OFF) {
            modes.remove(key(name, projectId));
        } else {
            modes.put(key(name, projectId), mode);
        }
        write();
        return mode;
    }

    /**
     * The problems as one text for the event of a request: one per line, the first ones only.
     *
     * @return null when there is no problem
     */
    public static String text(final List<String> problems) {
        if (problems == null || problems.isEmpty()) {
            return null;
        }
        final StringBuilder text = new StringBuilder();
        for (int index = 0; index < problems.size() && index < MAX_PROBLEMS; index++) {
            final String problem = problems.get(index);
            if (index > 0) {
                text.append('\n');
            }
            text.append(problem.length() > MAX_PROBLEM_LENGTH ? problem.substring(0, MAX_PROBLEM_LENGTH) + "..." : problem);
        }
        if (problems.size() > MAX_PROBLEMS) {
            text.append("\n... and ").append(problems.size() - MAX_PROBLEMS).append(" more");
        }
        return text.toString();
    }

    private static String key(final String kind, final String projectId) {
        return kind.toUpperCase(Locale.ROOT) + ":" + projectId;
    }

    private void read() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            final Map<String, Mode> stored = mapper.readValue(file.toFile(), new TypeReference<Map<String, Mode>>() { });
            stored.forEach((key, mode) -> {
                if (mode != null && mode != Mode.OFF) {
                    modes.put(key, mode);
                }
            });
        } catch (Exception exception) {
            // Without the file nothing is checked: the mocks answer as they did before the setting existed
            LOGGER.warn("Unable to read the definition checks from {}, no project is checked: {}", file, exception.toString());
        }
    }

    private void write() {
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            mapper.writeValue(temporary.toFile(), new TreeMap<>(modes));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            LOGGER.warn("Unable to write the definition checks to {}: {}", file, exception.toString());
        }
    }

}
