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
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.core.utility.JsonPathUtility;
import com.castlemock.model.core.utility.parser.ExternalInputBuilder;
import com.castlemock.model.core.utility.parser.TextParser;
import com.castlemock.model.core.utility.parser.expression.argument.ExpressionArgument;
import com.castlemock.model.core.template.TemplateRequest;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMetadataQuery;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput;
import com.castlemock.service.mock.grpc.event.input.UpdateGrpcEventCallbacksInput;
import com.castlemock.service.mock.grpc.event.output.UpdateGrpcEventCallbacksOutput;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.IdentifyGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.input.UpdateCurrentGrpcMockResponseSequenceIndexInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodsStatusInput;
import com.castlemock.service.mock.grpc.project.output.IdentifyGrpcMethodOutput;
import com.castlemock.service.mock.grpc.proto.ProtoException;
import com.castlemock.service.mock.grpc.proto.ProtoSchema;
import com.castlemock.web.core.callback.MockCallbacks;
import com.castlemock.web.core.event.EventSecrets;
import com.castlemock.web.core.fault.MockFaults;
import com.castlemock.web.core.monitoring.MockMetrics;
import com.castlemock.web.core.scenario.MockChoice;
import com.castlemock.web.core.template.MockTemplates;
import com.castlemock.web.core.usage.MockUsage;
import com.castlemock.web.mock.grpc.definition.GrpcBodies;
import com.castlemock.web.mock.grpc.definition.GrpcDefinition;
import com.castlemock.web.mock.grpc.definition.GrpcDefinitionCheck;
import com.castlemock.web.mock.grpc.utility.compare.GrpcMockResponseNameComparator;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Answers a gRPC call from the mock responses of the method that was called, as the mocks of
 * the other kinds answer theirs: the project is found, the response is chosen, its body is
 * filled in, and the call is kept as an event.
 * <p>
 * It knows nothing of the network. The server hands it the request as bytes and sends what
 * it answers.
 *
 * @since 2.1
 */
@Component
public class GrpcMockHandler {

    /** The metadata entry with which a caller names the project, when several have the service */
    public static final String PROJECT_METADATA = "x-mock-project";

