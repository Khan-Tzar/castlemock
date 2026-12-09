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

import com.castlemock.model.core.project.Project;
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
import com.castlemock.service.mock.grpc.project.input.ImportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ImportGrpcProjectOutput;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ImportGrpcProjectService extends AbstractGrpcProjectService implements Service<ImportGrpcProjectInput, ImportGrpcProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    @SuppressWarnings("deprecation")
    public ServiceResult<ImportGrpcProjectOutput> process(final ServiceTask<ImportGrpcProjectInput> serviceTask) {
        final ImportGrpcProjectInput input = serviceTask.getInput();

        final GrpcExportContainer exportContainer = ExportContainerSerializer.deserialize(input.getProjectRaw(), GrpcExportContainer.class);
        final GrpcProject imported = exportContainer.getProject();
        // The owner comes with the file; a file without one gets the team of the user who imports.
        // The edit setting comes with it only for an administrator and for the owner team itself.
        final String ownerTeam = imported.getOwnerTeam().orElse(Project.cleanTeam(input.getImporterTeam()));
        final GrpcProject project = imported.toBuilder()
                .ownerTeam(ownerTeam)
                .ownerOnly(imported.isOwnerOnly() && (input.isImporterAdmin()
                        || (ownerTeam != null && ownerTeam.equalsIgnoreCase(Project.cleanTeam(input.getImporterTeam())))))
                .build();

        if(this.repository.exists(project.getId())){
            throw new IllegalArgumentException("A project with the following key already exists: " + project.getId());
        }

        this.repository.save(project);

        for(GrpcProtoService protoService : exportContainer.getProtoServices()){
            if(this.protoServiceRepository.exists(protoService.getId())){
                throw new IllegalArgumentException("A protoService with the following key already exists: " + protoService.getId());
            }

            this.protoServiceRepository.save(protoService);
        }

        for(GrpcProtoFile resource : exportContainer.getResources()){
            if(this.resourceRepository.exists(resource.getId())){
                throw new IllegalArgumentException("A resource with the following key already exists: " + resource.getId());
            }

            this.resourceRepository.saveGrpcProtoFile(resource, resource.getContent().orElse(null));
        }

        for(GrpcMethod method : exportContainer.getMethods()){
            if(this.methodRepository.exists(method.getId())){
                throw new IllegalArgumentException("An method with the following key already exists: " + method.getId());
            }

            this.methodRepository.save(method.toBuilder()
                    .currentResponseSequenceIndex(0)
                    .build());
        }

        for(GrpcMockResponse mockResponse : exportContainer.getMockResponses()){
            if(this.mockResponseRepository.exists(mockResponse.getId())){
                throw new IllegalArgumentException("A mocked response with the following key already exists: " + mockResponse.getId());
            }

            this.mockResponseRepository.save(mockResponse);
        }

        return createServiceResult(ImportGrpcProjectOutput.builder()
                .project(project)
                .build());
    }
}
