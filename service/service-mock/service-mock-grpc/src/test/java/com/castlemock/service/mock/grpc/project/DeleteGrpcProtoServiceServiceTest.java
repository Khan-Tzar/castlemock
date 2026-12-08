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
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcProtoServiceOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class DeleteGrpcProtoServiceServiceTest {


    @Mock
    private GrpcProtoServiceRepository protoServiceRepository;

    @Mock
    private GrpcMethodRepository methodRepository;

    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private DeleteGrpcProtoServiceService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();
        final GrpcProtoService grpcProtoService = GrpcProtoServiceTestBuilder.builder().build();
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder().build();
        final GrpcMockResponse grpcMockResponse = GrpcMockResponseTestBuilder.builder().build();

        Mockito.when(methodRepository.findWithProtoServiceId(grpcProtoService.getId())).thenReturn(List.of(grpcMethod));
        Mockito.when(mockResponseRepository.findWithMethodId(grpcMethod.getId())).thenReturn(List.of(grpcMockResponse));
        Mockito.when(protoServiceRepository.delete(grpcProtoService.getId())).thenReturn(Optional.of(grpcProtoService));

        final DeleteGrpcProtoServiceInput input = DeleteGrpcProtoServiceInput.builder()
                .projectId(grpcProject.getId())
                .protoServiceId(grpcProtoService.getId())
                .build();
        final ServiceTask<DeleteGrpcProtoServiceInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<DeleteGrpcProtoServiceOutput> serviceResult = service.process(serviceTask);

        assertNotNull(serviceResult);
        assertNotNull(serviceResult.getOutput());

        final GrpcProtoService returnedGrpcProtoService = serviceResult.getOutput().getProtoService()
                .orElse(null);

        assertNotNull(returnedGrpcProtoService);
        assertEquals(grpcProtoService, returnedGrpcProtoService);

        Mockito.verify(protoServiceRepository, Mockito.times(1)).delete(grpcProtoService.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).delete(grpcMethod.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(grpcMockResponse.getId());
    }
}
