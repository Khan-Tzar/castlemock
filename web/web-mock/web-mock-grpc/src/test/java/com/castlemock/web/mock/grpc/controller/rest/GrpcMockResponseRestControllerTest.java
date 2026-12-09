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
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.DuplicateGrpcMockResponsesInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.DuplicateGrpcMockResponsesOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMockResponseOutput;
import com.castlemock.web.mock.grpc.model.CreateGrpcMockResponseRequest;
import com.castlemock.web.mock.grpc.model.CreateGrpcMockResponseRequestTestBuilder;
import com.castlemock.web.mock.grpc.model.DuplicateGrpcMockResponsesRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMockResponseRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMockResponseRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Set;
import java.util.UUID;

class GrpcMockResponseRestControllerTest {


    @Test
    @DisplayName("Get mock response")
    void testGetMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.getMockResponse(projectId, protoServiceId,
                methodId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcMockResponseInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get mock response - Not found")
    void testGetMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.getMockResponse(projectId, protoServiceId, methodId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcMockResponseInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete mock response")
    void testDeleteMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteGrpcMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.deleteMockResponse(projectId, protoServiceId,
                methodId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteGrpcMockResponseInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete mock response - Not found")
    void testDeleteMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteGrpcMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.deleteMockResponse(projectId, protoServiceId,
                methodId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteGrpcMockResponseInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update mock response")
    void testUpdateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.updateMockResponse(projectId, protoServiceId, methodId, mockResponseId,
                UpdateGrpcMockResponseRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update mock response - Not found")
    void testUpdateMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();
        final UpdateGrpcMockResponseRequest request = UpdateGrpcMockResponseRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.updateMockResponse(projectId, protoServiceId,
                methodId, mockResponseId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Create mock response")
    void testCreateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final CreateGrpcMockResponseRequest request = CreateGrpcMockResponseRequestTestBuilder.builder().build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(CreateGrpcMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<GrpcMockResponse> response = controller.createMockResponse(projectId, protoServiceId,
                methodId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Duplicate mock response")
    void testDuplicateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMockResponseRestController controller = new GrpcMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final DuplicateGrpcMockResponsesRequest request = DuplicateGrpcMockResponsesRequest.builder()
                .mockResponseIds(Set.of(UUID.randomUUID().toString()))
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DuplicateGrpcMockResponsesOutput.builder()
                .build());

        final ResponseEntity<Void> response = controller.duplicateMockResponse(projectId, protoServiceId,
                methodId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DuplicateGrpcMockResponsesInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseIds(request.getMockResponseIds())
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }
    
}
