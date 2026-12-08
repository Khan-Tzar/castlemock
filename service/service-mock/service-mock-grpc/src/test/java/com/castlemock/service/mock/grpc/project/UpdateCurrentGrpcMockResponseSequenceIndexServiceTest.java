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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.service.mock.grpc.project.input.UpdateCurrentGrpcMockResponseSequenceIndexInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.1
 */
public class UpdateCurrentGrpcMockResponseSequenceIndexServiceTest {

    @Mock
    private GrpcMethodRepository methodRepository;

    @InjectMocks
    private UpdateCurrentGrpcMockResponseSequenceIndexService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final String projectId = "GRPC PROJECT";
        final String protoServiceId = "GRPC PORT";
        final String methodId = "GRPC OPERATION";
        final int responseIndex = 1;

        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder().build();

        Mockito.when(methodRepository.findOne(methodId)).thenReturn(Optional.of(grpcMethod));
        Mockito.when(methodRepository.save(Mockito.any())).thenReturn(grpcMethod);

        final UpdateCurrentGrpcMockResponseSequenceIndexInput input = UpdateCurrentGrpcMockResponseSequenceIndexInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .currentResponseSequenceIndex(responseIndex)
                .build();
        final ServiceTask<UpdateCurrentGrpcMockResponseSequenceIndexInput> serviceTask = ServiceTask.of(input, "user");
        service.process(serviceTask);

        Mockito.verify(methodRepository, Mockito.times(1)).save(Mockito.eq(grpcMethod.toBuilder()
                .currentResponseSequenceIndex(responseIndex)
                .build()));
        Mockito.verify(methodRepository, Mockito.times(1)).findOne(Mockito.eq(methodId));
        Mockito.verifyNoMoreInteractions(methodRepository);
    }
}