    private static final String KIND = "GRPC";
    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcMockHandler.class);
    private static final Random RANDOM = new Random();
    private static final GrpcMockResponseNameComparator BY_NAME = new GrpcMockResponseNameComparator();

    private final ServiceProcessor serviceProcessor;
    private final GrpcDefinitionCheck definitions;
    private final GrpcForwarder forwarder;

    private MockChoice mockChoice = new MockChoice();
    private MockFaults mockFaults = new MockFaults();
    private MockCallbacks mockCallbacks = new MockCallbacks();
    private com.castlemock.web.core.forward.ForwardHosts forwardHosts = new com.castlemock.web.core.forward.ForwardHosts();
    private MockUsage mockUsage = new MockUsage();
    private EventSecrets eventSecrets = new EventSecrets();
    private MockMetrics mockMetrics;

    @Autowired
    public GrpcMockHandler(final ServiceProcessor serviceProcessor, final GrpcDefinitionCheck definitions,
                           final GrpcForwarder forwarder) {
        this.serviceProcessor = serviceProcessor;
        this.definitions = definitions;
        this.forwarder = forwarder;
    }

    @Autowired(required = false)
    public void setForwardHosts(final com.castlemock.web.core.forward.ForwardHosts forwardHosts) {
        this.forwardHosts = forwardHosts;
    }

    @Autowired(required = false)
    public void setMockChoice(final MockChoice mockChoice) {
        this.mockChoice = mockChoice;
    }

    @Autowired(required = false)
    public void setMockFaults(final MockFaults mockFaults) {
        this.mockFaults = mockFaults;
    }

    @Autowired(required = false)
    public void setMockCallbacks(final MockCallbacks mockCallbacks) {
        this.mockCallbacks = mockCallbacks;
    }

    @Autowired(required = false)
    public void setMockUsage(final MockUsage mockUsage) {
        this.mockUsage = mockUsage;
    }

    @Autowired(required = false)
    public void setEventSecrets(final EventSecrets eventSecrets) {
        this.eventSecrets = eventSecrets;
    }

    @Autowired(required = false)
    public void setMockMetrics(final MockMetrics mockMetrics) {
        this.mockMetrics = mockMetrics;
    }

    /** A call that is answered with a status and nothing else */
    private static final class Refusal extends RuntimeException {

        private static final long serialVersionUID = 1L;
        private final int statusCode;

        private Refusal(final int statusCode, final String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }

    /**
     * @param fullName The name the client called: package.Service/Method
     * @param message  The request, as it came
     * @param metadata The metadata of the call
     * @param address  The address the call came from; can be null
     */
    public GrpcAnswer answer(final String fullName, final byte[] message, final List<HttpHeader> metadata, final String address) {
        final long started = System.nanoTime();
        String metricProject = MockMetrics.UNKNOWN_PROJECT;
        String metricResult = MockMetrics.FAULT;
        try {
            final int slash = fullName == null ? -1 : fullName.lastIndexOf('/');
            if (slash < 1) {
                return GrpcAnswer.status(GrpcAnswer.UNIMPLEMENTED, "Not the name of a method: " + fullName);
            }
            final IdentifyGrpcMethodOutput identified;
            try {
                identified = serviceProcessor.process(IdentifyGrpcMethodInput.builder()
                        .serviceName(fullName.substring(0, slash))
                        .methodName(fullName.substring(slash + 1))
                        .projectId(value(metadata, PROJECT_METADATA))
                        .build());
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("A gRPC call is answered UNIMPLEMENTED: {}", exception.getMessage().replaceAll("[\\r\\n\\t]", "_"));
                return GrpcAnswer.status(GrpcAnswer.UNIMPLEMENTED, exception.getMessage());
            }
            metricProject = identified.getProjectId();
            final GrpcMethod method = identified.getMethod();
            final Call call = new Call(fullName, identified.getProjectId(), identified.getProtoServiceId(), method,
                    metadata, GrpcCallRequest.of(fullName, metadata, address));
            final GrpcAnswer answer = answer(call, message);
            metricResult = call.noResponse ? MockMetrics.NO_RESPONSE
                    : call.refused ? MockMetrics.FAULT : method.getStatus().name();
            return answer;
        } catch (RuntimeException exception) {
            LOGGER.error("A gRPC call of " + fullName + " failed", exception);
            return GrpcAnswer.status(GrpcAnswer.INTERNAL, "Castle Mock could not answer: " + exception.getMessage());
        } finally {
            if (mockMetrics != null) {
                mockMetrics.recordCall(KIND, metricProject, metricResult, System.nanoTime() - started);
            }
        }
    }

    /** What is known about one call while it is answered */
    private static final class Call {

        private final String fullName;
        private final String projectId;
        private final String protoServiceId;
        private final GrpcMethod method;
        private final List<HttpHeader> metadata;
        private final HttpServletRequest request;
        private final List<Input> afterwards = new ArrayList<>();
        private String requestJson = "";
        private String responseName;
        private String responseBody = "";
        private boolean noResponse;
        private boolean refused;

        private Call(final String fullName, final String projectId, final String protoServiceId, final GrpcMethod method,
                     final List<HttpHeader> metadata, final HttpServletRequest request) {
            this.fullName = fullName;
            this.projectId = projectId;
            this.protoServiceId = protoServiceId;
            this.method = method;
            this.metadata = metadata;
            this.request = request;
        }
    }

    private GrpcAnswer answer(final Call call, final byte[] message) {
        final Date startDate = new Date();
        GrpcAnswer answer = null;
        try {
            answer = answered(call, message);
            return answer;
        } catch (Refusal refusal) {
            call.refused = true;
            LOGGER.warn("{} (project: {}, service: {}, method: {})", refusal.getMessage(),
                    call.projectId, call.protoServiceId, call.method.getId());
            answer = GrpcAnswer.status(refusal.statusCode, refusal.getMessage());
            return answer;
        } finally {
            final GrpcAnswer sent = answer == null
                    ? GrpcAnswer.status(GrpcAnswer.INTERNAL, "Castle Mock could not answer") : answer;
            final GrpcEvent event = GrpcEvent.builder()
                    .id(IdUtility.generateId())
                    .startDate(startDate)
                    .endDate(new Date())
                    .resourceName(call.method.getName())
                    .request(GrpcRequest.builder()
                            .body(call.requestJson)
                            .contentType("application/grpc")
                            .uri(call.fullName)
                            .methodName(call.method.getName())
                            .httpHeaders(eventSecrets.hide(new HashSet<>(call.metadata)))
                            .build())
                    .response(GrpcResponse.builder()
                            .body(call.responseBody)
                            .mockResponseName(call.responseName)
                            .statusCode(sent.statusCode())
                            .statusMessage(sent.statusMessage())
                            .contentType("application/grpc")
                            .httpHeaders(eventSecrets.hide(sent.metadata()))
                            .build())
                    .projectId(call.projectId)
                    .protoServiceId(call.protoServiceId)
                    .methodId(call.method.getId())
                    .caller(mockChoice.seen(call.request, call.method.getId()))
                    .chosenBy(mockChoice.chosenBy(call.request))
                    .fault(mockFaults.played(call.request))
                    .callbacks(mockCallbacks.begin(call.request))
                    .build();
            serviceProcessor.processAsync(CreateGrpcEventInput.builder()
                    .grpcEvent(event)
                    .build());
            mockCallbacks.send(call.request, KIND, call.projectId, results ->
                    serviceProcessor.<UpdateGrpcEventCallbacksInput, UpdateGrpcEventCallbacksOutput>process(
                            new UpdateGrpcEventCallbacksInput(event.getId(), results)).updated());
            mockUsage.record(KIND, call.projectId, call.protoServiceId, null, call.method.getId(), call.request);
        }
    }

    private GrpcAnswer answered(final Call call, final byte[] message) {
        final GrpcMethod method = call.method;
        final GrpcDefinition definition = definitions.of(call.projectId);
        final ProtoSchema schema = definition.schema().orElseThrow(() -> new Refusal(GrpcAnswer.FAILED_PRECONDITION,
                "The .proto files of the project cannot be used: " + definition.reason()));
        if (schema.getMethod(call.fullName).isEmpty()) {
            throw new Refusal(GrpcAnswer.UNIMPLEMENTED,
                    "The .proto files of the project no longer have the method " + call.fullName);
        }
        if (schema.getMethod(call.fullName).get().clientStreaming()) {
            throw new Refusal(GrpcAnswer.UNIMPLEMENTED, "The method " + call.fullName
                    + " takes a stream of requests, and such methods are not mocked yet");
        }
        try {
            call.requestJson = schema.requestToJson(call.fullName, message);
        } catch (ProtoException exception) {
            throw new Refusal(GrpcAnswer.INVALID_ARGUMENT, exception.getMessage());
        }

        final MockFaults.Finish finish;
        try {
            finish = mockFaults.before(KIND, method.getId(), call.metadata, call.request);
        } catch (MockFaults.UnknownFaultException exception) {
            throw new Refusal(GrpcAnswer.INVALID_ARGUMENT, exception.getMessage());
        }
        if (finish == MockFaults.Finish.DROP) {
            // A dropped connection is what a gRPC client sees as UNAVAILABLE
            return GrpcAnswer.status(GrpcAnswer.UNAVAILABLE, "The connection was closed (simulated fault)");
        }

        GrpcAnswer answer = byStatus(call, schema);
        call.afterwards.forEach(serviceProcessor::processAsync);
        delay(method);
        if (answer.statusCode() != GrpcAnswer.OK) {
            return answer;
        }
        if (finish == MockFaults.Finish.EMPTY) {
            call.responseBody = "{}";
            return new GrpcAnswer(List.of(schema.responseToMessage(call.fullName, "{}")), GrpcAnswer.OK, null, answer.metadata());
        }
        if (finish == MockFaults.Finish.CUT) {
            // Half of the messages, then the stream breaks. One message cannot be sent in half: none is sent
            final List<byte[]> half = answer.messages().subList(0, answer.messages().size() / 2);
            return new GrpcAnswer(half, GrpcAnswer.UNAVAILABLE, "The answer was cut (simulated fault)", answer.metadata());
        }
        return answer;
    }

    private GrpcAnswer byStatus(final Call call, final ProtoSchema schema) {
        final GrpcMethod method = call.method;
        final GrpcMethodStatus status = method.getStatus();
        if (status == GrpcMethodStatus.DISABLED) {
            throw new Refusal(GrpcAnswer.UNAVAILABLE, "The method " + method.getName() + " is disabled");
        }
        if (status == GrpcMethodStatus.ECHO) {
            try {
                call.responseBody = call.requestJson;
                return new GrpcAnswer(List.of(schema.responseToMessage(call.fullName, call.requestJson)), GrpcAnswer.OK, null, List.of());
            } catch (ProtoException exception) {
                throw new Refusal(GrpcAnswer.FAILED_PRECONDITION, "The request cannot be sent back as the answer, "
                        + "their types differ: " + exception.getMessage());
            }
        }
        if (status == GrpcMethodStatus.FORWARDED || status == GrpcMethodStatus.RECORDING
                || status == GrpcMethodStatus.RECORD_ONCE) {
            final Optional<GrpcAnswer> forwarded = forward(call, schema);
            if (forwarded.isPresent()) {
                return forwarded.get();
            }
            // The real server did not answer and the method says: answer from the mock responses then
        }
        return mocked(call, schema);
    }

    private Optional<GrpcAnswer> forward(final Call call, final ProtoSchema schema) {
        final GrpcMethod method = call.method;
        final String endpoint = method.getForwardedEndpoint().map(String::strip).filter(text -> !text.isEmpty())
                .orElseThrow(() -> new Refusal(GrpcAnswer.FAILED_PRECONDITION,
                        "The method " + method.getName() + " is forwarded, and no address of a server is set"));
        final String refused = forwardHosts.refused(endpoint);
        if (refused != null) {
            LOGGER.warn("The gRPC method {} was not forwarded: {}", call.fullName, refused);
            throw new Refusal(GrpcAnswer.FAILED_PRECONDITION, refused);
        }
        final GrpcAnswer answer;
        try {
            answer = forwarder.call(endpoint, call.fullName, schema.requestToMessage(call.fullName, call.requestJson),
                    call.metadata, method.getServerStreaming().orElse(false));
        } catch (RuntimeException exception) {
            if (method.getMockOnFailure().orElse(false)) {
                LOGGER.warn("The server {} did not answer the gRPC method {}: {}. It is answered from the mock responses",
                        endpoint, call.fullName, exception.getMessage());
                return Optional.empty();
            }
            throw new Refusal(GrpcAnswer.UNAVAILABLE, "The server " + endpoint + " did not answer: " + exception.getMessage());
        }
        final List<String> texts = new ArrayList<>();
        for (byte[] message : answer.messages()) {
            texts.add(schema.responseToJson(call.fullName, message));
        }
        call.responseBody = method.getServerStreaming().orElse(false) ? "[\n" + String.join(",\n", texts) + "\n]"
                : texts.isEmpty() ? "" : texts.get(0);
        if (method.getStatus() != GrpcMethodStatus.FORWARDED) {
            call.afterwards.add(CreateGrpcMockResponseInput.builder()
                    .projectId(call.projectId)
                    .protoServiceId(call.protoServiceId)
                    .methodId(method.getId())
                    .name("Recorded response " + new Date())
                    .status(GrpcMockResponseStatus.ENABLED)
                    .body(call.responseBody)
                    .statusCode(answer.statusCode())
                    .statusMessage(answer.statusMessage())
                    .httpHeaders(answer.metadata())
                    .usingExpressions(false)
                    .build());
            if (method.getStatus() == GrpcMethodStatus.RECORD_ONCE) {
                call.afterwards.add(UpdateGrpcMethodsStatusInput.builder()
                        .projectId(call.projectId)
                        .protoServiceId(call.protoServiceId)
                        .methodId(method.getId())
                        .methodStatus(GrpcMethodStatus.MOCKED)
                        .build());
            }
        }
        return Optional.of(answer);
    }

    private GrpcAnswer mocked(final Call call, final ProtoSchema schema) {
        final GrpcMockResponse mockResponse = chosen(call).orElseThrow(() -> {
            call.noResponse = true;
            return new Refusal(GrpcAnswer.UNIMPLEMENTED, "No enabled mock response for the method " + call.method.getName());
        });
        MockUsage.markResponse(call.request, mockResponse.getId());
        call.responseName = mockResponse.getName();
        final UnaryOperator<String> filled = filled(call, mockResponse);
        final String body;
        final String statusMessage;
        try {
            body = filled == null ? mockResponse.getBody() : filled.apply(mockResponse.getBody());
            statusMessage = mockResponse.getStatusMessage().map(text -> filled == null ? text : filled.apply(text)).orElse(null);
        } catch (MockTemplates.TemplateFailure exception) {
            throw new Refusal(GrpcAnswer.INTERNAL, exception.getMessage());
        }
        // The callbacks of the mock response are filled in the same way; they are sent after the answer
        MockCallbacks.plan(call.request, mockResponse.getName(), mockResponse.getCallbacks(), filled);
        final int statusCode = mockResponse.getStatusCode();
        if (statusCode != GrpcAnswer.OK) {
            // An error is a status with its text: a gRPC client gets no message with it
            return new GrpcAnswer(List.of(), statusCode, statusMessage, mockResponse.getHttpHeaders());
        }
        call.responseBody = body;
        try {
            return new GrpcAnswer(GrpcBodies.messages(schema, call.fullName, body), GrpcAnswer.OK, statusMessage,
                    mockResponse.getHttpHeaders());
        } catch (ProtoException exception) {
            throw new Refusal(GrpcAnswer.INTERNAL, "The mock response \"" + mockResponse.getName()
                    + "\" cannot be sent: " + exception.getMessage());
        }
    }

    private Optional<GrpcMockResponse> chosen(final Call call) {
        final GrpcMethod method = call.method;
        // The call names its response, or its caller has a temporary one, or a rule gives one:
        // that response is given, enabled or not. The strategy is not asked
        final Optional<GrpcMockResponse> named;
        try {
            named = mockChoice.choose(KIND, call.metadata, call.request, method.getId(),
                    "the method " + method.getName(), method.getMockResponses(), GrpcMockResponse::getId,
                    GrpcMockResponse::getName, candidate -> GrpcMockResponseStatus.ENABLED.equals(candidate.getStatus()),
                    method.getResponseRules(), call.requestJson, List.of());
        } catch (MockChoice.NoSuchResponseException exception) {
            call.noResponse = true;
            throw new Refusal(GrpcAnswer.NOT_FOUND, exception.getMessage());
        }
        if (named.isPresent()) {
            return named;
        }
        final List<GrpcMockResponse> enabled = new ArrayList<>(method.getMockResponses().stream()
                .filter(candidate -> GrpcMockResponseStatus.ENABLED.equals(candidate.getStatus()))
                .toList());
        enabled.sort(BY_NAME);
        if (enabled.isEmpty()) {
            return Optional.empty();
        }
        if (method.getResponseStrategy() == GrpcResponseStrategy.SEQUENCE) {
            int index = method.getCurrentResponseSequenceIndex();
            if (index >= enabled.size()) {
                index = 0;
            }
            call.afterwards.add(UpdateCurrentGrpcMockResponseSequenceIndexInput.builder()
                    .projectId(call.projectId)
                    .protoServiceId(call.protoServiceId)
                    .methodId(method.getId())
                    .currentResponseSequenceIndex(index + 1)
                    .build());
            return Optional.of(enabled.get(index));
        }
        if (method.getResponseStrategy() == GrpcResponseStrategy.JSON_PATH) {
            return enabled.stream()
                    .filter(candidate -> candidate.getJsonPathExpressions().stream()
                            .anyMatch(expression -> JsonPathUtility.isValidJsonPathExpr(call.requestJson, expression.getExpression())))
                    .findFirst()
                    .or(() -> method.getDefaultMockResponseId()
                            .filter(id -> !id.isEmpty())
                            .flatMap(id -> enabled.stream().filter(candidate -> candidate.getId().equals(id)).findFirst()));
        }
        if (method.getResponseStrategy() == GrpcResponseStrategy.METADATA_MATCH) {
            return enabled.stream()
                    .filter(candidate -> matches(candidate.getMetadataQueries(), call.metadata))
                    .findFirst()
                    .or(() -> method.getDefaultMockResponseId()
                            .filter(id -> !id.isEmpty())
                            .flatMap(id -> enabled.stream().filter(candidate -> candidate.getId().equals(id)).findFirst()));
        }
        return Optional.of(enabled.get(RANDOM.nextInt(enabled.size())));
    }

    /** One entry of the metadata that one of the queries describes is enough */
    static boolean matches(final List<GrpcMetadataQuery> queries, final List<HttpHeader> metadata) {
        return metadata.stream()
                .anyMatch(entry -> queries.stream()
                        .filter(query -> query.getHeader().equalsIgnoreCase(entry.getName()))
                        .anyMatch(query -> matches(query, entry.getValue())));
    }

    private static boolean matches(final GrpcMetadataQuery query, final String value) {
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
     * What fills a text of the mock response in from this call: its advanced template, whose
     * text outside the tags goes through the expressions when the mock response uses them too,
     * or the expressions alone, or nothing (null)
     */
    private static UnaryOperator<String> filled(final Call call, final GrpcMockResponse mockResponse) {
        final boolean expressions = mockResponse.getUsingExpressions().orElse(false);
        final String url = call.request.getRequestURL().toString();
        final Map<String, ExpressionArgument<?>> externalInput = !expressions ? null : new ExternalInputBuilder()
                .requestUrl(url)
                .requestBody(call.requestJson)
                .build();
        if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
            final TemplateRequest templateRequest = MockTemplates.request(call.requestJson, null, null, call.metadata, url);
            return text -> MockTemplates.answer(mockResponse.getName(), text, templateRequest,
                    expressions ? outside -> new TextParser().parse(outside, externalInput).orElse("") : null);
        }
        if (expressions) {
            return text -> new TextParser().parse(text, externalInput).orElse("");
        }
        return null;
    }

    private static void delay(final GrpcMethod method) {
        if (method.getSimulateNetworkDelay().orElse(false) && method.getNetworkDelay().orElse(0L) > 0) {
            try {
                Thread.sleep(method.getNetworkDelay().get());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static String value(final List<HttpHeader> metadata, final String name) {
        return metadata.stream()
                .filter(entry -> entry.getName().equalsIgnoreCase(name))
                .map(HttpHeader::getValue)
                .findFirst()
                .orElse(null);
    }
}
