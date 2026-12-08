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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMethodOutput;

import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadGrpcMethodService extends AbstractGrpcProjectService implements Service<ReadGrpcMethodInput, ReadGrpcMethodOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcMethodOutput> process(final ServiceTask<ReadGrpcMethodInput> serviceTask) {
        final ReadGrpcMethodInput input = serviceTask.getInput();
        final Optional<GrpcMethod> grpcMethod = this.methodRepository.findOne(input.getMethodId())
                .map(this::prepareGrpcMethod);
        return createServiceResult(ReadGrpcMethodOutput.builder()
                .method(grpcMethod.orElse(null))
                .build());
    }

    private GrpcMethod prepareGrpcMethod(final GrpcMethod grpcMethod) {
        final List<GrpcMockResponse> mockResponses = this.mockResponseRepository.findWithMethodId(grpcMethod.getId());
        return grpcMethod.toBuilder()
                .mockResponses(mockResponses)
                .noEnabledMockResponse(hasNoEnabledMockResponse(grpcMethod, mockResponses))
                .defaultResponseName(grpcMethod.getDefaultMockResponseId()
                        .flatMap(defaultMockResponseId -> mockResponses.stream()
                                .filter(mockResponse -> mockResponse.getId().equals(defaultMockResponseId))
                                .findFirst())
                        .map(GrpcMockResponse::getName)
                        .orElse(null))
                .build();
    }
}
