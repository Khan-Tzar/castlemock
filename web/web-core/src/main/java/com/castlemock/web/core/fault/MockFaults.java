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


package com.castlemock.web.core.fault;

import com.castlemock.model.core.http.HttpHeader;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestWrapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * Faults that a mock plays, to test how the calling system behaves when its partner is slow,
 * does not answer, cuts the connection or fails now and then.
 * <p>
 * A fault is set on an operation or a method, for everybody who calls it and until it is
 * switched off or its time is over; or one request asks for it with a header, and nobody else
 * is affected. An operation or method without a fault, which is every one until somebody sets
 * it, is answered exactly as before.
 */
@Component
public final class MockFaults {

    public static final String DEFAULT_HEADER = "X-Mock-Fault";
    /** No delay and no silence is longer than this: a call holds a thread of the server while it waits */
    public static final int MAX_SECONDS = 300;
    /** So many calls wait at the same time at most; the next ones are not held, so that the other mocks keep answering */
    public static final int MAX_WAITING = 20;
    private static final String PLAYED = MockFaults.class.getName() + ".played";
    private static final String FILE = "faults.json";
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Logger LOGGER = LoggerFactory.getLogger(MockFaults.class);

    public enum Type {
        /** The answer comes later: after a fixed time or a random time between two values */
        DELAY,
        /** Nothing is sent: the connection stays open for a time and is closed then */
        NO_ANSWER,
        /** The connection is closed at once, without an answer */
        DROP,
        /** The answer comes with an empty body */
        EMPTY,
        /** The answer is cut in the middle: half of the body, then the connection is closed */
        CUT,
        /** A share of the calls gets a chosen mock response, the rest is answered as usual */
        ERROR_SHARE
    }

    /**
     * @param millisMin      DELAY: the time, or the lower end of the random time
     * @param millisMax      DELAY: the upper end of the random time
     * @param seconds        NO_ANSWER: how long the connection stays open
     * @param percent        ERROR_SHARE: the share of the calls, 1 to 100
     * @param mockResponseId ERROR_SHARE: the mock response that these calls get
     * @param until          When the fault switches off by itself, in milliseconds; null for no end
     */
    public record Fault(String kind, String projectId, String targetId, Type type, Integer millisMin, Integer millisMax,
                        Integer seconds, Integer percent, String mockResponseId, String mockResponseName,
                        String username, long created, Long until) {
    }

    /** What the mock path still has to do after {@link #before}: answer as usual, or one of the faults that touch the answer */
    public enum Finish { NORMAL, DROP, EMPTY, CUT }

