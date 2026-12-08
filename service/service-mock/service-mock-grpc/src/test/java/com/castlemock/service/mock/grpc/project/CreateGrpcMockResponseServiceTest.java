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
import com.castlemock.service.mock.grpc.project.input.CreateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcMockResponseOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.Spy;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class CreateGrpcMockResponseServiceTest {


    @Mock
    private GrpcMockResponseRepository repository;

    @InjectMocks
    private CreateGrpcMockResponseService service;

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

        Mockito.when(repository.save(Mockito.any())).thenReturn(grpcMockResponse);

        final CreateGrpcMockResponseInput input = CreateGrpcMockResponseInput.builder()
                .projectId(grpcProject.getId())
                .protoServiceId(grpcProtoService.getId())
                .methodId(grpcMethod.getId())
                .name(grpcMockResponse.getName())
                .status(grpcMockResponse.getStatus())
                .httpStatusCode(200)
                .build();
        final ServiceTask<CreateGrpcMockResponseInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<CreateGrpcMockResponseOutput> serviceResult = service.process(serviceTask);
        final CreateGrpcMockResponseOutput output = serviceResult.getOutput();

        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(GrpcMockResponse.class));
    }
}
