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


package com.castlemock.web.core.scenario;

import jakarta.annotation.PreDestroy;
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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Counts how the response of one test was chosen: by the header of the request, by a temporary
 * response, or the old way, by switching responses off for everybody. The numbers tell whether
 * people found the new ways. They are kept in the data folder and written in the background.
 */
@Component
public final class ResponseChoiceCounter {

    public enum Way {
        /** A request named its response with the header */
        HEADER,
        /** A call was answered with a temporary response */
        TEMPORARY_ANSWER,
        /** A temporary response was set up on a page or with the REST API */
        TEMPORARY_SET,
        /** A mock response was switched off, the way that changes the answer for everybody */
        SWITCHED_OFF,
        /** A call was answered by a response rule (by test data) */
        RULE,
        /** A response rule was made on a page or with the REST API */
        RULE_SET
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(ResponseChoiceCounter.class);
    private static final String FILE = "response-choice.properties";
    private static final String SINCE = "since";

    private final Path file;
    private final Map<Way, AtomicLong> counts = new EnumMap<>(Way.class);
    private final AtomicBoolean changed = new AtomicBoolean();
    private final ScheduledExecutorService writer;
    private long since = System.currentTimeMillis();

    /** For tests and for the parts that are built by hand: counts in memory only */
    public ResponseChoiceCounter() {
        this.file = null;
        this.writer = null;
        for (final Way way : Way.values()) {
            counts.put(way, new AtomicLong());
        }
    }

    @Autowired
    public ResponseChoiceCounter(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.file = Path.of(baseFileDirectory, FILE);
        for (final Way way : Way.values()) {
            counts.put(way, new AtomicLong());
        }
        read();
        this.writer = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "response-choice-counter");
            thread.setDaemon(true);
            return thread;
        });
        this.writer.scheduleWithFixedDelay(this::write, 30, 30, TimeUnit.SECONDS);
    }

    public void count(final Way way) {
        counts.get(way).incrementAndGet();
        changed.set(true);
    }

    /**
     * @return The numbers by way, and since when they are counted (milliseconds)
     */
    public Map<String, Long> read(final boolean withSince) {
        final Map<String, Long> result = new LinkedHashMap<>();
        counts.forEach((way, count) -> result.put(way.name(), count.get()));
        if (withSince) {
            result.put(SINCE, since);
        }
        return result;
    }

    @PreDestroy
    public void stop() {
        if (writer != null) {
            writer.shutdownNow();
            write();
        }
    }

    private void read() {
        if (!Files.isRegularFile(file)) {
            changed.set(true);
            return;
        }
        final Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
            for (final Way way : Way.values()) {
                counts.get(way).set(Long.parseLong(properties.getProperty(way.name(), "0")));
            }
            since = Long.parseLong(properties.getProperty(SINCE, String.valueOf(since)));
        } catch (Exception exception) {
            LOGGER.warn("Unable to read the counters from {}, they start again: {}", file, exception.toString());
        }
    }

    private synchronized void write() {
        if (file == null || !changed.getAndSet(false)) {
            return;
        }
        final Properties properties = new Properties();
        read(true).forEach((key, value) -> properties.setProperty(key, String.valueOf(value)));
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            try (Writer out = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(out, "How the response of one test was chosen");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            LOGGER.warn("Unable to write the counters to {}: {}", file, exception.toString());
        }
    }

}
