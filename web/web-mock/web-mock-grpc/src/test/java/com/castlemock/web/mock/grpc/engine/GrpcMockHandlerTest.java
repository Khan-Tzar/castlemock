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

package com.castlemock.web.mock.grpc.engine;

import com.castlemock.model.core.Input;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMetadataQuery;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.IdentifyGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.input.UpdateCurrentGrpcMockResponseSequenceIndexInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodsStatusInput;
import com.castlemock.service.mock.grpc.project.output.IdentifyGrpcMethodOutput;
import com.castlemock.service.mock.grpc.proto.ProtoSchema;
import com.castlemock.web.mock.grpc.definition.GrpcDefinition;
import com.castlemock.web.mock.grpc.definition.GrpcDefinitionCheck;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

class GrpcMockHandlerTest {

    private static final String PROTO = """
            syntax = "proto3";
            package shop.v1;
            service Orders {
              rpc Get (GetOrderRequest) returns (Order);
              rpc Watch (GetOrderRequest) returns (stream Order);
              rpc Send (stream Order) returns (GetOrderRequest);
            }
            message GetOrderRequest { string order_id = 1; }
            message Order { string order_id = 1; string note = 2; }
            """;
    private static final String GET = "shop.v1.Orders/Get";

    private final ProtoSchema schema = ProtoSchema.read(Map.of("order.proto", PROTO));
    private ServiceProcessor serviceProcessor;
    private GrpcDefinitionCheck definitions;
    private GrpcForwarder forwarder;
    private GrpcMockHandler handler;

    @BeforeEach
    void setup() {
        serviceProcessor = Mockito.mock(ServiceProcessor.class);
        definitions = Mockito.mock(GrpcDefinitionCheck.class);
        forwarder = Mockito.mock(GrpcForwarder.class);
        handler = new GrpcMockHandler(serviceProcessor, definitions, forwarder);
        Mockito.when(definitions.of("project")).thenReturn(
                GrpcDefinition.of(List.of(new GrpcDefinition.Source("order.proto", PROTO))));
    }

    private static GrpcMockResponse response(final String id, final String name, final String body) {
        return GrpcMockResponse.builder().id(id).name(name).body(body).methodId("method")
                .status(GrpcMockResponseStatus.ENABLED).statusCode(0).usingExpressions(false).build();
    }

    private GrpcMethod.Builder method(final String name, final GrpcMockResponse... responses) {
        final ProtoSchema.Method declared = schema.getMethod("shop.v1.Orders/" + name).orElseThrow();
        return GrpcMethod.builder().id("method").name(name).protoServiceId("service")
                .status(GrpcMethodStatus.MOCKED).responseStrategy(GrpcResponseStrategy.RANDOM)
                .currentResponseSequenceIndex(0).serverStreaming(declared.serverStreaming())
                .clientStreaming(declared.clientStreaming()).mockResponses(List.of(responses));
    }

    private void project(final GrpcMethod method) {
        Mockito.when(serviceProcessor.process(Mockito.any(IdentifyGrpcMethodInput.class))).thenReturn(
                IdentifyGrpcMethodOutput.builder().projectId("project").protoServiceId("service")
                        .methodId(method.getId()).method(method).build());
    }

    private GrpcAnswer call(final String method, final String request, final HttpHeader... metadata) {
        return handler.answer(method, schema.requestToMessage(method, request), List.of(metadata), "10.1.2.3");
    }

    private GrpcEvent event() {
        final ArgumentCaptor<Input> sent = ArgumentCaptor.forClass(Input.class);
        Mockito.verify(serviceProcessor, Mockito.atLeastOnce()).processAsync(sent.capture());
        return sent.getAllValues().stream()
                .filter(CreateGrpcEventInput.class::isInstance)
                .map(input -> ((CreateGrpcEventInput) input).getGrpcEvent())
                .findFirst()
                .orElseThrow();
    }

