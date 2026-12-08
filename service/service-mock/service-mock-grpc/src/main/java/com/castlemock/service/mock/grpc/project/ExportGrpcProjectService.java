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
import com.castlemock.model.core.utility.serializer.ExportContainerSerializer;
import com.castlemock.model.mock.grpc.GrpcExportContainer;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.service.mock.grpc.project.input.ExportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ExportGrpcProjectOutput;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ExportGrpcProjectService extends AbstractGrpcProjectService implements Service<ExportGrpcProjectInput, ExportGrpcProjectOutput> {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExportGrpcProjectService.class);

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ExportGrpcProjectOutput> process(final ServiceTask<ExportGrpcProjectInput> serviceTask) {
        final ExportGrpcProjectInput input = serviceTask.getInput();
        final List<String> leftOut = new ArrayList<>();
        final Optional<String> serialized = repository.findOne(input.getProjectId())
                .map(project -> exportProject(project, input.isLeaveOutMissing() ? leftOut : null));

        return createServiceResult(ExportGrpcProjectOutput.builder()
                .project(serialized.orElse(null))
                .leftOut(leftOut)
                .build());
    }

    /**
     * @param leftOut where a resource whose file cannot be read is named and left out; null when
     *                such a resource stops the export
     */
    private String exportProject(final GrpcProject grpcProject, final List<String> leftOut) {
        final List<GrpcProtoService> protoServices = this.protoServiceRepository.findWithProjectId(grpcProject.getId());
        final List<GrpcProtoFile> resources = new ArrayList<>();
        for (final GrpcProtoFile resource : this.resourceRepository.findWithProjectId(grpcProject.getId())) {
            final String content;
            try {
                content = this.resourceRepository.loadGrpcProtoFile(resource.getId());
            } catch (RuntimeException exception) {
                if (leftOut == null) {
                    throw exception;
                }
                final String reason = "The " + resource.getType() + " resource " + resource.getName() + " (" + resource.getId()
                        + ") of the GRPC project " + grpcProject.getName() + " (" + grpcProject.getId()
                        + ") is left out: " + exception.getMessage();
                LOGGER.warn(reason);
                leftOut.add(reason);
                continue;
            }
            resources.add(resource.toBuilder().content(content).build());
        }
        final List<GrpcMethod> methods = new ArrayList<>();
        final List<GrpcMockResponse> mockResponses = new ArrayList<>();

        for(GrpcProtoService protoService : protoServices){
            List<GrpcMethod> tempMethods = this.methodRepository.findWithProtoServiceId(protoService.getId());
            methods.addAll(tempMethods);

            for(GrpcMethod tempMethod : tempMethods){
                List<GrpcMockResponse> tempMockResponses = this.mockResponseRepository.findWithMethodId(tempMethod.getId());
                mockResponses.addAll(tempMockResponses);
            }
        }

        final GrpcExportContainer exportContainer = GrpcExportContainer.builder()
                .project(grpcProject)
                .protoServices(protoServices)
                .resources(resources)
                .methods(methods)
                .mockResponses(mockResponses)
                .build();

        return ExportContainerSerializer.serialize(exportContainer);
    }

}
