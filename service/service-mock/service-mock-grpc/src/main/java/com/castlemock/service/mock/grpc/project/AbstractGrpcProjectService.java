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

import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.core.AbstractService;
import com.google.common.base.Preconditions;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public abstract class AbstractGrpcProjectService extends AbstractService<GrpcProject, String, GrpcProjectRepository> {

    @Autowired
    protected GrpcProtoServiceRepository protoServiceRepository;
    @Autowired
    protected GrpcMethodRepository methodRepository;
    @Autowired
    protected GrpcMockResponseRepository mockResponseRepository;
    @Autowired
    protected GrpcProtoFileRepository resourceRepository;

    protected Optional<GrpcProject> deleteProject(final String projectId){
        final List<GrpcProtoService> protoServices = this.protoServiceRepository.findWithProjectId(projectId);
        final List<GrpcProtoFile> resources = this.resourceRepository.findWithProjectId(projectId);
        protoServices.forEach(protoService -> this.deleteProtoService(protoService.getId()));
        resources.forEach(resource -> this.deleteResource(resource.getId()));

        return this.repository.delete(projectId);
    }

    protected Optional<GrpcProtoService> deleteProtoService(final String protoServiceId){
        final List<GrpcMethod> methods = this.methodRepository.findWithProtoServiceId(protoServiceId);
        methods.forEach(method -> this.deleteMethod(method.getId()));

        return this.protoServiceRepository.delete(protoServiceId);
    }

    protected Optional<GrpcMethod> deleteMethod(final String methodId){
        final List<GrpcMockResponse> responses = this.mockResponseRepository.findWithMethodId(methodId);
        responses.forEach(response -> this.deleteMockResponse(response.getId()));

        return this.methodRepository.delete(methodId);
    }

    protected Optional<GrpcMockResponse> deleteMockResponse(final String mockReponseId){
        return this.mockResponseRepository.delete(mockReponseId);
    }

    protected Optional<GrpcProtoFile> deleteResource(final String resourceId){
        return this.resourceRepository.delete(resourceId);
    }


    /**
     * The save method saves a project to the database
     * @param project Project that will be saved to the database
     * @return The saved project
     */
    @Override
    public GrpcProject save(final GrpcProject project){
        Preconditions.checkNotNull(project, "Project cannot be null");
        Preconditions.checkArgument(!project.getName().isEmpty(), "Invalid project name. Project name cannot be empty");
        final GrpcProject projectInDatebase = repository.findGrpcProjectWithName(project.getName())
                        .orElse(null);
        Preconditions.checkArgument(projectInDatebase == null, "Project name is already taken");
        return super.save(project.toBuilder()
                .updated(new Date())
                .created(new Date()).build());
    }

    /**
     * Updates a project with new information
     * @param grpcProjectId The id of the project that will be updated
     * @param updatedProject The updated version of the project
     * @return The updated version project
     */
    @Override
    public Optional<GrpcProject> update(final String grpcProjectId, final GrpcProject updatedProject){
        Preconditions.checkNotNull(grpcProjectId, "Project id be null");
        Preconditions.checkNotNull(updatedProject, "Project cannot be null");
        Preconditions.checkArgument(!updatedProject.getName().isEmpty(), "Invalid project name. Project name cannot be empty");
        final GrpcProject projectWithName = repository.findGrpcProjectWithName(updatedProject.getName())
                .orElse(null);
        Preconditions.checkArgument(projectWithName == null || projectWithName.getId().equals(grpcProjectId), "Project name is already taken");
        return find(grpcProjectId)
                .map(project -> super.save(project.toBuilder()
                        .name(updatedProject.getName())
                        .description(updatedProject.getDescription().orElse(null))
                        .ownerTeam(updatedProject.getOwnerTeam().orElse(null))
                        .ownerOnly(updatedProject.isOwnerOnly())
                        .build()));
    }


    /**
     * A mocked method answers with one of its enabled mock responses; the default response
     * is chosen among the enabled ones as well. Without an enabled response a request for the
     * method cannot be answered, unless the method forwards what it cannot answer.
     *
     * @return True when the method is mocked and a request for it cannot be answered
     */
    protected static boolean hasNoEnabledMockResponse(final GrpcMethod method,
                                                      final List<GrpcMockResponse> mockResponses) {
        if (!GrpcMethodStatus.MOCKED.equals(method.getStatus())) {
            return false;
        }
        if (method.getAutomaticForward().orElse(false) && method.getForwardedEndpoint().isPresent()) {
            return false;
        }
        return mockResponses.stream()
                .noneMatch(mockResponse -> GrpcMockResponseStatus.ENABLED.equals(mockResponse.getStatus()));
    }

}
