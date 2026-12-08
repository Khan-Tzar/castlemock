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

package com.castlemock.web.mock.grpc.stategy;

import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.web.mock.grpc.utility.GrpcClient;
import com.castlemock.web.mock.grpc.factory.GrpcMockStrategyResultFactory;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Objects;
import java.util.Optional;

public final class MockGrpcStrategy implements GrpcStrategy {

    private final GrpcClient grpcClient;
    private final GrpcMockStrategyResultFactory grpcMockStrategyResultFactory;

    public MockGrpcStrategy(final GrpcClient grpcClient,
                            final GrpcMockStrategyResultFactory grpcMockStrategyResultFactory) {
        this.grpcClient = Objects.requireNonNull(grpcClient, "grpcClient");
        this.grpcMockStrategyResultFactory = Objects.requireNonNull(grpcMockStrategyResultFactory, "grpcResponseStrategyManager");
    }

    @Override
    public GrpcStrategyResult process(final GrpcRequest request, final String projectId,
                                final String protoServiceId, final GrpcMethod method,
                                final HttpServletRequest httpServletRequest) {
        final GrpcStrategyResult result = this.grpcMockStrategyResultFactory.getResponse(request, projectId,
                protoServiceId, method, httpServletRequest);

        if(result.getResponse().isEmpty()) {
            if (method.getAutomaticForward().orElse(false) && method.getForwardedEndpoint().isPresent()) {
                final Optional<GrpcResponse> response = this.grpcClient.getResponse(request, method);
                return GrpcStrategyResult.builder()
                        .response(response.orElse(null))
                        .build();
            }
        }

        return result;
    }

}
