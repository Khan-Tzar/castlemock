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
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMethodOutput;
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
public class UpdateGrpcMethodServiceTest {


    @Mock
    private GrpcMethodRepository methodRepository;

    @InjectMocks
    private UpdateGrpcMethodService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testProcess(){
        final String projectId = "ProjectId";
        final String protoServiceId = "ProtoServiceId";
        final GrpcMethod method = GrpcMethodTestBuilder.builder().build();
        final UpdateGrpcMethodInput input = UpdateGrpcMethodInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .status(method.getStatus())
                .responseStrategy(method.getResponseStrategy())
                .simulateNetworkDelay(method.getSimulateNetworkDelay().orElse(null))
                .networkDelay(method.getNetworkDelay().orElse(null))
                .mockOnFailure(method.getMockOnFailure()
                        .orElse(null))
                .identifyStrategy(method.getIdentifyStrategy())
                .forwardedEndpoint(method.getForwardedEndpoint().orElse(null))
                .defaultMockResponseId(method.getDefaultMockResponseId().orElse(null))
                .automaticForward(method.getAutomaticForward().orElse(null))
                .build();
        final ServiceTask<UpdateGrpcMethodInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(methodRepository.findOne(method.getId())).thenReturn(Optional.of(method));
        Mockito.when(methodRepository.update(Mockito.anyString(), Mockito.any(GrpcMethod.class))).thenReturn(method);

        final ServiceResult<UpdateGrpcMethodOutput> result = service.process(serviceTask);
        final UpdateGrpcMethodOutput output = result.getOutput();
        final GrpcMethod returnedGrpcMethod = output.getMethod()
                .orElse(null);

        Assertions.assertNotNull(returnedGrpcMethod);
        Mockito.verify(methodRepository, Mockito.times(1)).findOne(method.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).update(method.getId(), method);
        Assertions.assertEquals(method.getId(), returnedGrpcMethod.getId());
        Assertions.assertEquals(method.getName(), returnedGrpcMethod.getName());
        Assertions.assertEquals(method.getStatus(), returnedGrpcMethod.getStatus());
        Assertions.assertEquals(method.getForwardedEndpoint(), returnedGrpcMethod.getForwardedEndpoint());
        Assertions.assertEquals(method.getResponseStrategy(), returnedGrpcMethod.getResponseStrategy());
        Assertions.assertEquals(method.getSimulateNetworkDelay(), returnedGrpcMethod.getSimulateNetworkDelay());
        Assertions.assertEquals(method.getNetworkDelay(), returnedGrpcMethod.getNetworkDelay());
        Assertions.assertEquals(method.getCurrentResponseSequenceIndex(), returnedGrpcMethod.getCurrentResponseSequenceIndex());
        Assertions.assertEquals(method.getMockOnFailure(), returnedGrpcMethod.getMockOnFailure());
    }
}
