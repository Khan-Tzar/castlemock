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
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.mock.grpc.project.input.LoadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.output.LoadGrpcProtoFileOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoFileOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class GrpcProtoFileRestControllerTest {

    @Test
    @DisplayName("Get resource")
    void testGetResource() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProtoFileRestController controller = new GrpcProtoFileRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String resourceId = UUID.randomUUID().toString();
        final String content = "<resource></resource>";
        final GrpcProtoFile resource = GrpcProtoFileTestBuilder.builder()
                        .projectId(projectId)
                        .id(resourceId)
                        .content(content)
                        .build();

        Mockito.when(serviceProcessor.process(Mockito.eq(ReadGrpcProtoFileInput
                .builder()
                        .projectId(projectId)
                        .resourceId(resourceId)
                        .build())))
                .thenReturn(ReadGrpcProtoFileOutput.builder()
                .resource(resource)
                .build());
        Mockito.when(serviceProcessor.process(LoadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build())).thenReturn(LoadGrpcProtoFileOutput.builder()
                .resource(content)
                .build());

        final ResponseEntity<GrpcProtoFile> response = controller.getResource(projectId, resourceId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(resource, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build());
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(LoadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get resource - Not found")
    void testGetResourceNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProtoFileRestController controller = new GrpcProtoFileRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String resourceId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcProtoFileOutput.builder()
                .resource(null)
                .build());

        final ResponseEntity<GrpcProtoFile> response = controller.getResource(projectId, resourceId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get resource - Not found content")
    void testGetResourceContentNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final FileManager fileManager = Mockito.mock(FileManager.class);
        final GrpcProtoFileRestController controller = new GrpcProtoFileRestController(serviceProcessor, fileManager);
        final String projectId = UUID.randomUUID().toString();
        final String resourceId = UUID.randomUUID().toString();
        final GrpcProtoFile resource = GrpcProtoFileTestBuilder.builder()
                .projectId(projectId)
                .id(resourceId)
                .build();

        Mockito.when(serviceProcessor.process(Mockito.eq(ReadGrpcProtoFileInput
                        .builder()
                        .projectId(projectId)
                        .resourceId(resourceId)
                        .build())))
                .thenReturn(ReadGrpcProtoFileOutput.builder()
                        .resource(resource)
                        .build());
        Mockito.when(serviceProcessor.process(LoadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build())).thenReturn(LoadGrpcProtoFileOutput.builder()
                .resource(null)
                .build());

        final ResponseEntity<GrpcProtoFile> response = controller.getResource(projectId, resourceId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build());
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(LoadGrpcProtoFileInput
                .builder()
                .projectId(projectId)
                .resourceId(resourceId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }
    
}
