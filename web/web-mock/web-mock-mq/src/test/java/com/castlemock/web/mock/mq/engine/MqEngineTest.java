/*
 * Copyright 2015 Karl Dahlgren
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
import com.castlemock.model.mock.mq.domain.MqBrokerType;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.model.mock.mq.domain.MqJsonPathExpression;
import com.castlemock.model.mock.mq.domain.MqMetadataQuery;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.event.input.CreateMqEventInput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import com.castlemock.web.core.event.EventSecrets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MqEngineTest {

    /** A broker in memory: what is read is given by the test, what is sent is kept */
    private static final class FakeBroker implements MqBroker {
        private final Map<String, Consumer<MqMessage>> readers = new HashMap<>();
        private final List<String[]> sent = new ArrayList<>();
        private final List<MqMessage> sentMessages = new ArrayList<>();
        private boolean closed;

        @Override
        public Reading read(final String destination, final boolean topic, final Consumer<MqMessage> handler, final Consumer<String> broken) {
            readers.put(destination, handler);
            return () -> readers.remove(destination);
        }

        @Override
        public void send(final String destination, final boolean topic, final MqMessage message, final Object replyHandle) {
            sent.add(new String[]{replyHandle instanceof String given ? given : destination, message.body()});
            sentMessages.add(message);
        }

        @Override
        public String failure() {
            return null;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private MqProjectRepository projectRepository;
    private MqChannelRepository channelRepository;
    private MqMockResponseRepository mockResponseRepository;
    private MqSecrets secrets;
    private ServiceProcessor serviceProcessor;
    private FakeBroker broker;
    private String connectFailure;
    private int connections;
    private String usedPassword;
    private MqEngine engine;

    private MqProject project;
    private MqChannel channel;

    @BeforeEach
    void setup() {
        projectRepository = Mockito.mock(MqProjectRepository.class);
        channelRepository = Mockito.mock(MqChannelRepository.class);
        mockResponseRepository = Mockito.mock(MqMockResponseRepository.class);
        secrets = Mockito.mock(MqSecrets.class);
        serviceProcessor = Mockito.mock(ServiceProcessor.class);
        broker = new FakeBroker();
        engine = new MqEngine() {
            @Override
            MqBroker connect(final MqProject connected, final String password) throws Exception {
                connections++;
                usedPassword = password;
                if (connectFailure != null) {
                    throw new IllegalStateException(connectFailure);
                }
                return broker;
            }
        };
        ReflectionTestUtils.setField(engine, "projectRepository", projectRepository);
        ReflectionTestUtils.setField(engine, "channelRepository", channelRepository);
        ReflectionTestUtils.setField(engine, "mockResponseRepository", mockResponseRepository);
        ReflectionTestUtils.setField(engine, "secrets", secrets);
        ReflectionTestUtils.setField(engine, "serviceProcessor", serviceProcessor);
        ReflectionTestUtils.setField(engine, "eventSecrets", new EventSecrets());
        ReflectionTestUtils.setField(engine, "enabled", true);

        project = MqProjectTestBuilder.builder().id("project").brokerType(MqBrokerType.ARTEMIS).brokerUrl("tcp://broker:61616").build();
        Mockito.when(secrets.read("project")).thenReturn(Optional.of("s3cret"));
        given(MqChannelTestBuilder.builder()
                .id("channel").projectId("project").name("Orders")
                .requestDestination("orders.in").replyDestination("orders.out")
                .status(MqChannelStatus.MOCKED).responseStrategy(MqResponseStrategy.RANDOM)
                .simulateNetworkDelay(false)
                .build());
    }

    private void given(final MqChannel given) {
        channel = given;
        Mockito.when(projectRepository.findAll()).thenReturn(List.of(project));
        Mockito.when(projectRepository.findOne("project")).thenReturn(Optional.of(project));
        Mockito.when(channelRepository.findWithProjectId("project")).thenReturn(List.of(channel));
        Mockito.when(channelRepository.findOne("channel")).thenReturn(Optional.of(channel));
    }

    private void responses(final MqMockResponse... responses) {
        Mockito.when(mockResponseRepository.findWithChannelId("channel")).thenReturn(List.of(responses));
    }

    private static MqMockResponse.Builder response(final String name, final String body) {
        return MqMockResponseTestBuilder.builder().id(name).name(name).body(body).channelId("channel")
                .status(MqMockResponseStatus.ENABLED).publishInterval(0).usingExpressions(false).usingAdvancedTemplate(false)
                .httpHeaders(List.of()).jsonPathExpressions(List.of()).metadataQueries(List.of());
    }

    private static HttpHeader header(final String name, final String value) {
        return HttpHeader.builder().name(name).value(value).build();
    }

    private MqEvent lastEvent() {
        final ArgumentCaptor<CreateMqEventInput> input = ArgumentCaptor.forClass(CreateMqEventInput.class);
        Mockito.verify(serviceProcessor, Mockito.atLeastOnce()).processAsync(input.capture());
        return input.getAllValues().getLast().getMqEvent();
    }

    @Test
    @DisplayName("A project with a broker is connected with its kept password, and its switched-on channel is read")
    void testConnectAndRead() {
        engine.reconcile();

        assertEquals("s3cret", usedPassword);
        assertTrue(broker.readers.containsKey("orders.in"));
        assertEquals("CONNECTED", engine.status("project").state());
        assertEquals(List.of("channel"), engine.status("project").reading());

        // Nothing changed: the same connection and the same reading stay
        engine.reconcile();
        assertEquals(1, connections);
    }

    @Test
    @DisplayName("A message is answered with the mock response, on the destination of the channel, with the id of the request")
    void testAnswer() {
        responses(response("Accepted", "<accepted/>").httpHeaders(List.of(header("kind", "answer"))).build());
        engine.reconcile();

        broker.readers.get("orders.in").accept(new MqMessage("<order/>", List.of(header("Authorization", "Bearer abc")), null, "id-1", null, null));

        assertEquals(1, broker.sent.size());
        assertEquals("orders.out", broker.sent.getFirst()[0]);
        assertEquals("<accepted/>", broker.sent.getFirst()[1]);
        assertEquals("id-1", broker.sentMessages.getFirst().correlationId());
        final MqEvent event = lastEvent();
        assertEquals("orders.in", event.getRequest().getUri());
        assertEquals("<order/>", event.getRequest().getBody());
        assertEquals(Optional.of("Accepted"), event.getResponse().orElseThrow().getMockResponseName());
        assertEquals(Optional.of("orders.out"), event.getResponse().orElseThrow().getDestination());
        // A header that carries a login is not kept as it came
        assertTrue(event.getRequest().getHttpHeaders().stream().noneMatch(kept -> kept.getValue().contains("abc")));
    }

    @Test
    @DisplayName("A request that names where it wants its answer is answered there")
    void testReplyTo() {
        responses(response("Accepted", "ok").build());
        engine.reconcile();

        broker.readers.get("orders.in").accept(new MqMessage("x", List.of(), "key-7", "id-2", "client.replies", "client.replies"));

        assertEquals("client.replies", broker.sent.getFirst()[0]);
        // An answer without a key of its own takes the key of its request
        assertEquals("key-7", broker.sentMessages.getFirst().key());
    }

    @Test
    @DisplayName("XPath, JSON path and header strategies give the first response that fits, or the default one")
    void testChoice() {
        final MqMockResponse gold = response("Gold", "gold")
                .jsonPathExpressions(List.of(MqJsonPathExpression.builder().expression("//order[type='gold']").build()))
                .metadataQueries(List.of(MqMetadataQuery.builder().header("tier").query("GOLD").matchCase(false).matchAny(false).matchRegex(false).build()))
                .build();
        final MqMockResponse other = response("Other", "other").build();
        responses(gold, other);
        given(channel.toBuilder().responseStrategy(MqResponseStrategy.XPATH).defaultMockResponseId("Other").build());
        engine.reconcile();
        final Consumer<MqMessage> reader = broker.readers.get("orders.in");

        reader.accept(MqMessage.of("<order><type>gold</type></order>", List.of(), null, null));
        reader.accept(MqMessage.of("<order><type>plain</type></order>", List.of(), null, null));
        reader.accept(MqMessage.of("not xml at all", List.of(), null, null));
        assertEquals(List.of("gold", "other", "other"), broker.sent.stream().map(one -> one[1]).toList());

        broker.sent.clear();
        given(channel.toBuilder().responseStrategy(MqResponseStrategy.HEADER_MATCH).build());
        reader.accept(MqMessage.of("x", List.of(header("tier", "gold")), null, null));
        reader.accept(MqMessage.of("x", List.of(header("tier", "silver")), null, null));
        assertEquals(List.of("gold", "other"), broker.sent.stream().map(one -> one[1]).toList());
    }

    @Test
    @DisplayName("Echo answers with the message itself; without an enabled response a message is read and not answered")
    void testEchoAndNoResponse() {
        responses();
        engine.reconcile();
        final Consumer<MqMessage> reader = broker.readers.get("orders.in");

        reader.accept(MqMessage.of("<order/>", List.of(), null, null));
        assertTrue(broker.sent.isEmpty());
        assertTrue(lastEvent().getResponse().isEmpty());

        given(channel.toBuilder().status(MqChannelStatus.ECHO).build());
        reader.accept(MqMessage.of("<order/>", List.of(), null, null));
        assertEquals("<order/>", broker.sent.getFirst()[1]);
    }

    @Test
    @DisplayName("A channel that is switched off, or whose destination changed, is not read as before")
    void testChannelChanges() {
        engine.reconcile();
        given(channel.toBuilder().requestDestination("orders.other").build());
        engine.reconcile();
        assertFalse(broker.readers.containsKey("orders.in"));
        assertTrue(broker.readers.containsKey("orders.other"));

        given(channel.toBuilder().status(MqChannelStatus.DISABLED).build());
        engine.reconcile();
        assertTrue(broker.readers.isEmpty());
        assertEquals(1, connections);
    }

    @Test
    @DisplayName("A changed broker is connected again; a project without a broker is disconnected")
    void testBrokerChanges() {
        engine.reconcile();
        project = project.toBuilder().brokerUrl("tcp://other:61616").build();
        given(channel);
        engine.reconcile();
        assertEquals(2, connections);
        assertTrue(broker.closed);

        project = project.toBuilder().brokerType(null).build();
        given(channel);
        engine.reconcile();
        assertEquals("NOT_SET", engine.status("project").state());
    }

    @Test
    @DisplayName("A broker that cannot be reached is told with its reason, without a password in it, and not tried at once again")
    void testConnectFailure() {
        connectFailure = "Cannot connect to tcp://mock:hunter2@broker:61616, password=hunter2";
        engine.reconcile();

        final MqEngine.Status status = engine.status("project");
        assertEquals("FAILED", status.state());
        assertFalse(status.message().contains("hunter2"));
        engine.reconcile();
        assertEquals(1, connections);
    }

    @Test
    @DisplayName("A mock response is sent by hand to the destination of its channel, and kept as an event without a request")
    void testPublish() {
        responses(response("Price", "{\"price\": 5}").messageKey("EUR").build());
        engine.reconcile();

        final MqEvent event = engine.publish("project", "channel", "Price");

        assertEquals("orders.out", broker.sent.getFirst()[0]);
        assertEquals("EUR", broker.sentMessages.getFirst().key());
        assertNull(broker.sentMessages.getFirst().correlationId());
        assertEquals("", event.getRequest().getUri());
        assertEquals(Optional.of("orders.out"), event.getResponse().orElseThrow().getDestination());
    }

    @Test
    @DisplayName("What cannot be sent by hand is refused with its reason")
    void testPublishRefused() {
        responses(response("Price", "5").build());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> engine.publish("project", "channel", "Price"))
                .getMessage().contains("being connected"));
        engine.reconcile();
        assertThrows(IllegalArgumentException.class, () -> engine.publish("project", "channel", "Nothing"));
        assertThrows(IllegalArgumentException.class, () -> engine.publish("other", "channel", "Price"));
        given(channel.toBuilder().replyDestination(null).build());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> engine.publish("project", "channel", "Price"))
                .getMessage().contains("no destination"));
    }

    @Test
    @DisplayName("A mock response with an interval is sent by itself when the interval has passed, not before")
    void testSchedule() {
        responses(response("Tick", "tick").publishInterval(60).build(), response("Never", "never").build());
        engine.reconcile();

        engine.sendScheduled();
        assertTrue(broker.sent.isEmpty());

        @SuppressWarnings("unchecked")
        final Map<String, Long> lastSent = (Map<String, Long>) ReflectionTestUtils.getField(engine, "lastSent");
        lastSent.put("Tick", System.currentTimeMillis() - 61_000L);
        engine.sendScheduled();
        engine.sendScheduled();
        assertEquals(List.of("tick"), broker.sent.stream().map(one -> one[1]).toList());

        // A channel that is not mocked sends nothing by itself
        given(channel.toBuilder().status(MqChannelStatus.ECHO).build());
        lastSent.put("Tick", System.currentTimeMillis() - 61_000L);
        engine.sendScheduled();
        assertEquals(1, broker.sent.size());
    }

    @Test
    @DisplayName("A reason is shown without what looks like a password")
    void testSafe() {
        assertEquals("login failed, password=*** for user", MqEngine.safe("login failed, password=hunter2 for user"));
        assertEquals("sasl password=\"***\";", MqEngine.safe("sasl password=\"hun ter2\";").replace("***", "\"***\""));
        assertEquals("tcp://***@broker:61616 refused", MqEngine.safe("tcp://mock:hunter2@broker:61616 refused"));
        assertEquals("", MqEngine.safe(null));
    }
}
