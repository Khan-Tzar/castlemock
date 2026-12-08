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
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServicesStatusInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProtoServicesStatusOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.List;

/**
 * @author Karl Dahlgren
 * @since 1.1
 */
public class UpdateGrpcProtoServicesStatusServiceTest {

    @Mock
    private GrpcMethodRepository methodRepository;

    @InjectMocks
    private UpdateGrpcProtoServicesStatusService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder().build();
        final String projectId = "GRPC PROJECT";
        final String protoServiceId = "GRPC PORT";

        final UpdateGrpcProtoServicesStatusInput input = UpdateGrpcProtoServicesStatusInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodStatus(GrpcMethodStatus.MOCKED)
                .build();
        final ServiceTask<UpdateGrpcProtoServicesStatusInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(methodRepository.findWithProtoServiceId("GRPC PORT")).thenReturn(List.of(grpcMethod));
        Mockito.when(methodRepository.update(Mockito.anyString(), Mockito.any(GrpcMethod.class))).thenReturn(grpcMethod);
        final ServiceResult<UpdateGrpcProtoServicesStatusOutput> result = service.process(serviceTask);


        Mockito.verify(methodRepository, Mockito.times(1)).findWithProtoServiceId(protoServiceId);
        Mockito.verify(methodRepository, Mockito.times(1)).update(grpcMethod.getId(), grpcMethod);

    }
}
