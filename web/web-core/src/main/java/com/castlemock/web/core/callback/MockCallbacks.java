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

package com.castlemock.web.core.callback;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.http.HttpHeader;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * The callbacks of a mock response: the calls that a mock makes by itself after its answer, to
 * play the second step of a service that answers "accepted" at once and sends the result later.
 * <p>
 * A callback is sent in the background and never delays the answer. It goes only to a host of
 * the list of allowed hosts; the list is empty until somebody sets it, so that a mock cannot
 * be used to call anything on the network. A mock response without callbacks, which is every
 * one until a user adds one, is answered exactly as before.
 */
@Component
public final class MockCallbacks {

    /** So many callbacks wait to be sent at the same time at most; the next ones are not sent */
    public static final int MAX_WAITING = 1000;
    /** How long the other side has to take the connection and to answer */
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(30);

    private static final String PLANNED = MockCallbacks.class.getName() + ".planned";
    private static final long EVENT_RETRY_MILLIS = 2000;
    private static final Logger LOGGER = LoggerFactory.getLogger(MockCallbacks.class);

    /** A callback of one request with its texts filled in, or the reason why it is not sent */
    private record Planned(String method, String url, List<HttpHeader> headers, String body, int delay, String refused) {
    }

    /** The callbacks of one request and their results, one line each */
    private static final class Run {
        private final String responseName;
        private final List<Planned> planned = new ArrayList<>();
        private String[] lines;

        private Run(final String responseName) {
            this.responseName = responseName;
        }

        private synchronized String text() {
            return String.join("\n", lines);
        }

        private synchronized void line(final int index, final String line) {
            lines[index] = line;
        }
    }

    private final List<String> hosts;
    private final AtomicInteger waiting = new AtomicInteger();
    private ScheduledExecutorService scheduler;
    private HttpClient client;

    /** No host is allowed: no callback is sent */
    public MockCallbacks() {
        this("");
    }

    /**
     * @param hosts the hosts that callbacks may call, with commas between them: a name or an
     *              address, with a port (host:8080) to allow that port only, a name that starts
     *              with *. for a domain with everything under it, or * alone for every host
     */
    @Autowired
    public MockCallbacks(@Value("${castlemock.callback.hosts:}") final String hosts) {
        final List<String> allowed = new ArrayList<>();
        for (String host : (hosts == null ? "" : hosts).split("[,;\\s]+")) {
            if (!host.isBlank()) {
                allowed.add(host.trim().toLowerCase(Locale.ROOT));
            }
        }
        this.hosts = List.copyOf(allowed);
    }

    /** The hosts that callbacks may call, as they are set */
    public List<String> getHosts() {
        return hosts;
    }

    /**
     * Keeps the callbacks of the mock response that answers this request, with their texts
     * filled in from the request.
     *
     * @param responseName the name of the mock response, for the log
     * @param text         what fills a text in: the expressions or the advanced template of the mock response, or nothing
     */
    public static void plan(final HttpServletRequest request, final String responseName,
                            final List<MockCallback> callbacks, final UnaryOperator<String> text) {
        if (request == null || callbacks == null || callbacks.isEmpty()) {
            return;
        }
        final Run run = new Run(responseName);
        for (MockCallback callback : callbacks) {
            final int delay = callback.delay() == null ? 0 : Math.max(0, Math.min(callback.delay(), MockCallback.MAX_DELAY));
            try {
                final List<HttpHeader> headers = new ArrayList<>();
                for (HttpHeader header : callback.headers()) {
                    headers.add(HttpHeader.builder()
                            .name(header.getName())
                            .value(filled(header.getValue(), text))
                            .build());
                }
                run.planned.add(new Planned(callback.method(), filled(callback.url(), text).trim(), headers,
                        filled(callback.body(), text), delay, null));
            } catch (RuntimeException exception) {
                // An expression or a template of the callback cannot be filled in from this request
                run.planned.add(new Planned(callback.method(), callback.url(), List.of(), null, delay,
                        "not sent: " + exception.getMessage()));
            }
        }
        request.setAttribute(PLANNED, run);
    }

