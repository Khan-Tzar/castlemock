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

package com.castlemock.web.mock.mq.controller.rest;

import com.castlemock.model.mock.mq.domain.MqBrokerType;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.service.mock.mq.project.input.UpdateMqBrokerInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqChannelsStatusInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqBrokerOutput;
import com.castlemock.web.mock.mq.model.UpdateMqBrokerRequest;
import com.castlemock.web.mock.mq.model.UpdateMqChannelStatusesRequest;
import java.util.Map;
import java.util.Set;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.mock.mq.project.input.DeleteMqProjectInput;
import com.castlemock.service.mock.mq.project.input.ExportMqProjectInput;
import com.castlemock.service.mock.mq.project.input.ReadMqProjectInput;
import com.castlemock.service.mock.mq.project.output.CreateMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.DeleteMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.ExportMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.ReadMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqProjectOutput;
import com.castlemock.web.core.model.project.CreateProjectRequest;
import com.castlemock.web.core.model.project.CreateProjectRequestTestBuilder;
import com.castlemock.web.core.model.project.UpdateProjectRequest;
import com.castlemock.web.core.model.project.UpdateProjectRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class MqProjectRestControllerTest {

    @Test
    @DisplayName("Get message queue project")
    void testGetMqProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final MqProject project = MqProjectTestBuilder.builder()
                    .id(projectId)
                    .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<MqProject> response = controller.getProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqProjectInput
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<MqProject> response = controller.getProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqProjectInput
                .builder()
                .projectId(projectId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }


    @Test
    @DisplayName("Export message queue project")
    void testExportMqProject() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String project = "<project></project>";

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ExportMqProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<String> response = controller.exportProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ExportMqProjectInput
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ExportMqProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<String> response = controller.exportProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ExportMqProjectInput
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final MqProject project = MqProjectTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteMqProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<MqProject> response = controller.deleteProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteMqProjectInput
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteMqProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<MqProject> response = controller.deleteProject(projectId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteMqProjectInput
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final MqProject project = MqProjectTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<MqProject> response = controller.updateProject(projectId,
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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final UpdateProjectRequest request = UpdateProjectRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqProjectOutput.builder()
                .project(null)
                .build());

        final ResponseEntity<MqProject> response = controller.updateProject(projectId, request);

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
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final MqProject project = MqProjectTestBuilder.build();
        final CreateProjectRequest request = CreateProjectRequestTestBuilder.builder().build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(CreateMqProjectOutput.builder()
                .project(project)
                .build());

        final ResponseEntity<MqProject> response = controller.createMqProject(request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(project, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update the status of channels")
    void testUpdateChannelStatuses() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);

        final ResponseEntity<Void> response = controller.updateChannelStatuses("project",
                UpdateMqChannelStatusesRequest.builder()
                        .channelIds(Set.of("one", "two"))
                        .status(MqChannelStatus.MOCKED)
                        .build());

        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(UpdateMqChannelsStatusInput.builder()
                .projectId("project").channelId("one").channelStatus(MqChannelStatus.MOCKED).build());
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(UpdateMqChannelsStatusInput.builder()
                .projectId("project").channelId("two").channelStatus(MqChannelStatus.MOCKED).build());
    }

    @Test
    @DisplayName("The broker is set with what the request gives; a request without a password sends none on")
    void testUpdateBroker() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final MqProjectRestController controller = new MqProjectRestController(serviceProcessor, fileManager);
        final MqProject project = MqProjectTestBuilder.builder().brokerType(MqBrokerType.ARTEMIS).brokerUrl("tcp://broker:61616").build();
        final UpdateMqBrokerInput expected = UpdateMqBrokerInput.builder()
                .projectId(project.getId())
                .brokerType(MqBrokerType.ARTEMIS)
                .brokerUrl("tcp://broker:61616")
                .brokerUser("mock")
                .build();
        Mockito.when(serviceProcessor.process(expected)).thenReturn(UpdateMqBrokerOutput.builder().project(project).build());

        final ResponseEntity<MqProject> response = controller.updateBroker(project.getId(), UpdateMqBrokerRequest.builder()
                .brokerType(MqBrokerType.ARTEMIS)
                .brokerUrl("tcp://broker:61616")
                .brokerUser("mock")
                .build());

        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertEquals(project, response.getBody());
        Assertions.assertTrue(expected.getBrokerPassword().isEmpty());
    }

    @Test
    @DisplayName("A request with a password keeps it out of every text made of the request")
    void testBrokerPasswordIsNotPrinted() {
        final UpdateMqBrokerRequest request = UpdateMqBrokerRequest.builder().brokerUrl("tcp://broker:61616").brokerPassword("s3cret").build();
        final UpdateMqBrokerInput input = UpdateMqBrokerInput.builder().projectId("project").brokerPassword("s3cret").build();
        Assertions.assertFalse(request.toString().contains("s3cret"));
        Assertions.assertFalse(input.toString().contains("s3cret"));
    }

    @Test
    @DisplayName("What cannot be done is answered with 400 and its reason")
    void testRefused() {
        final MqProjectRestController controller = new MqProjectRestController(Mockito.mock(ServiceProcessor.class), Mockito.mock(FileManager.class));
        final ResponseEntity<Map<String, String>> response = controller.refused(new IllegalArgumentException("The project has a channel with this name already"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        Assertions.assertEquals("The project has a channel with this name already", response.getBody().get("message"));
    }
}