    /** The request asked for a fault with a header that cannot be read */
    public static class UnknownFaultException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public UnknownFaultException(final String message) {
            super(message);
        }
    }

    private final Path file;
    private final String header;
    private final Map<String, Fault> faults = new ConcurrentHashMap<>();
    private final AtomicInteger waiting = new AtomicInteger();
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();
    private LongSupplier clock = System::currentTimeMillis;
    private Sleeper sleeper = Thread::sleep;

    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    /** For tests and for the parts that are built by hand: nothing is kept in a file */
    public MockFaults() {
        this.file = null;
        this.header = DEFAULT_HEADER;
    }

    @Autowired
    public MockFaults(@Value("${base.file.directory}") final String baseFileDirectory,
                      @Value("${castlemock.mock.fault.header:" + DEFAULT_HEADER + "}") final String header) {
        this.file = Path.of(baseFileDirectory, FILE);
        this.header = header == null || header.isBlank() ? DEFAULT_HEADER : header.trim();
        read();
    }

    void setClock(final LongSupplier clock) {
        this.clock = clock;
    }

    void setSleeper(final Sleeper sleeper) {
        this.sleeper = sleeper;
    }

    /** The name of the header with which one request asks for a fault */
    public String getHeader() {
        return header;
    }

    /**
     * Sets the fault of an operation or method. A fault that was there is replaced.
     *
     * @param minutes After so many minutes the fault switches off by itself; null for no end
     * @throws IllegalArgumentException When a value is missing or out of range, with the reason
     */
    public synchronized Fault set(final Fault wanted, final String username, final Integer minutes) {
        if (!"REST".equals(wanted.kind()) && !"SOAP".equals(wanted.kind()) && !"GRPC".equals(wanted.kind())) {
            throw new IllegalArgumentException("The kind is REST, SOAP or GRPC");
        }
        if (wanted.targetId() == null || !ID.matcher(wanted.targetId()).matches()
                || (wanted.projectId() != null && !wanted.projectId().isEmpty() && !ID.matcher(wanted.projectId()).matches())) {
            throw new IllegalArgumentException("The id of the project or of the operation or method is not valid");
        }
        if (wanted.type() == null) {
            throw new IllegalArgumentException("The kind of the fault is needed");
        }
        if (minutes != null && (minutes < 1 || minutes > 7 * 24 * 60)) {
            throw new IllegalArgumentException("The time is between 1 minute and 7 days, or empty for no end");
        }
        Integer millisMin = null;
        Integer millisMax = null;
        Integer seconds = null;
        Integer percent = null;
        String mockResponseId = null;
        String mockResponseName = null;
        switch (wanted.type()) {
            case DELAY -> {
                millisMin = wanted.millisMin();
                millisMax = wanted.millisMax() == null ? millisMin : wanted.millisMax();
                if (millisMin == null || millisMin < 0 || millisMax < millisMin || millisMax > MAX_SECONDS * 1000) {
                    throw new IllegalArgumentException("The delay is between 0 and " + MAX_SECONDS * 1000
                            + " milliseconds, and the second value is not smaller than the first");
                }
            }
            case NO_ANSWER -> {
                seconds = wanted.seconds() == null ? MAX_SECONDS : wanted.seconds();
                if (seconds < 1 || seconds > MAX_SECONDS) {
                    throw new IllegalArgumentException("The time without an answer is between 1 and " + MAX_SECONDS + " seconds");
                }
            }
            case ERROR_SHARE -> {
                percent = wanted.percent();
                mockResponseId = wanted.mockResponseId();
                mockResponseName = clean(wanted.mockResponseName());
                if (percent == null || percent < 1 || percent > 100) {
                    throw new IllegalArgumentException("The share is between 1 and 100 percent");
                }
                if (mockResponseId == null || !ID.matcher(mockResponseId).matches()) {
                    throw new IllegalArgumentException("The mock response for the share of the calls is needed");
                }
            }
            default -> { }
        }
        final long now = clock.getAsLong();
        final Fault fault = new Fault(wanted.kind(), wanted.projectId(), wanted.targetId(), wanted.type(), millisMin, millisMax,
                seconds, percent, mockResponseId, mockResponseName, clean(username), now,
                minutes == null ? null : now + minutes * 60_000L);
        faults.put(key(fault.kind(), fault.targetId()), fault);
        write();
        return fault;
    }

    public synchronized Optional<Fault> stop(final String kind, final String targetId) {
        final Optional<Fault> stopped = Optional.ofNullable(faults.remove(key(kind, targetId)));
        if (stopped.isPresent()) {
            write();
        }
        return stopped;
    }

    /**
     * @return The fault that is on for the operation or method
     */
    public Optional<Fault> active(final String kind, final String targetId) {
        final Fault fault = faults.get(key(kind, targetId));
        if (fault == null) {
            return Optional.empty();
        }
        if (fault.until() != null && fault.until() <= clock.getAsLong()) {
            // Its time is over
            stop(kind, targetId);
            return Optional.empty();
        }
        return Optional.of(fault);
    }

    /**
     * @return All faults that are on, the ones that end first at the top
     */
    public List<Fault> all() {
        final List<Fault> result = new ArrayList<>();
        for (final Fault fault : List.copyOf(faults.values())) {
            active(fault.kind(), fault.targetId()).ifPresent(result::add);
        }
        result.sort(Comparator.comparing((Fault fault) -> fault.until() == null ? Long.MAX_VALUE : fault.until()));
        return result;
    }

    /**
     * The first half of a fault, before the mock chooses its response: a delay or a silence is
     * waited here. What is left to do with the answer is returned.
     *
     * @throws UnknownFaultException When the header of the request cannot be read
     */
    public Finish before(final String kind, final String targetId, final Collection<HttpHeader> headers,
                         final HttpServletRequest request) {
        final Optional<Fault> asked = requested(kind, targetId, headers);
        final Optional<Fault> fault = asked.isPresent() ? asked : active(kind, targetId);
        if (fault.isEmpty()) {
            return Finish.NORMAL;
        }
        final String by = asked.isPresent() ? " (asked for with the header " + header + ")"
                : " (set by " + fault.get().username() + ")";
        switch (fault.get().type()) {
            case DELAY -> {
                final int millis = fault.get().millisMax() > fault.get().millisMin()
                        ? ThreadLocalRandom.current().nextInt(fault.get().millisMin(), fault.get().millisMax() + 1)
                        : fault.get().millisMin();
                played(request, "a delay of " + millis + " ms" + by);
                hold(millis);
                return Finish.NORMAL;
            }
            case NO_ANSWER -> {
                played(request, "no answer for " + fault.get().seconds() + " s, then the connection was closed" + by);
                hold(fault.get().seconds() * 1000L);
                return Finish.DROP;
            }
            case DROP -> {
                played(request, "the connection was closed without an answer" + by);
                return Finish.DROP;
            }
            case EMPTY -> {
                played(request, "an empty body" + by);
                return Finish.EMPTY;
            }
            case CUT -> {
                played(request, "the answer was cut in the middle" + by);
                return Finish.CUT;
            }
            default -> {
                // ERROR_SHARE is played when the response is chosen, see errorShare
                return Finish.NORMAL;
            }
        }
    }

    /**
     * The share of errors: for the given share of the calls the id of the mock response that
     * they get in place of the one that the strategy would choose.
     */
    public Optional<String> errorShare(final String kind, final String targetId, final HttpServletRequest request) {
        final Optional<Fault> fault = active(kind, targetId);
        if (fault.isEmpty() || fault.get().type() != Type.ERROR_SHARE
                || ThreadLocalRandom.current().nextInt(100) >= fault.get().percent()) {
            return Optional.empty();
        }
        played(request, "the share of errors of " + fault.get().percent() + " % (set by " + fault.get().username() + ")");
        return Optional.of(fault.get().mockResponseId());
    }

    /**
     * @return The fault that was played for this request, or null
     */
    public String played(final HttpServletRequest request) {
        final Object value = request.getAttribute(PLAYED);
        return value == null ? null : value.toString();
    }

    /**
     * Closes the connection of the request without an answer. On Tomcat the connection is cut at
     * once. Where that is not possible the answer is started with a length that never comes, so
     * that the client gets an answer that ends too early.
     */
    public void drop(final HttpServletRequest request) {
        if (closeNow(request)) {
            return;
        }
        final HttpServletResponse response = currentResponse();
        if (response == null) {
            return;
        }
        try {
            response.setStatus(200);
            response.setContentLength(1024);
            response.flushBuffer();
        } catch (Exception exception) {
            LOGGER.debug("The answer could not be started: {}", exception.toString());
        }
        closeNow(request);
    }

    /**
     * Sends half of the body under the length of the whole body and closes the connection.
     */
    public void cut(final HttpServletRequest request, final int status,
                    final Map<String, String> headers, final String contentType, final byte[] body) {
        final HttpServletResponse response = currentResponse();
        if (response == null) {
            return;
        }
        try {
            response.setStatus(status);
            headers.forEach(response::setHeader);
            if (contentType != null) {
                response.setContentType(contentType);
            }
            // At least one byte is promised and not sent
            response.setContentLength(Math.max(body.length, 2));
            response.getOutputStream().write(body, 0, body.length / 2);
            response.flushBuffer();
        } catch (Exception exception) {
            LOGGER.debug("The cut answer could not be written: {}", exception.toString());
        }
        closeNow(request);
    }

    /** The answer of the request that this thread serves */
    private static HttpServletResponse currentResponse() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getResponse() : null;
    }

    /**
     * Tomcat closes a connection at once when its request is told so. The classes of Tomcat are
     * not there at compile time and not at all on another server, so they are reached by name.
     */
    private static boolean closeNow(final HttpServletRequest request) {
        try {
            ServletRequest current = request;
            while (current instanceof ServletRequestWrapper wrapper) {
                current = wrapper.getRequest();
            }
            final Field field = current.getClass().getDeclaredField("request");
            field.setAccessible(true);
            final Object catalinaRequest = field.get(current);
            final Object coyoteRequest = catalinaRequest.getClass().getMethod("getCoyoteRequest").invoke(catalinaRequest);
            final ClassLoader loader = coyoteRequest.getClass().getClassLoader();
            final Class<?> actionCode = Class.forName("org.apache.coyote.ActionCode", true, loader);
            Object closeNow = null;
            for (final Object constant : actionCode.getEnumConstants()) {
                if ("CLOSE_NOW".equals(constant.toString())) {
                    closeNow = constant;
                }
            }
            // No more output from here on: what the server would still write is swallowed
            coyoteRequest.getClass().getMethod("action", actionCode, Object.class).invoke(coyoteRequest, closeNow, null);
            // And the socket itself is closed, or the server would still send the first line and
            // the headers of an answer before it closes
            final Object processor = field(coyoteRequest, "hook");
            final Object socket = processor == null ? null : field(processor, "socketWrapper");
            if (socket != null) {
                for (Class<?> type = socket.getClass(); type != null; type = type.getSuperclass()) {
                    try {
                        final java.lang.reflect.Method close = type.getDeclaredMethod("close");
                        close.setAccessible(true);
                        close.invoke(socket);
                        break;
                    } catch (NoSuchMethodException exception) {
                        // Declared further up
                    }
                }
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.debug("The connection could not be closed the way of Tomcat: {}", exception.toString());
            return false;
        }
    }

    /** The value of a field of the object, wherever in its classes the field is declared; null when there is none */
    private static Object field(final Object object, final String name) throws IllegalAccessException {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(object);
            } catch (NoSuchFieldException exception) {
                // Declared further up
            }
        }
        return null;
    }

    /** The fault that the request asks for with its header */
    private Optional<Fault> requested(final String kind, final String targetId, final Collection<HttpHeader> headers) {
        if (headers == null) {
            return Optional.empty();
        }
        final Optional<String> value = headers.stream()
                .filter(candidate -> header.equalsIgnoreCase(candidate.getName()))
                .map(HttpHeader::getValue)
                .filter(text -> text != null && !text.isBlank())
                .map(text -> text.trim().toLowerCase(Locale.ROOT))
                .findFirst();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        final String text = value.get();
        final String name = text.contains("=") ? text.substring(0, text.indexOf('=')).trim() : text;
        final String argument = text.contains("=") ? text.substring(text.indexOf('=') + 1).trim() : "";
        try {
            return Optional.of(switch (name) {
                case "delay" -> {
                    final String[] range = argument.split("-");
                    final int min = Integer.parseInt(range[0].trim());
                    final int max = range.length > 1 ? Integer.parseInt(range[1].trim()) : min;
                    if (min < 0 || max < min || max > MAX_SECONDS * 1000) {
                        throw new NumberFormatException();
                    }
                    yield fault(kind, targetId, Type.DELAY, min, max, null);
                }
                case "no-answer" -> {
                    final int seconds = argument.isEmpty() ? MAX_SECONDS : Integer.parseInt(argument);
                    if (seconds < 1 || seconds > MAX_SECONDS) {
                        throw new NumberFormatException();
                    }
                    yield fault(kind, targetId, Type.NO_ANSWER, null, null, seconds);
                }
                case "drop" -> fault(kind, targetId, Type.DROP, null, null, null);
                case "empty" -> fault(kind, targetId, Type.EMPTY, null, null, null);
                case "cut" -> fault(kind, targetId, Type.CUT, null, null, null);
                default -> throw new NumberFormatException();
            });
        } catch (NumberFormatException exception) {
            throw new UnknownFaultException("The header " + header + " is not understood. It can be: delay=500 or delay=200-800 (milliseconds, up to "
                    + MAX_SECONDS * 1000 + "), no-answer or no-answer=30 (seconds, up to " + MAX_SECONDS + "), drop, empty, cut");
        }
    }

    private static Fault fault(final String kind, final String targetId, final Type type, final Integer min, final Integer max,
                               final Integer seconds) {
        return new Fault(kind, null, targetId, type, min, max, seconds, null, null, null, "", 0, null);
    }

    /** Waits, unless too many calls wait already: the other mocks must keep their threads */
    private void hold(final long millis) {
        if (millis <= 0) {
            return;
        }
        if (waiting.incrementAndGet() > MAX_WAITING) {
            waiting.decrementAndGet();
            LOGGER.warn("More than {} calls wait for a simulated fault, this one is not held", MAX_WAITING);
            return;
        }
        try {
            sleeper.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            waiting.decrementAndGet();
        }
    }

    private static void played(final HttpServletRequest request, final String text) {
        request.setAttribute(PLAYED, text);
    }

    private static String key(final String kind, final String targetId) {
        return kind + ":" + targetId;
    }

    private static String clean(final String value) {
        if (value == null) {
            return "";
        }
        final String cleaned = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return cleaned.length() > 100 ? cleaned.substring(0, 100) : cleaned;
    }

    private void read() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            final List<Fault> stored = mapper.readValue(file.toFile(), new TypeReference<List<Fault>>() { });
            stored.forEach(fault -> faults.put(key(fault.kind(), fault.targetId()), fault));
        } catch (Exception exception) {
            // Without the file no fault is on: the safe side
            LOGGER.warn("Unable to read the faults from {}, no fault is on: {}", file, exception.toString());
        }
    }

    private void write() {
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            final Path temporary = file.resolveSibling(FILE + ".tmp");
            mapper.writeValue(temporary.toFile(), List.copyOf(faults.values()));
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception exception) {
            LOGGER.warn("Unable to write the faults to {}: {}", file, exception.toString());
        }
    }

}
