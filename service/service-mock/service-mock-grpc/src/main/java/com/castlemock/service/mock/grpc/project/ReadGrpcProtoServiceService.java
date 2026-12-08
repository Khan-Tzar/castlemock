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
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoServiceOutput;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadGrpcProtoServiceService extends AbstractGrpcProjectService implements Service<ReadGrpcProtoServiceInput, ReadGrpcProtoServiceOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcProtoServiceOutput> process(final ServiceTask<ReadGrpcProtoServiceInput> serviceTask) {
        final ReadGrpcProtoServiceInput input = serviceTask.getInput();
        final Optional<GrpcProtoService> result = this.protoServiceRepository.findOne(input.getProtoServiceId())
                .map(grpcProtoService -> grpcProtoService.toBuilder()
                        .methods(this.methodRepository.findWithProtoServiceId(input.getProtoServiceId())
                                .stream()
                                // The list marks the methods that cannot answer
                                .map(method -> method.toBuilder()
                                        .noEnabledMockResponse(hasNoEnabledMockResponse(method,
                                                this.mockResponseRepository.findWithMethodId(method.getId())))
                                        .build())
                                .toList())
                        .build());
        return createServiceResult(ReadGrpcProtoServiceOutput.builder()
                .protoService(result.orElse(null))
                .build());
    }
}
