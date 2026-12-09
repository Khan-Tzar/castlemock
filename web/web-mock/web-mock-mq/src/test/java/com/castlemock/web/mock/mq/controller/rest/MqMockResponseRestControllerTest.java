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

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.service.mock.mq.project.input.DeleteMqMockResponseInput;
import com.castlemock.service.mock.mq.project.input.DuplicateMqMockResponsesInput;
import com.castlemock.service.mock.mq.project.input.ReadMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.CreateMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.DeleteMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.DuplicateMqMockResponsesOutput;
import com.castlemock.service.mock.mq.project.output.ReadMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqMockResponseOutput;
import com.castlemock.web.mock.mq.model.CreateMqMockResponseRequest;
import com.castlemock.web.mock.mq.model.CreateMqMockResponseRequestTestBuilder;
import com.castlemock.web.mock.mq.model.DuplicateMqMockResponsesRequest;
import com.castlemock.web.mock.mq.model.UpdateMqMockResponseRequest;
import com.castlemock.web.mock.mq.model.UpdateMqMockResponseRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Set;
import java.util.UUID;

class MqMockResponseRestControllerTest {


    @Test
    @DisplayName("Get mock response")
    void testGetMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.getMockResponse(projectId,
                channelId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqMockResponseInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get mock response - Not found")
    void testGetMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.getMockResponse(projectId, channelId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getPublishInterval());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqMockResponseInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete mock response")
    void testDeleteMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteMqMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.deleteMockResponse(projectId,
                channelId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteMqMockResponseInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Delete mock response - Not found")
    void testDeleteMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DeleteMqMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.deleteMockResponse(projectId,
                channelId, mockResponseId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getPublishInterval());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DeleteMqMockResponseInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(mockResponseId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update mock response")
    void testUpdateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.updateMockResponse(projectId, channelId, mockResponseId,
                UpdateMqMockResponseRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update mock response - Not found")
    void testUpdateMockResponseNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final String mockResponseId = UUID.randomUUID().toString();
        final UpdateMqMockResponseRequest request = UpdateMqMockResponseRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqMockResponseOutput.builder()
                .mockResponse(null)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.updateMockResponse(projectId,
                channelId, mockResponseId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getPublishInterval());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Create mock response")
    void testCreateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final CreateMqMockResponseRequest request = CreateMqMockResponseRequestTestBuilder.builder().build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(CreateMqMockResponseOutput.builder()
                .mockResponse(mockResponse)
                .build());

        final ResponseEntity<MqMockResponse> response = controller.createMockResponse(projectId,
                channelId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(mockResponse, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Duplicate mock response")
    void testDuplicateMockResponse() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqMockResponseRestController controller = new MqMockResponseRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final DuplicateMqMockResponsesRequest request = DuplicateMqMockResponsesRequest.builder()
                .mockResponseIds(Set.of(UUID.randomUUID().toString()))
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(DuplicateMqMockResponsesOutput.builder()
                .build());

        final ResponseEntity<Void> response = controller.duplicateMockResponse(projectId,
                channelId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(DuplicateMqMockResponsesInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseIds(request.getMockResponseIds())
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }
    
}
