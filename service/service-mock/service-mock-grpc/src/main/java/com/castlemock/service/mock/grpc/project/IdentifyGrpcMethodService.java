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
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.service.mock.grpc.project.input.IdentifyGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.IdentifyGrpcMethodOutput;

import java.util.Comparator;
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
    /**
     * Finds the method a client called. Several projects can hold the same service: the
     * project the caller named is taken, and without a name the one that was created first.
     *
     * @throws IllegalArgumentException When no project has the method
     */
    @Override
    public ServiceResult<IdentifyGrpcMethodOutput> process(final ServiceTask<IdentifyGrpcMethodInput> serviceTask) {
        final IdentifyGrpcMethodInput input = serviceTask.getInput();
        final String asked = input.getProjectId().map(String::trim).filter(name -> !name.isEmpty()).orElse(null);
        final List<GrpcProject> projects = this.repository.findAll().stream()
                .filter(project -> asked == null || asked.equals(project.getId()) || asked.equalsIgnoreCase(project.getName()))
                .sorted(Comparator.comparing(GrpcProject::getCreated, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(GrpcProject::getId))
                .toList();
        for (GrpcProject project : projects) {
            final GrpcProtoService protoService = this.protoServiceRepository.findWithUri(project.getId(), input.getServiceName())
                    .orElse(null);
            if (protoService == null) {
                continue;
            }
            final GrpcMethod method = this.methodRepository.findWithName(protoService.getId(), input.getMethodName())
                    .orElse(null);
            if (method == null) {
                continue;
            }
            final List<GrpcMockResponse> mockResponses = this.mockResponseRepository.findWithMethodId(method.getId());
            return createServiceResult(IdentifyGrpcMethodOutput.builder()
                    .projectId(project.getId())
                    .protoServiceId(protoService.getId())
                    .methodId(method.getId())
                    .method(method.toBuilder()
                            .mockResponses(mockResponses)
                            .build())
                    .build());
        }
        throw new IllegalArgumentException("No gRPC project has the method " + input.getServiceName() + "/" + input.getMethodName()
                + (asked == null ? "" : " (project asked for: " + asked + ")"));
    }
}
