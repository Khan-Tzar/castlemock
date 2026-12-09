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

package com.castlemock.service.mock.grpc.event.adapter;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcEventTestBuilder;
import com.castlemock.service.mock.grpc.event.input.ClearAllGrpcEventInput;
import com.castlemock.service.mock.grpc.event.input.ReadAllGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.ReadAllGrpcEventOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Karl Dalhgren
 * @since 1.4
 */
public class GrpcEventServiceAdapterTest {

    @Mock
    private ServiceProcessor serviceProcessor;

    @InjectMocks
    private GrpcEventServiceAdapter serviceAdapter;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testReadAll(){
        final List<GrpcEvent> grpcEvents = new ArrayList<>();
        for(int index = 0; index < 3; index++){
            final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
            grpcEvents.add(grpcEvent);

        }

        final ReadAllGrpcEventOutput output = ReadAllGrpcEventOutput.builder().grpcEvents(grpcEvents).build();
        Mockito.when(serviceProcessor.process(Mockito.any(ReadAllGrpcEventInput.class))).thenReturn(output);

        final List<GrpcEvent> returnedGrpcEvents = serviceAdapter.readAll();

        for(int index = 0; index < 3; index++){
            final GrpcEvent grpcEvent = grpcEvents.get(index);
            final GrpcEvent returnedGrpcEvent = returnedGrpcEvents.get(index);

            Assertions.assertEquals(grpcEvent.getId(), returnedGrpcEvent.getId());
            Assertions.assertEquals(grpcEvent.getMethodId(), returnedGrpcEvent.getMethodId());
            Assertions.assertEquals(grpcEvent.getProtoServiceId(), returnedGrpcEvent.getProtoServiceId());
            Assertions.assertEquals(grpcEvent.getProjectId(), returnedGrpcEvent.getProjectId());
        }
    }

    @Test
    public void testClearAll(){
        serviceAdapter.clearAll();
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any(ClearAllGrpcEventInput.class));
    }
}
