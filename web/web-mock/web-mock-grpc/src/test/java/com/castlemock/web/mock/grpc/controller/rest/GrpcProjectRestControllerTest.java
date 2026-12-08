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

package com.castlemock.web.mock.grpc.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ExportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServicesForwardedEndpointInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServicesStatusInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.ExportGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProjectOutput;
import com.castlemock.web.core.model.project.CreateProjectRequest;
import com.castlemock.web.core.model.project.CreateProjectRequestTestBuilder;
import com.castlemock.web.core.model.project.UpdateProjectRequest;
import com.castlemock.web.core.model.project.UpdateProjectRequestTestBuilder;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceForwardedEndpointsRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceStatusesRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Set;
import java.util.UUID;

class GrpcProjectRestControllerTest {

    @Test
    @DisplayName("Get GRPC project")
    void testGetGrpcProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final GrpcProject project = GrpcProjectTestBuilder.builder()
                    .id(projectId)
                    .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<GrpcProject> response = controller.getProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get project - Not found")
    void testGetProjectNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<GrpcProject> response = controller.getProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }


    @Test
    @DisplayName("Export GRPC project")
    void testExportGrpcProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String project = "<project></project>";

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ExportGrpcProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<String> response = controller.exportProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ExportGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Export project - Not found")
    void testExportProjectNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ExportGrpcProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<String> response = controller.exportProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ExportGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete project")
    void testDeleteProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final GrpcProject project = GrpcProjectTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteGrpcProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<GrpcProject> response = controller.deleteProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete project - Not found")
    void testDeleteProjectNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteGrpcProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<GrpcProject> response = controller.deleteProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteGrpcProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update project")
    void testUpdateProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final GrpcProject project = GrpcProjectTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<GrpcProject> response = controller.updateProject(projectId,
                UpdateProjectRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update project - Not found")
    void testUpdateProjectNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final UpdateProjectRequest request = UpdateProjectRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<GrpcProject> response = controller.updateProject(projectId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Create project")
    void testCreateProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final GrpcProject project = GrpcProjectTestBuilder.build();
        final CreateProjectRequest request = CreateProjectRequestTestBuilder.builder().build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(CreateGrpcProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<GrpcProject> response = controller.createGrpcProject(request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update applications statuses")
    void testUpdateApplicationStatuses() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final GrpcMethodStatus methodStatus = GrpcMethodStatus.MOCKED;

        final ResponseEntity<Void> response = controller.updateProtoServiceStatuses(projectId,
                UpdateGrpcProtoServiceStatusesRequest.builder()
                        .protoServiceIds(Set.of(protoServiceId))
                        .status(methodStatus)
                        .build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(UpdateGrpcProtoServicesStatusInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodStatus(methodStatus)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update forward address")
    void testUpdateApplicationForwardAddress() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProjectRestController controller = new GrpcProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String forwardedEndpoint = "/forward";

        final ResponseEntity<Void> response = controller.updateProtoServiceForwardedEndpoints(projectId,
                UpdateGrpcProtoServiceForwardedEndpointsRequest.builder()
                        .protoServiceIds(Set.of(protoServiceId))
                        .forwardedEndpoint(forwardedEndpoint)
                        .build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(UpdateGrpcProtoServicesForwardedEndpointInput
                .builder()
                .projectId(projectId)
                .protoServiceIds(Set.of(protoServiceId))
                .forwardedEndpoint(forwardedEndpoint)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }
}
