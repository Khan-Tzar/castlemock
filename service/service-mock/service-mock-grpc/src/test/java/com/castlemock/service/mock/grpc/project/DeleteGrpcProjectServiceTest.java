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

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcProjectOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class DeleteGrpcProjectServiceTest {


    @Mock
    private GrpcProtoServiceRepository protoServiceRepository;

    @Mock
    private GrpcProjectRepository repository;

    @Mock
    private GrpcMethodRepository methodRepository;

    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @Mock
    private GrpcProtoFileRepository resourceRepository;

    @InjectMocks
    private DeleteGrpcProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();
        final GrpcProtoService grpcProtoService = GrpcProtoServiceTestBuilder.builder().build();
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder().build();
        final GrpcProtoFile grpcProtoFile = GrpcProtoFileTestBuilder.builder().build();
        final GrpcMockResponse grpcMockResponse = GrpcMockResponseTestBuilder.builder().build();

        Mockito.when(repository.delete(grpcProject.getId())).thenReturn(Optional.of(grpcProject));
        Mockito.when(protoServiceRepository.findWithProjectId(grpcProject.getId())).thenReturn(List.of(grpcProtoService));
        Mockito.when(resourceRepository.findWithProjectId(grpcProject.getId())).thenReturn(Collections.singletonList(grpcProtoFile));
        Mockito.when(methodRepository.findWithProtoServiceId(grpcProtoService.getId())).thenReturn(List.of(grpcMethod));
        Mockito.when(mockResponseRepository.findWithMethodId(grpcMethod.getId())).thenReturn(List.of(grpcMockResponse));

        final DeleteGrpcProjectInput input = DeleteGrpcProjectInput.builder()
                .projectId(grpcProject.getId())
                .build();
        final ServiceTask<DeleteGrpcProjectInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<DeleteGrpcProjectOutput> serviceResult = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).delete(grpcProject.getId());
        Mockito.verify(protoServiceRepository, Mockito.times(1)).delete(grpcProtoService.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).delete(grpcProtoFile.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).delete(grpcMethod.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(grpcMockResponse.getId());

        Mockito.verify(protoServiceRepository, Mockito.times(1)).findWithProjectId(grpcProject.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).findWithProjectId(grpcProject.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).findWithProtoServiceId(grpcProtoService.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithMethodId(grpcMethod.getId());
    }
}
