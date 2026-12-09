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
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProjectOutput;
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
 * @since 1.1
 */
public class UpdateGrpcProjectServiceTest {


    @Mock
    private GrpcProjectRepository repository;

    @InjectMocks
    private UpdateGrpcProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();
        final UpdateGrpcProjectInput input = UpdateGrpcProjectInput.builder()
                .projectId(grpcProject.getId())
                .name("New name")
                .description("New description")
                .build();
        final ServiceTask<UpdateGrpcProjectInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(repository.findOne(Mockito.anyString())).thenReturn(Optional.of(grpcProject));
        Mockito.when(repository.save(Mockito.any(GrpcProject.class))).thenReturn(grpcProject);

        final ServiceResult<UpdateGrpcProjectOutput> result = service.process(serviceTask);
        final UpdateGrpcProjectOutput output = result.getOutput();
        final GrpcProject returnedGrpcProject = output.getProject()
                        .orElse(null);

        Assertions.assertNotNull(returnedGrpcProject);
        Assertions.assertEquals(grpcProject.getId(), returnedGrpcProject.getId());
        Assertions.assertEquals(grpcProject.getName(), returnedGrpcProject.getName());
        Assertions.assertEquals(grpcProject.getDescription(), returnedGrpcProject.getDescription());
        Assertions.assertEquals(grpcProject.getCreated(), returnedGrpcProject.getCreated());
        Assertions.assertEquals(grpcProject.getUpdated(), returnedGrpcProject.getUpdated());

        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(GrpcProject.class));
    }
}
