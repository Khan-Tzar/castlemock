/*
 * Copyright 2018 Karl Dahlgren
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
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProtoServiceOutput;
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
 */
public class UpdateGrpcProtoServiceServiceTest {


    @Mock
    private GrpcProtoServiceRepository grpcProtoServiceRepository;

    @InjectMocks
    private UpdateGrpcProtoServiceService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final String projectId = "ProjectId";
        final String newUri = "newUri";
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.builder().build();
        final UpdateGrpcProtoServiceInput input = UpdateGrpcProtoServiceInput.builder()
                .projectId(projectId)
                .protoServiceId(protoService.getId())
                .uri(newUri)
                .build();
        final ServiceTask<UpdateGrpcProtoServiceInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(grpcProtoServiceRepository.findOne(protoService.getId())).thenReturn(Optional.of(protoService));
        Mockito.when(grpcProtoServiceRepository.update(Mockito.anyString(), Mockito.any(GrpcProtoService.class))).thenReturn(protoService);

        final ServiceResult<UpdateGrpcProtoServiceOutput> result = service.process(serviceTask);
        final UpdateGrpcProtoServiceOutput output = result.getOutput();
        final GrpcProtoService returnedGrpcProtoService = output.getProtoService()
                        .orElse(null);

        Assertions.assertNotNull(returnedGrpcProtoService);
        Assertions.assertEquals(protoService.getId(), returnedGrpcProtoService.getId());
        Assertions.assertEquals(protoService.getName(), returnedGrpcProtoService.getName());
        Assertions.assertEquals(protoService.getUri(), returnedGrpcProtoService.getUri());
        Assertions.assertEquals(protoService.getProjectId(), returnedGrpcProtoService.getProjectId());

        Mockito.verify(grpcProtoServiceRepository, Mockito.times(1)).findOne(protoService.getId());
        Mockito.verify(grpcProtoServiceRepository, Mockito.times(1)).update(protoService.getId(), protoService.toBuilder()
                .uri(newUri)
                .build());
    }
}
