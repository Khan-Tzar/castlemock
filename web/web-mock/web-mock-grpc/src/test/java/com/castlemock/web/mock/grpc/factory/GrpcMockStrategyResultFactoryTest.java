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

import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcRequestTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcJsonPathExpression;
import com.castlemock.service.mock.grpc.project.input.UpdateCurrentMockResponseSequenceIndexInput;
import com.castlemock.web.mock.grpc.converter.GrpcMockResponseConverter;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategyResult;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class GrpcMockStrategyResultFactoryTest {

    private static final String XPATH_REQUEST_BODY = """
            <grpc:Envelope xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope" xmlns:web="http://www.castlemock.com/">
               <grpc:Header/>
               <grpc:Body>
                  <web:ServiceName>
                     <web:value>Input</web:value>
                  </web:ServiceName>
               </grpc:Body>
            </grpc:Envelope>""";

    @Test
    @DisplayName("Get Response - No mocked responses")
    void testGetResponse() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .mockResponses(List.of())
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertTrue(response.getResponse().isEmpty());
        assertTrue(response.getPostServiceRequests().isEmpty());
    }

    @Test
    @DisplayName("Get Response - No enabled mocked responses")
    void testGetResponseNoEnabledMockResponses() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .mockResponses(List.of(GrpcMockResponseTestBuilder.builder()
                        .status(GrpcMockResponseStatus.DISABLED)
                        .build()))
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertTrue(response.getResponse().isEmpty());
        assertTrue(response.getPostServiceRequests().isEmpty());
    }

    @Test
    @DisplayName("Get Response - Random")
    void testGetResponseRandom() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .usingExpressions(false)
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .responseStrategy(GrpcResponseStrategy.RANDOM)
                .mockResponses(List.of(mockResponse))
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertNotNull(response.getResponse());
        assertTrue(response.getPostServiceRequests().isEmpty());
        assertTrue(response.getResponse().isPresent());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse, mockResponse.getBody()),
                response.getResponse().orElse(null));
    }

    @Test
    @DisplayName("Get Response - Sequence")
    void testGetResponseSequence() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse1 = GrpcMockResponseTestBuilder.builder()
                .id("1")
                .usingExpressions(false)
                .build();
        final GrpcMockResponse mockResponse2 = GrpcMockResponseTestBuilder.builder()
                .id("2")
                .usingExpressions(false)
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .currentResponseSequenceIndex(0)
                .responseStrategy(GrpcResponseStrategy.SEQUENCE)
                .mockResponses(List.of(mockResponse1,mockResponse2))
                .build();

        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response1 = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response1);
        assertNotNull(response1.getResponse());
        assertTrue(response1.getResponse().isPresent());
        assertEquals(1, response1.getPostServiceRequests().size());
        assertEquals(UpdateCurrentMockResponseSequenceIndexInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .currentResponseSequenceIndex(1)
                .build(), response1.getPostServiceRequests().getFirst());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse1, mockResponse1.getBody()),
                response1.getResponse().orElse(null));

        final GrpcStrategyResult response2 = factory.getResponse(request, projectId, protoServiceId, method.toBuilder()
                .currentResponseSequenceIndex(1)
                .build(), httpServletRequest);

        assertNotNull(response2);
        assertNotNull(response2.getResponse());
        assertTrue(response2.getResponse().isPresent());
        assertEquals(1, response1.getPostServiceRequests().size());
        assertEquals(UpdateCurrentMockResponseSequenceIndexInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .currentResponseSequenceIndex(2)
                .build(), response2.getPostServiceRequests().getFirst());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse2, mockResponse2.getBody()),
                response2.getResponse().orElse(null));
    }

    @Test
    @DisplayName("Get Response - Sequence - Index too high")
    void testGetResponseSequenceIndexTooHigh() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .usingExpressions(false)
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .currentResponseSequenceIndex(1)
                .responseStrategy(GrpcResponseStrategy.SEQUENCE)
                .mockResponses(List.of(mockResponse))
                .build();

        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response1 = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response1);
        assertNotNull(response1.getResponse());
        assertTrue(response1.getResponse().isPresent());
        assertEquals(1, response1.getPostServiceRequests().size());
        assertEquals(UpdateCurrentMockResponseSequenceIndexInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .currentResponseSequenceIndex(1)
                .build(), response1.getPostServiceRequests().getFirst());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse, mockResponse.getBody()),
                response1.getResponse().orElse(null));
    }

    @Test
    @DisplayName("Get Response - XPath no match")
    void testGetResponseXPathNoMatch() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .usingExpressions(false)
                .jsonPathExpressions(List.of())
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .responseStrategy(GrpcResponseStrategy.JSON_PATH)
                .mockResponses(List.of(mockResponse))
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertNotNull(response.getResponse());
        assertTrue(response.getPostServiceRequests().isEmpty());
        assertTrue(response.getResponse().isEmpty());
    }

    @Test
    @DisplayName("Get Response - XPath no match - Default response")
    void testGetResponseXPathNoMatchDefaultResponse() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .id("1")
                .usingExpressions(false)
                .jsonPathExpressions(List.of())
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .responseStrategy(GrpcResponseStrategy.JSON_PATH)
                .mockResponses(List.of(mockResponse))
                .defaultMockResponseId("1")
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertNotNull(response.getResponse());
        assertTrue(response.getPostServiceRequests().isEmpty());
        assertTrue(response.getResponse().isPresent());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse, mockResponse.getBody()),
                response.getResponse().orElse(null));
    }

    @Test
    @DisplayName("Get Response - XPath match")
    void testGetResponseXPathMatch() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.builder()
                .body(XPATH_REQUEST_BODY)
                .build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .usingExpressions(false)
                .jsonPathExpressions(List.of(GrpcJsonPathExpression.builder()
                        .expression("//ServiceName/value[text()='Input']")
                        .build()))
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .responseStrategy(GrpcResponseStrategy.JSON_PATH)
                .mockResponses(List.of(mockResponse))
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertNotNull(response.getResponse());
        assertTrue(response.getPostServiceRequests().isEmpty());
        assertTrue(response.getResponse().isPresent());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse, mockResponse.getBody()),
                response.getResponse().orElse(null));
    }

    @Test
    @DisplayName("Get Response - Using expression")
    void testGetResponseUsingExpression() {
        final GrpcMockStrategyResultFactory factory = new GrpcMockStrategyResultFactory();

        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder()
                .usingExpressions(true)
                .build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .responseStrategy(GrpcResponseStrategy.RANDOM)
                .mockResponses(List.of(mockResponse))
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer("http://localhost:8080"));

        final GrpcStrategyResult response = factory.getResponse(request, projectId, protoServiceId, method, httpServletRequest);

        assertNotNull(response);
        assertNotNull(response.getResponse());
        assertTrue(response.getPostServiceRequests().isEmpty());
        assertTrue(response.getResponse().isPresent());
        assertEquals(GrpcMockResponseConverter.toGrpcResponse(mockResponse, mockResponse.getBody()),
                response.getResponse().orElse(null));
    }

}
