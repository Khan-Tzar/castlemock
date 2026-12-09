/*
 * Copyright 2020 Karl Dahlgren
 *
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
package com.castlemock.web.mock.mq.engine;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.template.TemplateRequest;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.core.utility.JsonPathUtility;
import com.castlemock.model.core.utility.XPathUtility;
import com.castlemock.model.core.utility.parser.ExternalInputBuilder;
import com.castlemock.model.core.utility.parser.TextParser;
import com.castlemock.model.core.utility.parser.expression.argument.ExpressionArgument;
import com.castlemock.model.mock.mq.domain.MqBrokerType;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.model.mock.mq.domain.MqMetadataQuery;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqRequest;
import com.castlemock.model.mock.mq.domain.MqResponse;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.event.input.CreateMqEventInput;
import com.castlemock.service.mock.mq.project.input.UpdateCurrentMqMockResponseSequenceIndexInput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import com.castlemock.web.core.event.EventSecrets;
import com.castlemock.web.core.template.MockTemplates;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Keeps the message queue projects connected to their brokers: every channel that is switched on
 * and has a destination to read is read, a message that arrives is answered with one of the mock
 * responses of the channel, and the mock responses that are sent on a schedule are sent.
 * <p>
 * Nothing is done for a project until it has a broker. What the pages change is seen at the next
 * look, a few seconds later: a channel is read again from the start of its settings, a project
 * whose broker changed is connected again. A broker that cannot be reached is tried again later,
 * and the reason is kept for the page of the project. The password of a broker is read from
 * {@link MqSecrets} for the connection and goes nowhere else: not to the log, not to a reason.
 * @since 2.2
 */
