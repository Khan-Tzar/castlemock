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

package com.castlemock.service.mock.grpc.event;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcEventTestBuilder;
import com.castlemock.repository.grpc.event.GrpcEventRepository;
import com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.CreateGrpcEventOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.Spy;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class CreateGrpcEventServiceTest {


    @Mock
    private GrpcEventRepository repository;

    @InjectMocks
    private CreateGrpcEventService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(service, "grpcMaxEventCount", 5);
    }

    @Test
    public void testProcess(){
        final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
        Mockito.when(repository.save(Mockito.any(GrpcEvent.class))).thenReturn(grpcEvent);
        Mockito.when(repository.count()).thenReturn(0);

        final CreateGrpcEventInput input = CreateGrpcEventInput.builder().grpcEvent(grpcEvent).build();
        final ServiceTask<CreateGrpcEventInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<CreateGrpcEventOutput> serviceResult = service.process(serviceTask);
        final CreateGrpcEventOutput createRestApplicationOutput = serviceResult.getOutput();
        final GrpcEvent returnedGrpcEvent = createRestApplicationOutput.getCreatedGrpcEvent();

        Mockito.verify(repository, Mockito.times(0)).deleteOldestEvent();
        Mockito.verify(repository, Mockito.times(1)).save(grpcEvent);

        Assertions.assertEquals(grpcEvent.getMethodId(), returnedGrpcEvent.getMethodId());
        Assertions.assertEquals(grpcEvent.getProtoServiceId(), returnedGrpcEvent.getProtoServiceId());
        Assertions.assertEquals(grpcEvent.getProjectId(), returnedGrpcEvent.getProjectId());
    }

    @Test
    public void testMaxCountReached(){
        final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
        Mockito.when(repository.save(Mockito.any(GrpcEvent.class))).thenReturn(grpcEvent);
        Mockito.when(repository.count()).thenReturn(6);

        final CreateGrpcEventInput input = CreateGrpcEventInput.builder().grpcEvent(grpcEvent).build();
        final ServiceTask<CreateGrpcEventInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<CreateGrpcEventOutput> serviceResult = service.process(serviceTask);
        final CreateGrpcEventOutput createRestApplicationOutput = serviceResult.getOutput();
        final GrpcEvent returnedGrpcEvent = createRestApplicationOutput.getCreatedGrpcEvent();

        Mockito.verify(repository, Mockito.times(1)).deleteOldestEvent();
        Mockito.verify(repository, Mockito.times(1)).save(grpcEvent);

        Assertions.assertEquals(grpcEvent.getMethodId(), returnedGrpcEvent.getMethodId());
        Assertions.assertEquals(grpcEvent.getProtoServiceId(), returnedGrpcEvent.getProtoServiceId());
        Assertions.assertEquals(grpcEvent.getProjectId(), returnedGrpcEvent.getProjectId());
    }

}
