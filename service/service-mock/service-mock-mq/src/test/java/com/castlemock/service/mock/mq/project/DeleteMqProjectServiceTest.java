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
package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.DeleteMqProjectInput;
import com.castlemock.service.mock.mq.project.output.DeleteMqProjectOutput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

public class DeleteMqProjectServiceTest {

    @Mock
    private MqProjectRepository repository;

    @Mock
    private MqChannelRepository channelRepository;

    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @Mock
    private MqSecrets secrets;

    @InjectMocks
    private DeleteMqProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("A project is deleted with its channels, their mock responses and the kept password of its broker")
    public void testProcess(){
        final MqProject mqProject = MqProjectTestBuilder.builder().build();
        final MqChannel mqChannel = MqChannelTestBuilder.builder().build();
        final MqMockResponse mqMockResponse = MqMockResponseTestBuilder.builder().build();

        Mockito.when(repository.delete(mqProject.getId())).thenReturn(Optional.of(mqProject));
        Mockito.when(channelRepository.findWithProjectId(mqProject.getId())).thenReturn(List.of(mqChannel));
        Mockito.when(mockResponseRepository.findWithChannelId(mqChannel.getId())).thenReturn(List.of(mqMockResponse));

        final ServiceResult<DeleteMqProjectOutput> serviceResult = service.process(ServiceTask.of(DeleteMqProjectInput.builder()
                .projectId(mqProject.getId())
                .build(), "user"));

        Mockito.verify(repository, Mockito.times(1)).delete(mqProject.getId());
        Mockito.verify(channelRepository, Mockito.times(1)).delete(mqChannel.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(mqMockResponse.getId());
        Mockito.verify(secrets, Mockito.times(1)).delete(mqProject.getId());
        Assertions.assertEquals(Optional.of(mqProject), serviceResult.getOutput().getProject());
    }
}
