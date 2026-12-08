/*
 * Copyright 2015 Karl Dahlgren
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
import com.castlemock.repository.grpc.event.GrpcEventRepository;
import com.castlemock.service.mock.grpc.event.input.ClearAllGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.ClearAllGrpcEventOutput;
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
public class ClearAllGrpcEventServiceTest {


    @Mock
    private GrpcEventRepository repository;

    @InjectMocks
    private ClearAllGrpcEventService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final ClearAllGrpcEventInput input = ClearAllGrpcEventInput.builder().build();
        final ServiceTask<ClearAllGrpcEventInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<ClearAllGrpcEventOutput> serviceResult = service.process(serviceTask);
        final ClearAllGrpcEventOutput output = serviceResult.getOutput();

        Mockito.verify(repository, Mockito.times(1)).clearAll();
    }


}
