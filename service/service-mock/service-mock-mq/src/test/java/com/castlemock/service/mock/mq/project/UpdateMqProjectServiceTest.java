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

package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.UpdateMqProjectInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqProjectOutput;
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
public class UpdateMqProjectServiceTest {


    @Mock
    private MqProjectRepository repository;

    @InjectMocks
    private UpdateMqProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqProject mqProject = MqProjectTestBuilder.builder().build();
        final UpdateMqProjectInput input = UpdateMqProjectInput.builder()
                .projectId(mqProject.getId())
                .name("New name")
                .description("New description")
                .build();
        final ServiceTask<UpdateMqProjectInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(repository.findOne(Mockito.anyString())).thenReturn(Optional.of(mqProject));
        Mockito.when(repository.save(Mockito.any(MqProject.class))).thenReturn(mqProject);

        final ServiceResult<UpdateMqProjectOutput> result = service.process(serviceTask);
        final UpdateMqProjectOutput output = result.getOutput();
        final MqProject returnedMqProject = output.getProject()
                        .orElse(null);

        Assertions.assertNotNull(returnedMqProject);
        Assertions.assertEquals(mqProject.getId(), returnedMqProject.getId());
        Assertions.assertEquals(mqProject.getName(), returnedMqProject.getName());
        Assertions.assertEquals(mqProject.getDescription(), returnedMqProject.getDescription());
        Assertions.assertEquals(mqProject.getCreated(), returnedMqProject.getCreated());
        Assertions.assertEquals(mqProject.getUpdated(), returnedMqProject.getUpdated());

        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(MqProject.class));
    }
}
