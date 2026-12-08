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
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcEventTestBuilder;
import com.castlemock.service.mock.grpc.event.output.ReadGrpcEventOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class GrpcEventRestControllerTest {

    @Test
    @DisplayName("Get event")
    void testGetGrpcEvent() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcEventRestController controller = new GrpcEventRestController(serviceProcessor);
        final String eventId = UUID.randomUUID().toString();
        final GrpcEvent event = GrpcEventTestBuilder.builder()
                .id(eventId)
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcEventOutput.builder()
                .event(event)
                .build());

        final ResponseEntity<GrpcEvent> response = controller.getGrpcEvent(eventId);
        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(event, response.getBody());
    }

    @Test
    @DisplayName("Get event - Not found")
    void testGetGrpcEventNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final GrpcEventRestController controller = new GrpcEventRestController(serviceProcessor);
        final String eventId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadGrpcEventOutput.builder()
                .event(null)
                .build());

        final ResponseEntity<GrpcEvent> response = controller.getGrpcEvent(eventId);
        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

}
