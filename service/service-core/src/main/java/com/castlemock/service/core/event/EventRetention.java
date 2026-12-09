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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * How many events a project keeps and for how long. By default all projects of a kind share one
 * small store of the latest events. A project whose tests check the requests that it received
 * needs more: it can get a number and a time of its own, and its events are then kept apart
 * from the shared store.
 */
@Component
public final class EventRetention {

    public static final int MAX_EVENTS = 10_000;
    public static final int MAX_DAYS = 365;

    /**
     * @param max  The number of events that the project keeps
     * @param days The number of days that an event is kept
     */
    public record Rule(int max, int days) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(EventRetention.class);
    private static final String FILE = "event-retention.properties";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private final Path file;
    private final Map<String, Rule> rules = new ConcurrentHashMap<>();

    /** For tests and for the parts that are built by hand: nothing is kept in a file */
    public EventRetention() {
        this.file = null;
    }

    @Autowired
    public EventRetention(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.file = Path.of(baseFileDirectory, FILE);
        read();
    }

    /** True while no project has a rule of its own: the events are kept as they always were */
    public boolean isEmpty() {
        return rules.isEmpty();
    }

    /**
     * @param kind REST, SOAP, GRPC or MQ
     */
    public Optional<Rule> rule(final String kind, final String projectId) {
        return projectId == null ? Optional.empty() : Optional.ofNullable(rules.get(kind + "." + projectId));
    }

    /**
     * Sets the rule of a project, or takes it away when both numbers are missing or zero.
     *
     * @throws IllegalArgumentException When a number is out of range or the id is not an id
     */
    public synchronized Optional<Rule> set(final String kind, final String projectId, final Integer max, final Integer days) {
        if (!"REST".equals(kind) && !"SOAP".equals(kind) && !"GRPC".equals(kind) && !"MQ".equals(kind)) {
            throw new IllegalArgumentException("The kind is REST, SOAP, GRPC or MQ");
        }
        if (projectId == null || !ID.matcher(projectId).matches()) {
            throw new IllegalArgumentException("The id of the project is not valid");
        }
        final boolean none = (max == null || max == 0) && (days == null || days == 0);
        if (none) {
            rules.remove(kind + "." + projectId);
            write();
            return Optional.empty();
        }
        if (max == null || max < 1 || max > MAX_EVENTS) {
            throw new IllegalArgumentException("The number of events is between 1 and " + MAX_EVENTS);
        }
        if (days == null || days < 1 || days > MAX_DAYS) {
            throw new IllegalArgumentException("The number of days is between 1 and " + MAX_DAYS);
        }
        final Rule rule = new Rule(max, days);
        rules.put(kind + "." + projectId, rule);
        write();
        return Optional.of(rule);
    }

    /**
     * Which events have to go after a new one was saved.
     *
     * @param events    All events of the kind, the new one among them
     * @param sharedMax The size of the shared store of the projects without a rule
     * @return The events to delete
     */
    public <E> List<E> toDelete(final String kind, final String projectId, final List<E> events,
                                final Function<E, String> eventProject, final Function<E, Date> eventDate,
                                final int sharedMax, final long now) {
        final Optional<Rule> rule = rule(kind, projectId);
        final java.util.Comparator<E> newestFirst = java.util.Comparator.comparing(eventDate).reversed();
        if (rule.isPresent()) {
            final long oldest = now - rule.get().days() * 86_400_000L;
            final List<E> own = events.stream()
                    .filter(event -> projectId.equals(eventProject.apply(event)))
                    .sorted(newestFirst)
                    .toList();
            final java.util.ArrayList<E> result = new java.util.ArrayList<>();
            for (int index = 0; index < own.size(); index++) {
                if (index >= rule.get().max() || eventDate.apply(own.get(index)).getTime() < oldest) {
                    result.add(own.get(index));
                }
            }
            return result;
        }
        // The shared store: the projects that have a rule of their own do not count in it
        final List<E> shared = events.stream()
                .filter(event -> rule(kind, eventProject.apply(event)).isEmpty())
                .sorted(newestFirst)
                .toList();
        return shared.size() > sharedMax ? List.copyOf(shared.subList(sharedMax, shared.size())) : List.of();
    }

    /**
     * Reads the file again, after it was put back from a backup.
     */
    public synchronized void reload() {
        rules.clear();
        read();
    }

    private void read() {
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (Exception exception) {
            LOGGER.warn("Unable to read {}, every project keeps its events the default way: {}", file, exception.toString());
            return;
        }
        for (final String key : properties.stringPropertyNames()) {
            try {
                final String[] values = properties.getProperty(key).split(",");
                final int max = Integer.parseInt(values[0].trim());
                final int days = Integer.parseInt(values[1].trim());
                if (max >= 1 && max <= MAX_EVENTS && days >= 1 && days <= MAX_DAYS) {
                    rules.put(key, new Rule(max, days));
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("The line {} of {} is not a number of events and a number of days, it is left out", key, file);
            }
        }
    }

    private void write() {
        if (file == null) {
            return;
        }
        final Properties properties = new Properties();
        rules.forEach((key, rule) -> properties.setProperty(key, rule.max() + "," + rule.days()));
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "Events kept by a project: <kind>.<project id> = <number of events>,<number of days>");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to save " + file, exception);
        }
    }

}
