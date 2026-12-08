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
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoServiceOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProtoServiceOutput;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class GrpcProtoServiceRestControllerTest {


    @Test
    @DisplayName("Get protoService")
    void testGetProtoService() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcProtoServiceRestController controller = new GrpcProtoServiceRestController(serviceProcessor);
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcProtoServiceOutput.builder()
                .protoService(protoService)
                .build());

        final ResponseEntity<GrpcProtoService> response = controller.getProtoService(projectId, protoServiceId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(protoService, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProtoServiceInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .protoServiceId(protoServiceId)
                .protoServiceId(protoServiceId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get protoService - Not found")
    void testGetProtoServiceNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcProtoServiceRestController controller = new GrpcProtoServiceRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcProtoServiceOutput.builder()
                .protoService(null)
                .build());

        final ResponseEntity<GrpcProtoService> response = controller.getProtoService(projectId, protoServiceId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadGrpcProtoServiceInput
                .builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .protoServiceId(protoServiceId)
                .protoServiceId(protoServiceId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update protoService")
    void testUpdateProtoService() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcProtoServiceRestController controller = new GrpcProtoServiceRestController(serviceProcessor);
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcProtoServiceOutput.builder()
                .protoService(protoService)
                .build());

        final ResponseEntity<GrpcProtoService> response = controller.updateProtoService(projectId, protoServiceId,
                UpdateGrpcProtoServiceRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(protoService, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update protoService - Not found")
    void testUpdateProtoServiceNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcProtoServiceRestController controller = new GrpcProtoServiceRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String protoServiceId = UUID.randomUUID().toString();
        final UpdateGrpcProtoServiceRequest request = UpdateGrpcProtoServiceRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateGrpcProtoServiceOutput.builder()
                .protoService(null)
                .build());

        final ResponseEntity<GrpcProtoService> response = controller.updateProtoService(projectId, protoServiceId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

}
