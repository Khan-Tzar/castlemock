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
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.service.mock.grpc.project.input.IdentifyGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.IdentifyGrpcMethodOutput;

import java.util.List;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class IdentifyGrpcMethodService extends AbstractGrpcProjectService implements Service<IdentifyGrpcMethodInput, IdentifyGrpcMethodOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<IdentifyGrpcMethodOutput> process(final ServiceTask<IdentifyGrpcMethodInput> serviceTask) {
        final IdentifyGrpcMethodInput input = serviceTask.getInput();
        final GrpcProtoService protoService = this.protoServiceRepository.findWithUri(input.getProjectId(), input.getUri())
                .orElseThrow(() -> new IllegalArgumentException("Unable to find protoService with the following URI: " + input.getUri()));
        final GrpcMethod method = this.methodRepository.findWithMethodAndVersionAndIdentifier(
                        protoService.getId(), input.getHttpMethod(), input.getType(), input.getMethodIdentifier())
                .orElseThrow(() -> new IllegalArgumentException("Unable to identify GRPC method: " + input.getUri()));

        final List<GrpcMockResponse> mockResponses = this.mockResponseRepository.findWithMethodId(method.getId());

        return createServiceResult(IdentifyGrpcMethodOutput.builder()
                .projectId(input.getProjectId())
                .protoServiceId(protoService.getId())
                .methodId(method.getId())
                .method(method.toBuilder()
                        .mockResponses(mockResponses)
                        .build())
                .build());
    }


}