    private <T extends Input> T afterwards(final Class<T> type) {
        final ArgumentCaptor<Input> sent = ArgumentCaptor.forClass(Input.class);
        Mockito.verify(serviceProcessor, Mockito.atLeastOnce()).processAsync(sent.capture());
        return sent.getAllValues().stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    @Test
    void aCallIsAnsweredWithTheBodyOfTheMockResponseAndKeptAsAnEvent() {
        project(method("Get", response("r1", "Found", "{\"orderId\":\"A-7\",\"note\":\"здравей\"}")).build());

        final GrpcAnswer answer = call(GET, "{\"orderId\":\"A-7\"}");

        Assertions.assertEquals(GrpcAnswer.OK, answer.statusCode());
        Assertions.assertEquals(1, answer.messages().size());
        Assertions.assertTrue(schema.responseToJson(GET, answer.messages().get(0)).contains("здравей"));
        final GrpcEvent event = event();
        Assertions.assertEquals("Get", event.getResourceName());
        Assertions.assertEquals("{\"orderId\":\"A-7\"}", event.getRequest().getBody().replaceAll("\\s", ""));
        Assertions.assertEquals(GET, event.getRequest().getUri());
        Assertions.assertEquals("Found", event.getResponse().orElseThrow().getMockResponseName().orElse(null));
        Assertions.assertEquals(0, event.getResponse().orElseThrow().getStatusCode());
        Assertions.assertEquals("project", event.getProjectId());
    }

    @Test
    void theBodyIsFilledInFromTheRequest() {
        project(method("Get", response("r1", "Found", "{\"orderId\":\"${BODY_JSON_PATH(expression=\"$.orderId\")}\"}")
                .toBuilder().usingExpressions(true).build()).build());

        final GrpcAnswer answer = call(GET, "{\"orderId\":\"B-9\"}");

        Assertions.assertEquals(GrpcAnswer.OK, answer.statusCode(), String.valueOf(answer.statusMessage()));
        Assertions.assertTrue(schema.responseToJson(GET, answer.messages().get(0)).contains("B-9"));
    }

    @Test
    void aResponseWithAStatusSendsTheStatusAndItsMessageAndNoBody() {
        project(method("Get", response("r1", "Missing", "{}").toBuilder()
                .statusCode(GrpcAnswer.NOT_FOUND).statusMessage("no such order").build()).build());

        final GrpcAnswer answer = call(GET, "{\"orderId\":\"Z\"}");

        Assertions.assertEquals(GrpcAnswer.NOT_FOUND, answer.statusCode());
        Assertions.assertEquals("no such order", answer.statusMessage());
        Assertions.assertTrue(answer.messages().isEmpty());
        Assertions.assertEquals("no such order", event().getResponse().orElseThrow().getStatusMessage().orElse(null));
    }

    @Test
    void aListIsSentAsAStream() {
        project(method("Watch", response("r1", "Three", "[{\"orderId\":\"1\"},{\"orderId\":\"2\"},{\"orderId\":\"3\"}]")).build());

        Assertions.assertEquals(3, call("shop.v1.Orders/Watch", "{}").messages().size());
    }

    @Test
    void theSequenceMovesOn() {
        project(method("Get", response("r1", "A", "{\"note\":\"a\"}"), response("r2", "B", "{\"note\":\"b\"}"))
                .responseStrategy(GrpcResponseStrategy.SEQUENCE).currentResponseSequenceIndex(1).build());

        final GrpcAnswer answer = call(GET, "{}");

        Assertions.assertTrue(schema.responseToJson(GET, answer.messages().get(0)).contains("\"b\""));
        Assertions.assertEquals(2, afterwards(UpdateCurrentGrpcMockResponseSequenceIndexInput.class).getCurrentResponseSequenceIndex());
    }

    @Test
    void withoutAMatchOfTheJsonPathTheDefaultResponseIsGiven() {
        project(method("Get", response("r1", "A", "{\"note\":\"a\"}"), response("r2", "Default", "{\"note\":\"default\"}"))
                .responseStrategy(GrpcResponseStrategy.JSON_PATH).defaultMockResponseId("r2").build());

        Assertions.assertTrue(schema.responseToJson(GET, call(GET, "{}").messages().get(0)).contains("default"));
    }

    @Test
    void theMetadataOfTheCallChoosesTheResponse() {
        final GrpcMockResponse gold = response("r1", "Gold", "{\"note\":\"gold\"}").toBuilder()
                .metadataQueries(List.of(
                        GrpcMetadataQuery.builder().header("x-tier").query("GOLD").matchAny(false).matchCase(false).matchRegex(false).build(),
                        GrpcMetadataQuery.builder().header("x-tenant").query("a[0-9]+").matchAny(false).matchCase(true).matchRegex(true).build(),
                        GrpcMetadataQuery.builder().header("x-broken").query("a[").matchAny(false).matchCase(true).matchRegex(true).build()))
                .build();
        project(method("Get", gold, response("r2", "Default", "{\"note\":\"default\"}"))
                .responseStrategy(GrpcResponseStrategy.METADATA_MATCH).defaultMockResponseId("r2").build());

        Assertions.assertTrue(note(call(GET, "{}", header("X-Tier", "gold"))).contains("gold"));
        Assertions.assertTrue(note(call(GET, "{}", header("x-tenant", "a42"))).contains("gold"));
        Assertions.assertTrue(note(call(GET, "{}", header("x-tenant", "b42"))).contains("default"));
        Assertions.assertTrue(note(call(GET, "{}", header("x-broken", "a["))).contains("default"));
        Assertions.assertTrue(note(call(GET, "{}")).contains("default"));
    }

    private String note(final GrpcAnswer answer) {
        return schema.responseToJson(GET, answer.messages().get(0));
    }

    private static HttpHeader header(final String name, final String value) {
        return HttpHeader.builder().name(name).value(value).build();
    }

    @Test
    void whatCannotBeAnsweredGetsAStatusThatSaysWhy() {
        // No project has the method
        Mockito.when(serviceProcessor.process(Mockito.any(IdentifyGrpcMethodInput.class)))
                .thenThrow(new IllegalArgumentException("No gRPC project has the method x.Y/Z"));
        Assertions.assertEquals(GrpcAnswer.UNIMPLEMENTED, handler.answer("x.Y/Z", new byte[0], List.of(), null).statusCode());
        Assertions.assertEquals(GrpcAnswer.UNIMPLEMENTED, handler.answer("no-slash", new byte[0], List.of(), null).statusCode());
        Mockito.verify(serviceProcessor, Mockito.never()).processAsync(Mockito.any());
    }

    @Test
    void aMethodThatTakesAStreamIsNotMockedYet() {
        project(method("Send", response("r1", "A", "{}")).build());
        final GrpcAnswer answer = handler.answer("shop.v1.Orders/Send", new byte[0], List.of(), null);
        Assertions.assertEquals(GrpcAnswer.UNIMPLEMENTED, answer.statusCode());
        Assertions.assertTrue(answer.statusMessage().contains("stream of requests"));
        Assertions.assertEquals(GrpcAnswer.UNIMPLEMENTED, event().getResponse().orElseThrow().getStatusCode());
    }

    @Test
    void aBodyThatDoesNotFitTheTypeIsNotSent() {
        project(method("Get", response("r1", "Wrong", "{\"nothing\":1}")).build());
        final GrpcAnswer answer = call(GET, "{}");
        Assertions.assertEquals(GrpcAnswer.INTERNAL, answer.statusCode());
        Assertions.assertTrue(answer.statusMessage().contains("Wrong") && answer.statusMessage().contains("nothing"), answer.statusMessage());
    }

    @Test
    void aDisabledMethodAndAMethodWithoutAResponseAreRefused() {
        project(method("Get", response("r1", "A", "{}")).status(GrpcMethodStatus.DISABLED).build());
        Assertions.assertEquals(GrpcAnswer.UNAVAILABLE, call(GET, "{}").statusCode());

        project(method("Get", response("r1", "Off", "{}").toBuilder().status(GrpcMockResponseStatus.DISABLED).build()).build());
        final GrpcAnswer none = call(GET, "{}");
        Assertions.assertEquals(GrpcAnswer.UNIMPLEMENTED, none.statusCode());
        Assertions.assertTrue(none.statusMessage().contains("No enabled mock response"));
    }

    @Test
    void filesThatCannotBeReadStopTheProject() {
        Mockito.when(definitions.of("project")).thenReturn(GrpcDefinition.of(List.of()));
        project(method("Get", response("r1", "A", "{}")).build());
        final GrpcAnswer answer = handler.answer(GET, new byte[0], List.of(), null);
        Assertions.assertEquals(GrpcAnswer.FAILED_PRECONDITION, answer.statusCode());
    }

    @Test
    void aForwardedCallIsAnsweredByTheRealServerAndCanBeRecorded() {
        final GrpcAnswer real = new GrpcAnswer(List.of(schema.responseToMessage(GET, "{\"orderId\":\"REAL\"}")), GrpcAnswer.OK, null,
                List.of(HttpHeader.builder().name("x-real").value("yes").build()));
        Mockito.when(forwarder.call(Mockito.eq("real:9090"), Mockito.eq(GET), Mockito.any(), Mockito.anyList(), Mockito.eq(false)))
                .thenReturn(real);
        project(method("Get").status(GrpcMethodStatus.RECORD_ONCE).forwardedEndpoint("real:9090").build());

        final GrpcAnswer answer = call(GET, "{\"orderId\":\"1\"}");

        Assertions.assertSame(real, answer);
        Assertions.assertTrue(afterwards(CreateGrpcMockResponseInput.class).getBody().orElse("").contains("REAL"));
        Assertions.assertEquals(GrpcMethodStatus.MOCKED, afterwards(UpdateGrpcMethodsStatusInput.class).getMethodStatus());
        Assertions.assertTrue(event().getResponse().orElseThrow().getBody().contains("REAL"));
    }

    @Test
    void whenTheRealServerDoesNotAnswerTheMockCanAnswerInItsPlace() {
        Mockito.when(forwarder.call(Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.anyList(), Mockito.anyBoolean()))
                .thenThrow(new IllegalStateException("UNAVAILABLE"));
        project(method("Get", response("r1", "A", "{\"note\":\"mock\"}")).status(GrpcMethodStatus.FORWARDED)
                .forwardedEndpoint("real:9090").mockOnFailure(false).build());
        Assertions.assertEquals(GrpcAnswer.UNAVAILABLE, call(GET, "{}").statusCode());

        project(method("Get", response("r1", "A", "{\"note\":\"mock\"}")).status(GrpcMethodStatus.FORWARDED)
                .forwardedEndpoint("real:9090").mockOnFailure(true).build());
        final GrpcAnswer answer = call(GET, "{}");
        Assertions.assertEquals(GrpcAnswer.OK, answer.statusCode());
        Assertions.assertTrue(schema.responseToJson(GET, answer.messages().get(0)).contains("mock"));

        project(method("Get").status(GrpcMethodStatus.FORWARDED).build());
        Assertions.assertEquals(GrpcAnswer.FAILED_PRECONDITION, call(GET, "{}").statusCode());
    }

    /** With CASTLEMOCK_FORWARD_HOSTS set, a gRPC method is forwarded only to an allowed host (CASTLEMOCK-0073) */
    @Test
    void aHostThatIsNotAllowedIsNotCalled() {
        handler.setForwardHosts(new com.castlemock.web.core.forward.ForwardHosts("other.example.com"));
        // The answer of the mock is not given in its place: the address has to be put right
        project(method("Get", response("r1", "A", "{\"note\":\"mock\"}")).status(GrpcMethodStatus.FORWARDED)
                .forwardedEndpoint("real:9090").mockOnFailure(true).build());

        final GrpcAnswer answer = call(GET, "{}");

        Assertions.assertEquals(GrpcAnswer.FAILED_PRECONDITION, answer.statusCode());
        Assertions.assertTrue(answer.statusMessage().contains("CASTLEMOCK_FORWARD_HOSTS"), answer.statusMessage());
        Mockito.verifyNoInteractions(forwarder);

        handler.setForwardHosts(new com.castlemock.web.core.forward.ForwardHosts("real:9090"));
        Mockito.when(forwarder.call(Mockito.eq("real:9090"), Mockito.eq(GET), Mockito.any(), Mockito.anyList(), Mockito.eq(false)))
                .thenReturn(new GrpcAnswer(List.of(schema.responseToMessage(GET, "{\"orderId\":\"REAL\"}")), GrpcAnswer.OK, null, List.of()));
        Assertions.assertEquals(GrpcAnswer.OK, call(GET, "{}").statusCode());
    }
}
