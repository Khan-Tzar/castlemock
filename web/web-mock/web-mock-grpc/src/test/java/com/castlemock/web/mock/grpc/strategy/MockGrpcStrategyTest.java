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

package com.castlemock.web.mock.grpc.strategy;

import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcRequestTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.model.mock.grpc.domain.GrpcResponseTestBuilder;
import com.castlemock.web.mock.grpc.factory.GrpcMockStrategyResultFactory;
import com.castlemock.web.mock.grpc.stategy.MockGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategyResult;
import com.castlemock.web.mock.grpc.utility.GrpcClient;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

class MockGrpcStrategyTest {

    @Test
    @DisplayName("Process - Mock")
    void testProcess() {
        final GrpcClient grpcClient = Mockito.mock(GrpcClient.class);
        final GrpcMockStrategyResultFactory mockStrategyResultFactory = Mockito.mock(GrpcMockStrategyResultFactory.class);
        final MockGrpcStrategy strategy = new MockGrpcStrategy(grpcClient, mockStrategyResultFactory);

        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final GrpcMethod method = GrpcMethodTestBuilder.build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcResponse mockResponse = GrpcResponseTestBuilder.build();

        Mockito.when(mockStrategyResultFactory.getResponse(any(), any(), any(), any(), any()))
                .thenReturn(GrpcStrategyResult.builder()
                        .response(mockResponse)
                        .build());

        final GrpcStrategyResult result = strategy.process(request, projectId, protoServiceId, method, httpServletRequest);

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getResponse().isPresent());
        Assertions.assertTrue(result.getPostServiceRequests().isEmpty());

        final GrpcResponse response = result.getResponse().orElse(null);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(mockResponse, response);

        Mockito.verify(mockStrategyResultFactory, Mockito.times(1))
                .getResponse(eq(request), eq(projectId), eq(protoServiceId), eq(method), eq(httpServletRequest));
        Mockito.verifyNoMoreInteractions(mockStrategyResultFactory);
        Mockito.verifyNoInteractions(grpcClient);
    }

    @Test
    @DisplayName("Process - No mock, forward request")
    void testProcessNoMockForward() {
        final GrpcClient grpcClient = Mockito.mock(GrpcClient.class);
        final GrpcMockStrategyResultFactory mockStrategyResultFactory = Mockito.mock(GrpcMockStrategyResultFactory.class);
        final MockGrpcStrategy strategy = new MockGrpcStrategy(grpcClient, mockStrategyResultFactory);

        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .automaticForward(true)
                .forwardedEndpoint("localhost")
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        final GrpcResponse grpcClientResponse = GrpcResponseTestBuilder.builder()
                .httpStatusCode(200)
                .build();

        Mockito.when(grpcClient.getResponse(Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(grpcClientResponse));
        Mockito.when(mockStrategyResultFactory.getResponse(any(), any(), any(), any(), any()))
                .thenReturn(GrpcStrategyResult.builder()
                        .response(null)
                        .build());

        final GrpcStrategyResult result = strategy.process(request, projectId, protoServiceId, method, httpServletRequest);

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getResponse().isPresent());
        Assertions.assertTrue(result.getPostServiceRequests().isEmpty());

        final GrpcResponse response = result.getResponse().orElse(null);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(grpcClientResponse, response);

        Mockito.verify(grpcClient, Mockito.times(1)).getResponse(eq(request), eq(method));
        Mockito.verify(mockStrategyResultFactory, Mockito.times(1))
                .getResponse(eq(request), eq(projectId), eq(protoServiceId), eq(method), eq(httpServletRequest));
        Mockito.verifyNoMoreInteractions(grpcClient, mockStrategyResultFactory);
    }

    @Test
    @DisplayName("Process - No mock and not automatic forwarding")
    void testProcessNoMockAndNotAutomaticForwarding() {
        final GrpcClient grpcClient = Mockito.mock(GrpcClient.class);
        final GrpcMockStrategyResultFactory mockStrategyResultFactory = Mockito.mock(GrpcMockStrategyResultFactory.class);
        final MockGrpcStrategy strategy = new MockGrpcStrategy(grpcClient, mockStrategyResultFactory);

        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .automaticForward(false)
                .forwardedEndpoint("localhost")
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        Mockito.when(mockStrategyResultFactory.getResponse(any(), any(), any(), any(), any()))
                .thenReturn(GrpcStrategyResult.builder()
                        .response(null)
                        .build());

        final GrpcStrategyResult result = strategy.process(request, projectId, protoServiceId, method, httpServletRequest);

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getResponse().isEmpty());
        Assertions.assertTrue(result.getPostServiceRequests().isEmpty());

        Mockito.verify(mockStrategyResultFactory, Mockito.times(1))
                .getResponse(eq(request), eq(projectId), eq(protoServiceId), eq(method), eq(httpServletRequest));
        Mockito.verifyNoMoreInteractions(mockStrategyResultFactory);
        Mockito.verifyNoInteractions(grpcClient);
    }

    @Test
    @DisplayName("Process - No mock and no forwarding address")
    void testProcessNoMockAndNoForwardingAddress() {
        final GrpcClient grpcClient = Mockito.mock(GrpcClient.class);
        final GrpcMockStrategyResultFactory mockStrategyResultFactory = Mockito.mock(GrpcMockStrategyResultFactory.class);
        final MockGrpcStrategy strategy = new MockGrpcStrategy(grpcClient, mockStrategyResultFactory);

        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcRequest request = GrpcRequestTestBuilder.build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .automaticForward(true)
                .forwardedEndpoint(null)
                .build();
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);

        Mockito.when(mockStrategyResultFactory.getResponse(any(), any(), any(), any(), any()))
                .thenReturn(GrpcStrategyResult.builder()
                        .response(null)
                        .build());

        final GrpcStrategyResult result = strategy.process(request, projectId, protoServiceId, method, httpServletRequest);

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getResponse().isEmpty());
        Assertions.assertTrue(result.getPostServiceRequests().isEmpty());

        Mockito.verify(mockStrategyResultFactory, Mockito.times(1))
                .getResponse(eq(request), eq(projectId), eq(protoServiceId), eq(method), eq(httpServletRequest));
        Mockito.verifyNoMoreInteractions(mockStrategyResultFactory);
        Mockito.verifyNoInteractions(grpcClient);
    }

}
