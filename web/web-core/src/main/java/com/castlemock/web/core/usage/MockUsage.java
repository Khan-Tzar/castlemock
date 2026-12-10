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


package com.castlemock.web.core.usage;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.LongSupplier;

/**
 * Counts the calls of the mocks: for each project, port or application, resource, operation or
 * method and mock response the number of calls, the calls of each of the last days and the time
 * of the last call. A mock that nobody edits can still be called every day; these numbers tell
 * which projects are really unused.
 * <p>
 * A call only adds to counters in memory. They are written to the data folder in the background,
 * once a minute and when Castle Mock stops, so counting does not slow down the answers.
 */
@Component
public final class MockUsage {

    /** The calls of so many days are kept for each counter */
    public static final int DAYS = 31;

    public enum Level { PROJECT, GROUP, RESOURCE, TARGET, RESPONSE }

    /** The numbers of one counter */
    public record Numbers(long total, long lastDays, Long lastCall) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(MockUsage.class);
    private static final String FILE = "usage.json";
    private static final String RESPONSE_ATTRIBUTE = MockUsage.class.getName() + ".mockResponseId";

    private static final class Counter {
        private final LongAdder total = new LongAdder();
        private final AtomicLong lastCall = new AtomicLong();
        private final ConcurrentHashMap<Long, LongAdder> days = new ConcurrentHashMap<>();

        private void add(final long now, final long day) {
            total.increment();
            lastCall.accumulateAndGet(now, Math::max);
            days.computeIfAbsent(day, key -> new LongAdder()).increment();
        }
    }

    /** What the file holds for one counter */
    private record Stored(long total, long lastCall, Map<Long, Long> days) {
    }

    private record StoredFile(long since, Map<String, Stored> counters) {
    }

    private final Path file;
    private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();
    private final AtomicBoolean changed = new AtomicBoolean();
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();
    private final ScheduledExecutorService writer;
    private LongSupplier clock = System::currentTimeMillis;
    private volatile long since;

    /** For tests and for the parts that are built by hand: counts in memory only */
    public MockUsage() {
        this.file = null;
        this.writer = null;
        this.since = clock.getAsLong();
    }

