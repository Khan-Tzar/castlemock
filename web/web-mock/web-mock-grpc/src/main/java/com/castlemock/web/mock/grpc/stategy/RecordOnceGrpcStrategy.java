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

import com.castlemock.model.core.Input;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodsStatusInput;
import com.castlemock.web.mock.grpc.utility.GrpcClient;
import com.castlemock.web.mock.grpc.converter.GrpcResponseConverter;
import com.castlemock.web.mock.grpc.factory.GrpcMockStrategyResultFactory;
import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class RecordOnceGrpcStrategy implements GrpcStrategy {

    private static final int ERROR_CODE = 500;
    private final GrpcClient grpcHttpClient;
    private final GrpcMockStrategyResultFactory grpcMockStrategyResultFactory;

    public RecordOnceGrpcStrategy(final GrpcClient grpcHttpClient,
                                  final GrpcMockStrategyResultFactory grpcMockStrategyResultFactory) {
        this.grpcHttpClient = Objects.requireNonNull(grpcHttpClient, "grpcHttpClient");
        this.grpcMockStrategyResultFactory = Objects.requireNonNull(grpcMockStrategyResultFactory, "grpcResponseStrategyManager");
    }

    @Override
    public GrpcStrategyResult process(final GrpcRequest request, final String projectId, final String protoServiceId,
                                         final GrpcMethod method, final HttpServletRequest httpServletRequest) {
        final Optional<GrpcResponse> optionalResponse = grpcHttpClient.getResponse(request, method);
        final List<Input> postServiceRequests = new ArrayList<>();

        if (optionalResponse.isPresent()) {
            final GrpcResponse response = optionalResponse.get();
            if (response.getHttpStatusCode() >= ERROR_CODE && method.getMockOnFailure().orElse(false)) {
                return this.grpcMockStrategyResultFactory.getResponse(request, projectId,
                        protoServiceId, method, httpServletRequest);
            } else {
                postServiceRequests.add(GrpcResponseConverter.toCreateGrpcMockResponseInput(response,
                        projectId, protoServiceId, method));
                postServiceRequests.add(UpdateGrpcMethodsStatusInput.builder()
                        .projectId(projectId)
                        .protoServiceId(protoServiceId)
                        .methodId(method.getId())
                        .methodStatus(GrpcMethodStatus.MOCKED)
                        .build());
            }
        }

        return GrpcStrategyResult.builder()
                .response(optionalResponse.orElse(null))
                .postServiceRequests(postServiceRequests)
                .build();
    }
}
