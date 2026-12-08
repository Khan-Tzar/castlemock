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
import com.castlemock.service.mock.grpc.event.input.ReadGrpcEventsByMethodIdInput;
import com.castlemock.service.mock.grpc.event.output.ReadGrpcEventsByMethodIdOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.Spy;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Karl Dahlgren
 * @since 1.4
 */
public class ReadGrpcEventsByMethodIdServiceTest {



    @Mock
    private GrpcEventRepository repository;

    @InjectMocks
    private ReadGrpcEventsByMethodIdService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final List<GrpcEvent> grpcEvents = new ArrayList<>();
        for(int index = 0; index < 2; index++){
            final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder()
                    .methodId("MethodId")
                    .build();
            grpcEvents.add(grpcEvent);
        }

        Mockito.when(repository.findEventsByMethodId(Mockito.anyString())).thenReturn(grpcEvents);

        final ReadGrpcEventsByMethodIdInput input = ReadGrpcEventsByMethodIdInput.builder()
                .methodId("MethodId")
                .build();
        final ServiceTask<ReadGrpcEventsByMethodIdInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<ReadGrpcEventsByMethodIdOutput> serviceResult = service.process(serviceTask);
        final ReadGrpcEventsByMethodIdOutput output = serviceResult.getOutput();


        Assertions.assertEquals(2, output.getGrpcEvents().size());

        for(int index = 0; index < 2; index++){
            final GrpcEvent grpcEvent = grpcEvents.get(index);
            final GrpcEvent returnedGrpcEvent = output.getGrpcEvents().get(index);

            Assertions.assertEquals(grpcEvent.getId(), returnedGrpcEvent.getId());
            Assertions.assertEquals(grpcEvent.getMethodId(), returnedGrpcEvent.getMethodId());
            Assertions.assertEquals(grpcEvent.getProtoServiceId(), returnedGrpcEvent.getProtoServiceId());
            Assertions.assertEquals(grpcEvent.getProjectId(), returnedGrpcEvent.getProjectId());
        }
    }
}