    private static String filled(final String value, final UnaryOperator<String> text) {
        return value == null || text == null ? value : text.apply(value);
    }

    /**
     * The callbacks of this request for its event: one per line, with "waiting" or the reason
     * why it is not sent. Null when the request has no callbacks.
     */
    public String begin(final HttpServletRequest request) {
        final Run run = run(request);
        if (run == null) {
            return null;
        }
        synchronized (run) {
            if (run.lines == null) {
                run.lines = new String[run.planned.size()];
                for (int index = 0; index < run.lines.length; index++) {
                    Planned planned = run.planned.get(index);
                    if (planned.refused() == null) {
                        final String refused = refused(planned.url());
                        if (refused != null) {
                            planned = new Planned(planned.method(), planned.url(), planned.headers(), planned.body(),
                                    planned.delay(), "not sent: " + refused);
                            run.planned.set(index, planned);
                        }
                    }
                    run.lines[index] = planned.method() + " " + shown(planned.url()) + ": "
                            + (planned.refused() != null ? planned.refused()
                            : "waiting, it is sent " + planned.delay() + " ms after the answer");
                }
            }
        }
        return run.text();
    }

    /**
     * Sends the callbacks of this request in the background.
     *
     * @param kind      REST or SOAP, for the log
     * @param projectId the project of the mock, for the log
     * @param event     writes the results into the event of the request; false when the event is not there yet
     */
    public void send(final HttpServletRequest request, final String kind, final String projectId,
                     final Predicate<String> event) {
        final Run run = run(request);
        if (run == null) {
            return;
        }
        begin(request);
        request.removeAttribute(PLANNED);
        final String where = "of the mock response " + run.responseName + " (" + kind + " project " + projectId + ")";
        for (int index = 0; index < run.planned.size(); index++) {
            final Planned planned = run.planned.get(index);
            final String call = planned.method() + " " + shown(planned.url());
            if (planned.refused() != null) {
                LOGGER.warn("Callback {}: {}: {}", where, call, planned.refused());
                continue;
            }
            final int position = index;
            if (waiting.incrementAndGet() > MAX_WAITING) {
                waiting.decrementAndGet();
                finish(run, position, call, "not sent: " + MAX_WAITING + " callbacks are already waiting", false, where, event);
                continue;
            }
            try {
                scheduler().schedule(() -> call(run, position, planned, call, where, event), planned.delay(), TimeUnit.MILLISECONDS);
            } catch (RuntimeException exception) {
                // The server is stopping
                waiting.decrementAndGet();
                finish(run, position, call, "not sent: " + exception, false, where, event);
            }
        }
    }

    private void call(final Run run, final int index, final Planned planned, final String call, final String where,
                      final Predicate<String> event) {
        final long started = System.nanoTime();
        try {
            final HttpRequest.Builder builder = HttpRequest.newBuilder(new URI(planned.url())).timeout(ANSWER_TIMEOUT);
            for (HttpHeader header : planned.headers()) {
                try {
                    builder.header(header.getName(), header.getValue());
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException("the header " + header.getName() + " cannot be set by a callback");
                }
            }
            final boolean withBody = !"GET".equals(planned.method()) && planned.body() != null && !planned.body().isEmpty();
            builder.method(planned.method(), withBody ? HttpRequest.BodyPublishers.ofString(planned.body())
                    : HttpRequest.BodyPublishers.noBody());
            client().sendAsync(builder.build(), HttpResponse.BodyHandlers.discarding())
                    .whenComplete((response, problem) -> {
                        waiting.decrementAndGet();
                        final long millis = (System.nanoTime() - started) / 1_000_000;
                        final boolean sent = problem == null;
                        final String result = sent ? "status " + response.statusCode() + " in " + millis + " ms"
                                : "failed after " + millis + " ms: " + reason(problem);
                        // The answer comes on a thread of the HTTP client, which does not see the classes
                        // of the application; the event is written from the thread of the callbacks
                        try {
                            scheduler().execute(() -> finish(run, index, call, result, sent, where, event));
                        } catch (RuntimeException stopping) {
                            finish(run, index, call, result, sent, where, null);
                        }
                    });
        } catch (Exception exception) {
            waiting.decrementAndGet();
            finish(run, index, call, "not sent: " + reason(exception), false, where, event);
        }
    }

