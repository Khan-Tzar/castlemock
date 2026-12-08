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
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMethodOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMethodOutput;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMethodRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMethodRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class GrpcMethodRestControllerTest {


    @Test
    @DisplayName("Get method")
    void testGetMethod() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMethodRestController controller = new GrpcMethodRestController(serviceProcessor);
        final GrpcMethod method = GrpcMethodTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcMethodOutput.builder()
                .method(method)
                .build());

        final ResponseEntity<GrpcMethod> response = controller.getMethod(projectId, protoServiceId, methodId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(method, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcMethodInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .methodId(methodId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get method - Not found")
    void testGetMethodNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMethodRestController controller = new GrpcMethodRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcMethodOutput.builder()
                .method(null)
                .build());

        final ResponseEntity<GrpcMethod> response = controller.getMethod(projectId, protoServiceId, methodId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcMethodInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .methodId(methodId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update method")
    void testUpdateMethod() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMethodRestController controller = new GrpcMethodRestController(serviceProcessor);
        final GrpcMethod method = GrpcMethodTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcMethodOutput.builder()
                .method(method)
                .build());

        final ResponseEntity<GrpcMethod> response = controller.updateMethod(projectId, protoServiceId, methodId,
                UpdateGrpcMethodRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(method, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update method - Not found")
    void testUpdateMethodNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcMethodRestController controller = new GrpcMethodRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final String methodId = UUID.randomUUID().toString();
        final UpdateGrpcMethodRequest request = UpdateGrpcMethodRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcMethodOutput.builder()
                .method(null)
                .build());

        final ResponseEntity<GrpcMethod> response = controller.updateMethod(projectId, protoServiceId,
                methodId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

}
