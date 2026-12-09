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
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import com.google.common.base.Preconditions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadGrpcProjectService extends AbstractGrpcProjectService implements Service<ReadGrpcProjectInput, ReadGrpcProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcProjectOutput> process(final ServiceTask<ReadGrpcProjectInput> serviceTask) {
        final ReadGrpcProjectInput input = serviceTask.getInput();
        final Optional<GrpcProject> project = find(input.getProjectId())
                .map(this::prepareGrpcProject);
        return createServiceResult(ReadGrpcProjectOutput.builder()
                .project(project.orElse(null))
                .build());
    }

    private GrpcProject prepareGrpcProject(final GrpcProject project) {
        final List<GrpcProtoFile> resources = this.resourceRepository.findWithProjectId(project.getId());
        final List<GrpcProtoService> protoServices = this.protoServiceRepository.findWithProjectId(project.getId())
                .stream()
                .map(protoService -> {
                    final List<GrpcMethod> methods = this.methodRepository.findWithProtoServiceId(protoService.getId());
                    final Map<GrpcMethodStatus, Integer> grpcMethodStatusCount = getGrpcMethodStatusCount(methods);
                    return protoService.toBuilder()
                            .statusCount(grpcMethodStatusCount)
                            .build();})
                .toList();

        return project.toBuilder()
                .resources(resources)
                .protoServices(protoServices)
                .build();
    }


    /**
     * Count the method statuses
     * @param grpcMethods The list of methods, which status will be counted
     * @return The result of the status count
     */
    private Map<GrpcMethodStatus, Integer> getGrpcMethodStatusCount(final List<GrpcMethod> grpcMethods){
        Preconditions.checkNotNull(grpcMethods, "The method list cannot be null");
        final Map<GrpcMethodStatus, Integer> statuses = new HashMap<>();

        for(GrpcMethodStatus grpcMethodStatus : GrpcMethodStatus.values()){
            statuses.put(grpcMethodStatus, 0);
        }
        for(GrpcMethod grpcMethod : grpcMethods){
            GrpcMethodStatus grpcMethodStatus = grpcMethod.getStatus();
            statuses.put(grpcMethodStatus, statuses.get(grpcMethodStatus)+1);
        }
        return statuses;
    }
}