    @Autowired
    public MockUsage(@Value("${base.file.directory}") final String baseFileDirectory) {
        this.file = Path.of(baseFileDirectory, "usage", FILE);
        this.since = clock.getAsLong();
        read();
        this.writer = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "mock-usage-writer");
            thread.setDaemon(true);
            return thread;
        });
        this.writer.scheduleWithFixedDelay(this::write, 60, 60, TimeUnit.SECONDS);
    }

    void setClock(final LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * Leaves the id of the mock response that answers this request, for {@link #record}.
     */
    public static void markResponse(final HttpServletRequest request, final String mockResponseId) {
        if (request != null && mockResponseId != null) {
            request.setAttribute(RESPONSE_ATTRIBUTE, mockResponseId);
        }
    }

    /**
     * Counts one call.
     *
     * @param kind       REST or SOAP
     * @param groupId    The id of the port (SOAP) or the application (REST)
     * @param resourceId The id of the resource (REST), null for SOAP
     * @param targetId   The id of the operation (SOAP) or the method (REST)
     * @param request    The request, it holds the id of the mock response when one answered
     */
    public void record(final String kind, final String projectId, final String groupId, final String resourceId,
                       final String targetId, final HttpServletRequest request) {
        final long now = clock.getAsLong();
        final long day = day(now);
        add(key(kind, Level.PROJECT, projectId), now, day);
        add(key(kind, Level.GROUP, groupId), now, day);
        add(key(kind, Level.RESOURCE, resourceId), now, day);
        add(key(kind, Level.TARGET, targetId), now, day);
        final Object response = request == null ? null : request.getAttribute(RESPONSE_ATTRIBUTE);
        add(key(kind, Level.RESPONSE, response == null ? null : response.toString()), now, day);
        changed.set(true);
    }

    /**
     * @return The numbers of one counter, with the calls of the last {@code days} days
     */
    public Numbers numbers(final String kind, final Level level, final String id, final int days) {
        final Counter counter = counters.get(key(kind, level, id));
        if (counter == null) {
            return new Numbers(0, 0, null);
        }
        final long today = day(clock.getAsLong());
        final long first = today - Math.max(1, Math.min(days, DAYS)) + 1;
        long lastDays = 0;
        for (final Map.Entry<Long, LongAdder> entry : counter.days.entrySet()) {
            if (entry.getKey() >= first && entry.getKey() <= today) {
                lastDays += entry.getValue().sum();
            }
        }
        final long last = counter.lastCall.get();
        return new Numbers(counter.total.sum(), lastDays, last == 0 ? null : last);
    }

    /**
     * @return The numbers of every counter of one kind and level, by id
     */
    public Map<String, Numbers> all(final String kind, final Level level, final int days) {
        final String prefix = kind + ":" + level + ":";
        final Map<String, Numbers> result = new HashMap<>();
        for (final String key : counters.keySet()) {
            if (key.startsWith(prefix)) {
                final String id = key.substring(prefix.length());
                result.put(id, numbers(kind, level, id, days));
            }
        }
        return result;
    }

    /** Since when the calls are counted, in milliseconds */
    public long getSince() {
        return since;
    }

    @PreDestroy
    public void stop() {
        if (writer != null) {
            writer.shutdownNow();
            write();
        }
    }

    private void add(final String key, final long now, final long day) {
        if (key != null) {
            counters.computeIfAbsent(key, ignored -> new Counter()).add(now, day);
        }
    }

    private static String key(final String kind, final Level level, final String id) {
        return id == null || id.isEmpty() ? null : kind + ":" + level + ":" + id;
    }

    private static long day(final long millis) {
        return LocalDate.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneOffset.UTC).toEpochDay();
    }

    private void read() {
        if (!Files.isRegularFile(file)) {
            changed.set(true);
            return;
        }
        try {
            final StoredFile stored = mapper.readValue(file.toFile(), new TypeReference<StoredFile>() { });
            since = stored.since() > 0 ? stored.since() : since;
            if (stored.counters() != null) {
                stored.counters().forEach((key, value) -> {
                    final Counter counter = new Counter();
                    counter.total.add(value.total());
                    counter.lastCall.set(value.lastCall());
                    if (value.days() != null) {
                        value.days().forEach((day, count) -> {
                            final LongAdder adder = new LongAdder();
                            adder.add(count);
                            counter.days.put(day, adder);
                        });
                    }
                    counters.put(key, counter);
                });
            }
        } catch (Exception exception) {
            // A broken file must not stop Castle Mock. The counting starts again; the old file is kept aside
            LOGGER.warn("Unable to read the usage of the mocks from {}, the counting starts again: {}", file, exception.toString());
            try {
                Files.move(file, file.resolveSibling(FILE + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
                // Written over at the next write
            }
            changed.set(true);
        }
    }

    synchronized void write() {
        if (file == null || !changed.getAndSet(false)) {
            return;
        }
        final long oldest = day(clock.getAsLong()) - DAYS + 1;
        final Map<String, Stored> stored = new LinkedHashMap<>();
        counters.forEach((key, counter) -> {
            // The days that are older than the kept ones are dropped
            counter.days.keySet().removeIf(day -> day < oldest);
            final Map<Long, Long> days = new LinkedHashMap<>();
            counter.days.forEach((day, count) -> days.put(day, count.sum()));
            stored.put(key, new Stored(counter.total.sum(), counter.lastCall.get(), days));
        });
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            mapper.writeValue(temporary.toFile(), new StoredFile(since, stored));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            changed.set(true);
            LOGGER.warn("Unable to write the usage of the mocks to {}: {}", file, exception.toString());
        }
    }

    /** For the tests: the counters as they are written */
    Map<String, Numbers> snapshot() {
        final Map<String, Numbers> result = new HashMap<>();
        counters.forEach((key, counter) -> result.put(key, new Numbers(counter.total.sum(), 0,
                counter.lastCall.get() == 0 ? null : counter.lastCall.get())));
        return Objects.requireNonNull(result);
    }

}
