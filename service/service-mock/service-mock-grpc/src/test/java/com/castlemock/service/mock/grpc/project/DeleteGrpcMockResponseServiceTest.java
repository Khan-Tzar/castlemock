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
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcMockResponseInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class DeleteGrpcMockResponseServiceTest {


    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private DeleteGrpcMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcMockResponse grpcMockResponse = GrpcMockResponseTestBuilder.builder().build();
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder()
                .mockResponses(List.of(grpcMockResponse))
                .build();
        final GrpcProtoService grpcProtoService = GrpcProtoServiceTestBuilder.builder()
                .methods(List.of(grpcMethod))
                .build();
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder()
                .protoServices(List.of(grpcProtoService))
                .build();

        Mockito.when(mockResponseRepository.delete(Mockito.any())).thenReturn(Optional.of(grpcMockResponse));

        final DeleteGrpcMockResponseInput input = DeleteGrpcMockResponseInput.builder()
                .projectId(grpcProject.getId())
                .protoServiceId(grpcProtoService.getId())
                .methodId(grpcMethod.getId())
                .mockResponseId(grpcMockResponse.getId())
                .build();
        final ServiceTask<DeleteGrpcMockResponseInput> serviceTask = ServiceTask.of(input, "user");
        service.process(serviceTask);

        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(Mockito.anyString());
    }
}
