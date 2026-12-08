/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.web.mock.grpc.factory;

import com.castlemock.model.core.Input;
import com.castlemock.model.core.utility.XPathUtility;
import com.castlemock.model.core.utility.parser.ExternalInputBuilder;
import com.castlemock.model.core.utility.parser.TextParser;
import com.castlemock.model.core.utility.parser.expression.argument.ExpressionArgument;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.service.mock.grpc.project.input.UpdateCurrentMockResponseSequenceIndexInput;
import com.castlemock.web.core.scenario.MockChoice;
import com.castlemock.web.core.callback.MockCallbacks;
import com.castlemock.model.core.template.TemplateRequest;
import com.castlemock.web.core.template.MockTemplates;
import com.castlemock.web.core.usage.MockUsage;
import com.castlemock.web.mock.grpc.model.GrpcMockResponseNotFoundException;
import com.castlemock.web.mock.grpc.converter.GrpcMockResponseConverter;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategyResult;
import com.castlemock.web.mock.grpc.utility.compare.GrpcMockResponseNameComparator;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

@Component
public class GrpcMockStrategyResultFactory {

    private static final Random RANDOM = new Random();
    private static final GrpcMockResponseNameComparator MOCK_RESPONSE_NAME_COMPARATOR =
            new GrpcMockResponseNameComparator();

    private MockChoice mockChoice = new MockChoice();

    public GrpcMockStrategyResultFactory() {
    }

    @Autowired(required = false)
    public void setMockChoice(final MockChoice mockChoice) {
        this.mockChoice = mockChoice;
    }

    public GrpcStrategyResult getResponse(final GrpcRequest request, final String projectId,
                                          final String protoServiceId, final GrpcMethod method,
                                          final HttpServletRequest httpServletRequest) {
        // The request names its response, or its caller has a temporary one: that response is
        // given, enabled or not. The strategy is not asked and the sequence does not move on
        final Optional<GrpcMockResponse> chosen;
        try {
            chosen = mockChoice.choose("GRPC", request.getHttpHeaders(), httpServletRequest, method.getId(),
                    "the method " + method.getName(), method.getMockResponses(), GrpcMockResponse::getId,
                    GrpcMockResponse::getName, candidate -> GrpcMockResponseStatus.ENABLED.equals(candidate.getStatus()),
                    method.getResponseRules(), request.getEnvelope(), java.util.List.of());
        } catch (MockChoice.NoSuchResponseException exception) {
            throw new GrpcMockResponseNotFoundException(exception.getMessage());
        }
        if (chosen.isPresent()) {
            MockUsage.markResponse(httpServletRequest, chosen.get().getId());
            return GrpcStrategyResult.builder()
                    .response(GrpcMockResponseConverter.toGrpcResponse(chosen.get(), getBody(chosen.get(), request, httpServletRequest)))
                    .build();
        }

        final List<GrpcMockResponse> mockResponses = new ArrayList<>();
        for (GrpcMockResponse mockResponse : method.getMockResponses()) {
            if (mockResponse.getStatus().equals(GrpcMockResponseStatus.ENABLED)) {
                mockResponses.add(mockResponse);
            }
        }

        mockResponses.sort(MOCK_RESPONSE_NAME_COMPARATOR);

        GrpcMockResponse mockResponse = null;
        final List<Input> postServiceRequests = new ArrayList<>();
        if (mockResponses.isEmpty()) {
            return GrpcStrategyResult.builder().build();
        } else if (method.getResponseStrategy().equals(GrpcResponseStrategy.RANDOM)) {
            final int responseIndex = RANDOM.nextInt(mockResponses.size());
            mockResponse = mockResponses.get(responseIndex);
        } else if (method.getResponseStrategy().equals(GrpcResponseStrategy.SEQUENCE)) {
            Integer currentSequenceNumber = method.getCurrentResponseSequenceIndex();
            if (currentSequenceNumber >= mockResponses.size()) {
                currentSequenceNumber = 0;
            }
            mockResponse = mockResponses.get(currentSequenceNumber);
            postServiceRequests.add(UpdateCurrentMockResponseSequenceIndexInput.builder()
                    .projectId(projectId)
                    .protoServiceId(protoServiceId)
                    .methodId(method.getId())
                    .currentResponseSequenceIndex(currentSequenceNumber + 1)
                    .build());
        } else if (method.getResponseStrategy().equals(GrpcResponseStrategy.JSON_PATH)) {
            mockResponse = mockResponses
                    .stream()
                    .filter(testedMockResponse -> testedMockResponse.getJsonPathExpressions()
                            .stream()
                            .anyMatch(xPathExpression -> XPathUtility.isValidXPathExpr(request.getEnvelope(), xPathExpression.getExpression())))
                    .findFirst()
                    .orElseGet(() -> getDefaultMockResponse(method, mockResponses).orElse(null));
        }

        if (mockResponse == null) {
            return GrpcStrategyResult.builder().build();
        }

        MockUsage.markResponse(httpServletRequest, mockResponse.getId());
        final String body = getBody(mockResponse, request, httpServletRequest);
        final GrpcResponse response = GrpcMockResponseConverter.toGrpcResponse(mockResponse, body);
        return GrpcStrategyResult.builder()
                .response(response)
                .postServiceRequests(postServiceRequests)
                .build();
    }

    private String getBody(final GrpcMockResponse mockResponse,
                           final GrpcRequest request,
                           final HttpServletRequest httpServletRequest) {
        final boolean expressions = mockResponse.getUsingExpressions().orElse(false);
        final Map<String, ExpressionArgument<?>> externalInput = !expressions ? null : new ExternalInputBuilder()
                .requestUrl(httpServletRequest.getRequestURL().toString())
                .requestBody(request.getBody())
                .build();
        // What fills a text of the mock response in from this request: its advanced template, whose
        // text outside the tags goes through the expressions when the mock response uses them too,
        // or the expressions alone, or nothing
        final UnaryOperator<String> filled;
        if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
            final TemplateRequest templateRequest = MockTemplates.request(request.getBody(), null, null,
                    request.getHttpHeaders(), httpServletRequest.getRequestURL().toString());
            filled = text -> MockTemplates.answer(mockResponse.getName(), text, templateRequest,
                    expressions ? outside -> new TextParser().parse(outside, externalInput).orElse("") : null);
        } else if (expressions) {
            filled = text -> new TextParser().parse(text, externalInput).orElse("");
        } else {
            filled = null;
        }
        final String body = filled == null ? mockResponse.getBody() : filled.apply(mockResponse.getBody());
        // The callbacks of the mock response are filled in the same way; they are sent after the answer
        MockCallbacks.plan(httpServletRequest, mockResponse.getName(), mockResponse.getCallbacks(), filled);
        return body;
    }

    private Optional<GrpcMockResponse> getDefaultMockResponse(final GrpcMethod grpcMethod,
                                                              final List<GrpcMockResponse> mockResponses) {
        return grpcMethod.getDefaultMockResponseId()
                .filter(Predicate.not(String::isEmpty))
                .flatMap(defaultResponseId -> mockResponses.stream()
                        .filter(mockResponse -> mockResponse.getId().equals(defaultResponseId))
                        .findFirst());
    }

}
