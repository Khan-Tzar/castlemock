/*
 * Copyright 2016 Karl Dahlgren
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

package com.castlemock.service.mock.grpc.event;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcEventTestBuilder;
import com.castlemock.repository.grpc.event.GrpcEventRepository;
import com.castlemock.service.mock.grpc.event.input.ReadGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.ReadGrpcEventOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.4
 */
public class ReadGrpcEventServiceTest {

    @Mock
    private GrpcEventRepository repository;

    @InjectMocks
    private ReadGrpcEventService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
        Mockito.when(repository.findOne(grpcEvent.getId())).thenReturn(Optional.of(grpcEvent));

        final ReadGrpcEventInput input = ReadGrpcEventInput.builder()
                .grpcEventId(grpcEvent.getId())
                .build();
        final ServiceTask<ReadGrpcEventInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<ReadGrpcEventOutput> serviceResult = service.process(serviceTask);
        final ReadGrpcEventOutput output = serviceResult.getOutput();
        final GrpcEvent returnedGrpcEvent = output.getEvent()
                        .orElse(null);

        Assertions.assertNotNull(returnedGrpcEvent);
        Assertions.assertEquals(grpcEvent.getId(), returnedGrpcEvent.getId());
        Assertions.assertEquals(grpcEvent.getMethodId(), returnedGrpcEvent.getMethodId());
        Assertions.assertEquals(grpcEvent.getProtoServiceId(), returnedGrpcEvent.getProtoServiceId());
        Assertions.assertEquals(grpcEvent.getProjectId(), returnedGrpcEvent.getProjectId());
    }
}