@Component
public class MqEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger(MqEngine.class);
    private static final Random RANDOM = new Random();
    private static final Comparator<MqMockResponse> BY_NAME = Comparator.comparing(MqMockResponse::getName);
    private static final long RETRY_MILLIS = 30_000L;
    private static final int LOOK_EVERY_SECONDS = 5;

    /** What the page of a project shows of its connection */
    public record Status(String state, String message, List<String> reading) {
    }

    /** A project and its broker, while they are connected or while the connection is tried */
    private static final class Link {
        private String fingerprint;
        private volatile MqBroker broker;
        private volatile String failure;
        private long retryAt;
        /** The channels that are read: the id, what is read, what stops it */
        private final Map<String, String> readingWhat = new ConcurrentHashMap<>();
        private final Map<String, MqBroker.Reading> reading = new ConcurrentHashMap<>();
    }

    private final Map<String, Link> links = new ConcurrentHashMap<>();
    /** When a mock response was last sent by its schedule, by its id */
    private final Map<String, Long> lastSent = new ConcurrentHashMap<>();
    private ScheduledExecutorService scheduler;
    private long ticks;

    @Autowired
    private ServiceProcessor serviceProcessor;
    @Autowired
    private MqProjectRepository projectRepository;
    @Autowired
    private MqChannelRepository channelRepository;
    @Autowired
    private MqMockResponseRepository mockResponseRepository;
    @Autowired
    private MqSecrets secrets;
    @Autowired
    private EventSecrets eventSecrets;

    /** Set to false and no broker is ever contacted (CASTLEMOCK_MQ_ENABLED) */
    @Value("${castlemock.mq.enabled:true}")
    private boolean enabled;

    @PostConstruct
    public void start() {
        // The Kafka client writes its whole configuration at every connection: only what goes wrong is kept
        try {
            LoggingSystem.get(MqEngine.class.getClassLoader()).setLogLevel("org.apache.kafka", LogLevel.WARN);
        } catch (RuntimeException exception) {
            // Without a logging system of Spring the levels stay as they are
        }
        if (!this.enabled) {
            LOGGER.info("The message queue mocks are switched off");
            return;
        }
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "castlemock-mq");
            thread.setDaemon(true);
            return thread;
        });
        this.scheduler.scheduleWithFixedDelay(this::tick, 3, 1, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stop() {
        if (this.scheduler != null) {
            this.scheduler.shutdownNow();
        }
        synchronized (this) {
            this.links.values().forEach(MqEngine::close);
            this.links.clear();
        }
    }

    /** The pages changed something: look now and not at the next turn */
    public void look() {
        if (this.scheduler != null) {
            this.scheduler.execute(this::lookSafely);
        }
    }

    public Status status(final String projectId) {
        final Optional<MqProject> project = this.projectRepository.findOne(projectId);
        if (project.isEmpty() || !hasBroker(project.get())) {
            return new Status("NOT_SET", "The project has no broker yet", List.of());
        }
        if (!this.enabled) {
            return new Status("OFF", "The message queue mocks are switched off on this server", List.of());
        }
        final Link link = this.links.get(projectId);
        if (link == null) {
            return new Status("CONNECTING", "The broker is being connected", List.of());
        }
        // Not behind the lock: a connection that is being tried must not make the page wait
        if (link.broker == null) {
            return new Status(link.failure == null ? "CONNECTING" : "FAILED",
                    link.failure == null ? "The broker is being connected" : link.failure, List.of());
        }
        return new Status("CONNECTED", null, List.copyOf(link.reading.keySet()));
    }

    private void tick() {
        try {
            if (this.ticks++ % LOOK_EVERY_SECONDS == 0) {
                lookSafely();
            }
            sendScheduled();
        } catch (RuntimeException exception) {
            LOGGER.warn("The message queue mocks could not be looked after: {}", safe(exception.getMessage()));
        }
    }

    private void lookSafely() {
        try {
            reconcile();
        } catch (RuntimeException exception) {
            LOGGER.warn("The message queue mocks could not be looked after: {}", safe(exception.getMessage()));
        }
    }

    private static boolean hasBroker(final MqProject project) {
        return project.getBrokerType().isPresent() && project.getBrokerUrl().isPresent();
    }

    /** Brings the connections and the readings to what the projects and their channels say */
    synchronized void reconcile() {
        final Map<String, MqProject> wanted = new LinkedHashMap<>();
        this.projectRepository.findAll().stream().filter(MqEngine::hasBroker).forEach(project -> wanted.put(project.getId(), project));
        // Projects that are gone or have no broker any more
        for (final String projectId : new ArrayList<>(this.links.keySet())) {
            if (!wanted.containsKey(projectId)) {
                close(this.links.remove(projectId));
            }
        }
        for (final MqProject project : wanted.values()) {
            final String password = this.secrets.read(project.getId()).orElse(null);
            final String fingerprint = project.getBrokerType().get() + "\n" + project.getBrokerUrl().get() + "\n"
                    + project.getBrokerUser().orElse("") + "\n" + Objects.hashCode(password);
            Link link = this.links.get(project.getId());
            if (link != null && (!fingerprint.equals(link.fingerprint) || (link.broker != null && link.broker.failure() != null))) {
                if (link.broker != null && link.broker.failure() != null && fingerprint.equals(link.fingerprint)) {
                    LOGGER.warn("The connection of the message queue project {} to its broker was lost: {}",
                            project.getName(), safe(link.broker.failure()));
                }
                close(link);
                this.links.remove(project.getId());
                link = null;
            }
            if (link == null) {
                link = new Link();
                link.fingerprint = fingerprint;
                this.links.put(project.getId(), link);
            }
            if (link.broker == null) {
                if (System.currentTimeMillis() < link.retryAt) {
                    continue;
                }
                try {
                    link.broker = connect(project, password);
                    link.failure = null;
                    LOGGER.info("The message queue project {} is connected to its broker", project.getName());
                } catch (Exception | LinkageError exception) {
                    link.failure = safe(reason(exception));
                    link.retryAt = System.currentTimeMillis() + RETRY_MILLIS;
                    LOGGER.warn("The message queue project {} cannot be connected to its broker: {}", project.getName(), link.failure);
                    continue;
                }
            }
            readChannels(project, link);
        }
    }

    private void readChannels(final MqProject project, final Link link) {
        final Map<String, MqChannel> wanted = new HashMap<>();
        for (final MqChannel channel : this.channelRepository.findWithProjectId(project.getId())) {
            if (channel.getStatus() != MqChannelStatus.DISABLED && channel.getRequestDestination().isPresent()) {
                wanted.put(channel.getId(), channel);
            }
        }
        for (final String channelId : new ArrayList<>(link.reading.keySet())) {
            final MqChannel channel = wanted.get(channelId);
            if (channel == null || !what(channel).equals(link.readingWhat.get(channelId))) {
                link.reading.remove(channelId).stop();
                link.readingWhat.remove(channelId);
            }
        }
        for (final MqChannel channel : wanted.values()) {
            if (link.reading.containsKey(channel.getId())) {
                continue;
            }
            final String projectId = project.getId();
            final String channelId = channel.getId();
            final String destination = channel.getRequestDestination().get();
            try {
                final MqBroker broker = link.broker;
                link.reading.put(channelId, broker.read(destination, channel.getTopic().orElse(false),
                        message -> received(projectId, channelId, destination, broker, message),
                        reason -> {
                            LOGGER.warn("The channel {} stopped reading {}: {}", channel.getName(), destination, safe(reason));
                            forget(projectId, channelId);
                        }));
                link.readingWhat.put(channelId, what(channel));
                LOGGER.info("The channel {} of the message queue project {} reads {}", channel.getName(), project.getName(), destination);
            } catch (Exception exception) {
                LOGGER.warn("The channel {} cannot read {}: {}", channel.getName(), destination, safe(reason(exception)));
            }
        }
    }

    /** A reading that ended by itself is started again at the next look */
    private synchronized void forget(final String projectId, final String channelId) {
        final Link link = this.links.get(projectId);
        if (link != null) {
            link.reading.remove(channelId);
            link.readingWhat.remove(channelId);
        }
    }

    private static String what(final MqChannel channel) {
        return channel.getRequestDestination().orElse("") + "\n" + channel.getTopic().orElse(false);
    }

    MqBroker connect(final MqProject project, final String password) throws Exception {
        final String url = project.getBrokerUrl().get();
        final String user = project.getBrokerUser().orElse(null);
        if (project.getBrokerType().get() == MqBrokerType.KAFKA) {
            return new KafkaBroker(url, user, password, "castlemock-" + project.getId());
        }
        return new JmsBroker(project.getBrokerType().get(), url, user, password);
    }

    private static void close(final Link link) {
        if (link == null) {
            return;
        }
        link.reading.values().forEach(reading -> {
            try {
                reading.stop();
            } catch (RuntimeException exception) {
                // The reading is over either way
            }
        });
        link.reading.clear();
        link.readingWhat.clear();
        if (link.broker != null) {
            link.broker.close();
            link.broker = null;
        }
    }

    // ---- a message arrived ----

    private void received(final String projectId, final String channelId, final String destination,
                          final MqBroker broker, final MqMessage message) {
        final Date startDate = new Date();
        final Optional<MqChannel> found = channel(channelId);
        if (found.isEmpty() || found.get().getStatus() == MqChannelStatus.DISABLED) {
            return;
        }
        final MqChannel channel = found.get();
        MqResponse response = null;
        try {
            final MqMockResponse mockResponse;
            final String body;
            if (channel.getStatus() == MqChannelStatus.ECHO) {
                mockResponse = null;
                body = message.body();
            } else {
                mockResponse = chosen(projectId, channel, message).orElse(null);
                if (mockResponse == null) {
                    LOGGER.warn("No enabled mock response for the channel {}: the message is read and not answered", channel.getName());
                    return;
                }
                body = filled(mockResponse, message, destination).apply(mockResponse.getBody());
            }
            final String replyTo = message.replyTo() != null ? message.replyTo() : channel.getReplyDestination().orElse(null);
            if (replyTo == null) {
                // A channel without a destination for answers only reads
                return;
            }
            delay(channel);
            final List<HttpHeader> headers = mockResponse == null ? List.of() : mockResponse.getHttpHeaders();
            final String key = mockResponse == null ? message.key() : mockResponse.getMessageKey().orElse(message.key());
            broker.send(replyTo, channel.getTopic().orElse(false), MqMessage.of(body, headers, key, message.correlationId()),
                    message.replyHandle());
            response = MqResponse.builder()
                    .body(body)
                    .mockResponseName(mockResponse == null ? null : mockResponse.getName())
                    .destination(replyTo)
                    .httpHeaders(this.eventSecrets.hide(headers))
                    .build();
        } catch (Exception exception) {
            LOGGER.warn("The channel {} could not answer a message: {}", channel.getName(), safe(reason(exception)));
        } finally {
            event(projectId, channel, startDate, MqRequest.builder()
                    .body(message.body())
                    .uri(destination)
                    .channelName(channel.getName())
                    .httpHeaders(this.eventSecrets.hide(new HashSet<>(message.headers())))
                    .build(), response);
        }
    }

    private Optional<MqChannel> channel(final String channelId) {
        return this.channelRepository.findOne(channelId)
                .map(channel -> channel.toBuilder()
                        .mockResponses(this.mockResponseRepository.findWithChannelId(channelId))
                        .build());
    }

    private Optional<MqMockResponse> chosen(final String projectId, final MqChannel channel, final MqMessage message) {
        final List<MqMockResponse> enabled = new ArrayList<>(channel.getMockResponses().stream()
                .filter(candidate -> MqMockResponseStatus.ENABLED.equals(candidate.getStatus()))
                .toList());
        enabled.sort(BY_NAME);
        if (enabled.isEmpty()) {
            return Optional.empty();
        }
        final MqResponseStrategy strategy = channel.getResponseStrategy();
        if (strategy == MqResponseStrategy.SEQUENCE) {
            int index = channel.getCurrentResponseSequenceIndex();
            if (index >= enabled.size()) {
                index = 0;
            }
            this.serviceProcessor.processAsync(UpdateCurrentMqMockResponseSequenceIndexInput.builder()
                    .projectId(projectId)
                    .channelId(channel.getId())
                    .currentResponseSequenceIndex(index + 1)
                    .build());
            return Optional.of(enabled.get(index));
        }
        if (strategy == MqResponseStrategy.RANDOM) {
            return Optional.of(enabled.get(RANDOM.nextInt(enabled.size())));
        }
        // The first response that the message fits, or the default response of the channel
        return enabled.stream()
                .filter(candidate -> fits(strategy, candidate, message))
                .findFirst()
                .or(() -> channel.getDefaultMockResponseId()
                        .filter(id -> !id.isEmpty())
                        .flatMap(id -> enabled.stream().filter(candidate -> candidate.getId().equals(id)).findFirst()));
    }

    private static boolean fits(final MqResponseStrategy strategy, final MqMockResponse candidate, final MqMessage message) {
        if (strategy == MqResponseStrategy.HEADER_MATCH) {
            return matches(candidate.getMetadataQueries(), message.headers());
        }
        // A message that is not XML fits no XPath, one that is not JSON no JSON path: it is not even tried
        final String body = message.body() == null ? "" : message.body().strip();
        final boolean xpath = strategy == MqResponseStrategy.XPATH;
        if (xpath ? !body.startsWith("<") : !(body.startsWith("{") || body.startsWith("["))) {
            return false;
        }
        return candidate.getJsonPathExpressions().stream().anyMatch(expression -> {
            try {
                return xpath
                        ? XPathUtility.isValidXPathExpr(message.body(), expression.getExpression())
                        : JsonPathUtility.isValidJsonPathExpr(message.body(), expression.getExpression());
            } catch (RuntimeException exception) {
                // A message that is not XML or JSON fits no expression
                return false;
            }
        });
    }

    /** One header of the message that one of the queries describes is enough */
    static boolean matches(final List<MqMetadataQuery> queries, final List<HttpHeader> headers) {
        return headers.stream()
                .anyMatch(entry -> queries.stream()
                        .filter(query -> query.getHeader().equalsIgnoreCase(entry.getName()))
                        .anyMatch(query -> matches(query, entry.getValue())));
    }

    private static boolean matches(final MqMetadataQuery query, final String value) {
        if (query.getMatchAny()) {
            return true;
        }
        if (query.getMatchRegex()) {
            try {
                return Pattern.compile(query.getQuery(), query.getMatchCase() ? 0 : Pattern.CASE_INSENSITIVE)
                        .matcher(value)
                        .matches();
            } catch (PatternSyntaxException exception) {
                return false;
            }
        }
        return query.getMatchCase() ? value.equals(query.getQuery()) : value.equalsIgnoreCase(query.getQuery());
    }

    /**
     * What fills the body of a mock response in: its advanced template, its expressions, or nothing.
     * A message that is sent without a request is filled in from an empty request.
     */
    private static UnaryOperator<String> filled(final MqMockResponse mockResponse, final MqMessage message, final String destination) {
        final boolean expressions = mockResponse.getUsingExpressions().orElse(false);
        final String requestBody = message == null ? "" : message.body();
        final Map<String, ExpressionArgument<?>> externalInput = !expressions ? null : new ExternalInputBuilder()
                .requestUrl(destination)
                .requestBody(requestBody)
                .build();
        if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
            final TemplateRequest templateRequest = MockTemplates.request(requestBody, null, null,
                    message == null ? List.of() : message.headers(), destination);
            return text -> MockTemplates.answer(mockResponse.getName(), text, templateRequest,
                    expressions ? outside -> new TextParser().parse(outside, externalInput).orElse("") : null);
        }
        if (expressions) {
            return text -> new TextParser().parse(text, externalInput).orElse("");
        }
        return UnaryOperator.identity();
    }

    private static void delay(final MqChannel channel) {
        if (channel.getSimulateNetworkDelay().orElse(false) && channel.getNetworkDelay().orElse(0L) > 0) {
            try {
                Thread.sleep(channel.getNetworkDelay().get());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    // ---- a message is sent without a request ----

    /**
     * Sends a mock response now, to the destination its channel sends to.
     *
     * @throws IllegalArgumentException with the reason when it cannot be sent
     */
    public MqEvent publish(final String projectId, final String channelId, final String mockResponseId) {
        final MqChannel channel = channel(channelId)
                .filter(found -> found.getProjectId().equals(projectId))
                .orElseThrow(() -> new IllegalArgumentException("Unable to find the channel"));
        final MqMockResponse mockResponse = channel.getMockResponses().stream()
                .filter(candidate -> candidate.getId().equals(mockResponseId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unable to find the mock response"));
        final String destination = channel.getReplyDestination()
                .orElseThrow(() -> new IllegalArgumentException("The channel has no destination to send to"));
        final Status status = status(projectId);
        final Link link = this.links.get(projectId);
        final MqBroker broker = link == null ? null : link.broker;
        if (broker == null) {
            look();
            throw new IllegalArgumentException("CONNECTING".equals(status.state())
                    ? "The broker is being connected, try again in a few seconds"
                    : "FAILED".equals(status.state()) ? "The broker is not connected: " + status.message() : status.message());
        }
        final Date startDate = new Date();
        final String body;
        try {
            body = filled(mockResponse, null, destination).apply(mockResponse.getBody());
            broker.send(destination, channel.getTopic().orElse(false),
                    MqMessage.of(body, mockResponse.getHttpHeaders(), mockResponse.getMessageKey().orElse(null), null), null);
        } catch (Exception exception) {
            throw new IllegalArgumentException("The message could not be sent: " + safe(reason(exception)));
        }
        return event(projectId, channel, startDate, MqRequest.builder()
                .body("")
                .uri("")
                .channelName(channel.getName())
                .build(), MqResponse.builder()
                .body(body)
                .mockResponseName(mockResponse.getName())
                .destination(destination)
                .httpHeaders(this.eventSecrets.hide(mockResponse.getHttpHeaders()))
                .build());
    }

    /** The enabled mock responses with an interval, of the channels that are switched on, are sent when their time has come */
    void sendScheduled() {
        final long now = System.currentTimeMillis();
        final List<String[]> due = new ArrayList<>();
        final HashSet<String> scheduled = new HashSet<>();
        synchronized (this) {
            for (final Map.Entry<String, Link> entry : this.links.entrySet()) {
                if (entry.getValue().broker == null) {
                    continue;
                }
                for (final MqChannel channel : this.channelRepository.findWithProjectId(entry.getKey())) {
                    if (channel.getStatus() != MqChannelStatus.MOCKED || channel.getReplyDestination().isEmpty()) {
                        continue;
                    }
                    for (final MqMockResponse mockResponse : this.mockResponseRepository.findWithChannelId(channel.getId())) {
                        final int seconds = Optional.ofNullable(mockResponse.getPublishInterval()).orElse(0);
                        if (seconds <= 0 || !MqMockResponseStatus.ENABLED.equals(mockResponse.getStatus())) {
                            continue;
                        }
                        scheduled.add(mockResponse.getId());
                        // The first message goes out one interval after the schedule is seen
                        final Long last = this.lastSent.putIfAbsent(mockResponse.getId(), now);
                        if (last != null && now - last >= seconds * 1000L) {
                            this.lastSent.put(mockResponse.getId(), now);
                            due.add(new String[]{entry.getKey(), channel.getId(), mockResponse.getId(), mockResponse.getName()});
                        }
                    }
                }
            }
            this.lastSent.keySet().retainAll(scheduled);
        }
        for (final String[] one : due) {
            try {
                publish(one[0], one[1], one[2]);
            } catch (RuntimeException exception) {
                LOGGER.warn("The mock response {} could not be sent on its schedule: {}", one[3], safe(exception.getMessage()));
            }
        }
    }

    private MqEvent event(final String projectId, final MqChannel channel, final Date startDate,
                          final MqRequest request, final MqResponse response) {
        final MqEvent event = MqEvent.builder()
                .id(IdUtility.generateId())
                .startDate(startDate)
                .endDate(new Date())
                .resourceName(channel.getName())
                .request(request)
                .response(response)
                .projectId(projectId)
                .channelId(channel.getId())
                .build();
        this.serviceProcessor.processAsync(CreateMqEventInput.builder()
                .mqEvent(event)
                .build());
        return event;
    }

    /** What went wrong, with the first cause that says more: a client often only says that it could not start */
    private static String reason(final Throwable exception) {
        final StringBuilder reason = new StringBuilder();
        Throwable cause = exception;
        for (int depth = 0; cause != null && depth < 6; depth++) {
            final String message = cause.getMessage();
            if (message != null && !message.isBlank() && reason.indexOf(message) < 0) {
                reason.append(reason.isEmpty() ? "" : ": ").append(message);
            }
            cause = cause.getCause() == cause ? null : cause.getCause();
        }
        return reason.isEmpty() ? exception.getClass().getSimpleName() : reason.toString();
    }

    /** A reason is shown and logged without what looks like a password in it */
    static String safe(final String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("(?i)(password\\s*=\\s*)(\"[^\"]*\"|[^\\s;&,]+)", "$1***")
                .replaceAll("://[^/@\\s:]+:[^/@\\s]+@", "://***@");
    }
}