    private void finish(final Run run, final int index, final String call, final String result, final boolean sent,
                        final String where, final Predicate<String> event) {
        if (sent) {
            LOGGER.info("Callback {}: {}: {}", where, call, result);
        } else {
            LOGGER.warn("Callback {}: {}: {}", where, call, result);
        }
        run.line(index, call + ": " + result);
        try {
            if (event != null && !event.test(run.text())) {
                // The event of the request is saved in the background too, and may come a moment later
                scheduler().schedule(() -> {
                    try {
                        event.test(run.text());
                    } catch (RuntimeException exception) {
                        LOGGER.warn("The result of a callback {} could not be written into the event: {}", where, exception.toString());
                    }
                }, EVENT_RETRY_MILLIS, TimeUnit.MILLISECONDS);
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("The result of a callback {} could not be written into the event: {}", where, exception.toString());
        }
    }

    /** Why this URL is not called, or null when it is: it has to be a http(s) URL to an allowed host */
    String refused(final String url) {
        final String problem = MockCallback.problem(url);
        if (problem != null) {
            return problem;
        }
        final URI uri = URI.create(url);
        final String host = uri.getHost().toLowerCase(Locale.ROOT);
        final int port = uri.getPort() >= 0 ? uri.getPort() : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
        for (String allowed : hosts) {
            if (allowed.equals("*") || allowed.equals(host) || allowed.equals(host + ":" + port)
                    || allowed.equals("[" + host + "]") || allowed.equals("[" + host + "]:" + port)
                    || (allowed.startsWith("*.") && host.endsWith(allowed.substring(1)))) {
                return null;
            }
        }
        return hosts.isEmpty()
                ? "no host is allowed for callbacks (the setting CASTLEMOCK_CALLBACK_HOSTS is empty)"
                : "the host " + host + " is not in the list of the hosts that callbacks may call (CASTLEMOCK_CALLBACK_HOSTS)";
    }

    /** The URL as the event and the log show it: without a user and password, and without the values of its query */
    static String shown(final String url) {
        if (url == null) {
            return "";
        }
        String shown = url.replaceFirst("^([A-Za-z][A-Za-z0-9+.-]*://)[^/?#@]*@", "$1");
        final int query = shown.indexOf('?');
        if (query >= 0) {
            shown = shown.substring(0, query) + "?...";
        }
        return shown.length() > 300 ? shown.substring(0, 300) + "..." : shown;
    }

    private static String reason(final Throwable problem) {
        Throwable cause = problem;
        while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        final String message = cause.getMessage();
        final String name = cause.getClass().getSimpleName();
        return message == null || message.isBlank() ? name : cause instanceof IllegalArgumentException ? message : name + ": " + message;
    }

    private static Run run(final HttpServletRequest request) {
        return request != null && request.getAttribute(PLANNED) instanceof Run run ? run : null;
    }

    private synchronized ScheduledExecutorService scheduler() {
        if (scheduler == null) {
            scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
                final Thread thread = new Thread(task, "mock-callbacks");
                thread.setDaemon(true);
                thread.setContextClassLoader(MockCallbacks.class.getClassLoader());
                return thread;
            });
        }
        return scheduler;
    }

    private synchronized HttpClient client() {
        if (client == null) {
            // A redirect is not followed: it could lead to a host that is not allowed
            client = HttpClient.newBuilder()
                    .connectTimeout(CONNECT_TIMEOUT)
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();
        }
        return client;
    }

    /** The callbacks that still wait are not sent when the server stops */
    @PreDestroy
    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
        if (client != null) {
            client.shutdownNow();
            client = null;
        }
    }
}
