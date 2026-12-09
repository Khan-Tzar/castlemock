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

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Temporary responses: "the calls of this caller get this response until that time". Only the
 * calls of that caller are answered with it, everybody else is answered as before, and it ends
 * by itself. Nothing is switched on or off for it.
 * <p>
 * They are kept in memory: a restart of Castle Mock ends them, which is the safe side for
 * something that is meant to be temporary. The callers that were seen on an operation or a
 * method are remembered here as well, so that the page can offer them.
 */
@Component
public class TemporaryResponses {

    public static final int DEFAULT_MINUTES = 60;
    public static final int MAX_MINUTES = 24 * 60;
    private static final int MAX_CALLERS_PER_TARGET = 30;
    private static final int MAX_TARGETS = 5000;
    /** More active ones than people can run tests at the same time: a script that runs away stops here */
    static final int MAX_ACTIVE = 500;
    /** The ids of Castle Mock: letters, digits, '-' and '_' */
    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[A-Za-z0-9_-]{1,64}");

    public enum CallerKind {
        /** The mark that the caller put into the address of the mock */
        MARK,
        /** The address of the caller, for the calls that have no mark */
        HOST
    }

    /**
     * @param targetId The id of the operation (SOAP) or the method (REST)
     * @param until    When it ends, in milliseconds
     */
    public record Entry(String id, String kind, String projectId, String targetId, String mockResponseId,
                        String mockResponseName, CallerKind callerKind, String caller, String username,
                        long created, long until) {
    }

    public record SeenCaller(CallerKind kind, String value, long lastSeen) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    /** Read without the lock on every call of a mock: with nothing active the call goes on at once */
    private volatile boolean anyActive;
    private final Map<String, Map<String, SeenCaller>> seen = new LinkedHashMap<>(16, 0.75f, true);
    private LongSupplier clock = System::currentTimeMillis;

    void setClock(final LongSupplier clock) {
        this.clock = clock;
    }

    /**
     * @throws IllegalArgumentException When something is missing or the time is out of range, with the reason
     */
    public synchronized Entry create(final String kind, final String projectId, final String targetId,
                                     final String mockResponseId, final String mockResponseName,
                                     final CallerKind callerKind, final String caller, final String username,
                                     final Integer minutes) {
        final String cleanCaller = MockCaller.clean(caller);
        if (isBlank(targetId) || isBlank(mockResponseId) || callerKind == null || cleanCaller.isEmpty()) {
            throw new IllegalArgumentException("The operation or method, the mock response and the caller are needed");
        }
        // The ids end in the log and in the events: only what an id of Castle Mock can be
        if (!ID.matcher(targetId).matches() || !ID.matcher(mockResponseId).matches()
                || (!isBlank(projectId) && !ID.matcher(projectId).matches())) {
            throw new IllegalArgumentException("The id of the project, the operation or method or the mock response is not valid");
        }
        if (!"REST".equals(kind) && !"SOAP".equals(kind) && !"GRPC".equals(kind)) {
            throw new IllegalArgumentException("The kind is REST, SOAP or GRPC");
        }
        final int time = minutes == null ? DEFAULT_MINUTES : minutes;
        if (time < 1 || time > MAX_MINUTES) {
            throw new IllegalArgumentException("The time is between 1 minute and one day (" + MAX_MINUTES + " minutes)");
        }
        removeExpired();
        // One caller has one temporary response on an operation: a new one takes the place of the old
        entries.values().removeIf(entry -> entry.kind().equals(kind) && entry.targetId().equals(targetId)
                && entry.callerKind() == callerKind && entry.caller().equalsIgnoreCase(cleanCaller));
        if (entries.size() >= MAX_ACTIVE) {
            throw new IllegalArgumentException("There are " + MAX_ACTIVE + " active temporary responses, stop some first");
        }
        final long now = clock.getAsLong();
        final Entry entry = new Entry(UUID.randomUUID().toString(), kind, MockCaller.clean(projectId),
                targetId, mockResponseId, MockCaller.clean(mockResponseName), callerKind, cleanCaller,
                MockCaller.clean(username), now, now + time * 60_000L);
        entries.put(entry.id(), entry);
        anyActive = true;
        return entry;
    }

    /**
     * @return The temporary responses that are active, of one operation or method, or all when the id is null
     */
    public synchronized List<Entry> active(final String targetId) {
        removeExpired();
        return entries.values().stream()
                .filter(entry -> targetId == null || entry.targetId().equals(targetId))
                .sorted(Comparator.comparingLong(Entry::until))
                .toList();
    }

    public synchronized Optional<Entry> stop(final String id) {
        final Optional<Entry> stopped = Optional.ofNullable(entries.remove(id));
        anyActive = !entries.isEmpty();
        return stopped;
    }

    /**
     * The temporary response for one call. A call with a mark is matched by its mark only; the
     * address counts only for a call that has no mark.
     */
    public Optional<Entry> find(final String kind, final String targetId, final Optional<String> mark, final String host) {
        if (!anyActive) {
            return Optional.empty();
        }
        synchronized (this) {
            removeExpired();
            final CallerKind callerKind = mark.isPresent() ? CallerKind.MARK : CallerKind.HOST;
            final String caller = mark.orElse(host);
            // The kind as well: an id of a REST method and of a SOAP operation can be the same
            return entries.values().stream()
                    .filter(entry -> entry.kind().equals(kind) && entry.targetId().equals(targetId)
                            && entry.callerKind() == callerKind && entry.caller().equalsIgnoreCase(caller))
                    .findFirst();
        }
    }

    /**
     * Remembers who called an operation or method, for the list that the page offers.
     */
    public synchronized void seen(final String targetId, final Optional<String> mark, final String host) {
        final CallerKind kind = mark.isPresent() ? CallerKind.MARK : CallerKind.HOST;
        final String value = mark.orElse(host);
        if (targetId == null || value == null || value.isEmpty()) {
            return;
        }
        final Map<String, SeenCaller> callers = seen.computeIfAbsent(targetId,
                key -> new LinkedHashMap<>(8, 0.75f, true));
        callers.put(kind + ":" + value.toLowerCase(), new SeenCaller(kind, value, clock.getAsLong()));
        trim(callers, MAX_CALLERS_PER_TARGET);
        trim(seen, MAX_TARGETS);
    }

    /**
     * @return The callers that were seen on the operation or method, the latest first
     */
    public synchronized List<SeenCaller> callers(final String targetId) {
        final Map<String, SeenCaller> callers = seen.get(targetId);
        if (callers == null) {
            return List.of();
        }
        final List<SeenCaller> result = new ArrayList<>(callers.values());
        result.sort(Comparator.comparingLong(SeenCaller::lastSeen).reversed());
        return result;
    }

    private void removeExpired() {
        final long now = clock.getAsLong();
        entries.values().removeIf(entry -> entry.until() <= now);
        anyActive = !entries.isEmpty();
    }

    /** The maps are in access order: the first entries are the ones that were not used for the longest time */
    private static void trim(final Map<String, ?> map, final int max) {
        final Iterator<String> keys = map.keySet().iterator();
        while (map.size() > max && keys.hasNext()) {
            keys.next();
            keys.remove();
        }
    }

    private static boolean isBlank(final String value) {
        return value == null || value.isBlank();
    }

}
