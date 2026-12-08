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
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcProjectOutput;
import org.junit.jupiter.api.Assertions;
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
public class CreateGrpcProjectServiceTest {


    @Mock
    private GrpcProjectRepository repository;

    @InjectMocks
    private CreateGrpcProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();

        Mockito.when(repository.save(Mockito.any(GrpcProject.class))).thenReturn(grpcProject);

        final CreateGrpcProjectInput input = CreateGrpcProjectInput.builder()
                .name("New name")
                .description("New description")
                .build();
        final ServiceTask<CreateGrpcProjectInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<CreateGrpcProjectOutput> serviceResult = service.process(serviceTask);
        final CreateGrpcProjectOutput output = serviceResult.getOutput();
        final GrpcProject returnedGrpcProject = output.getProject();

        Assertions.assertEquals(grpcProject.getName(), returnedGrpcProject.getName());
        Assertions.assertEquals(grpcProject.getDescription(), returnedGrpcProject.getDescription());

        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(GrpcProject.class));
    }
}
