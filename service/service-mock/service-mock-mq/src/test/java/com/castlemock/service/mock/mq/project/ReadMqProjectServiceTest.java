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
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.ReadMqProjectInput;
import com.castlemock.service.mock.mq.project.output.ReadMqProjectOutput;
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

public class ReadMqProjectServiceTest {

    @Mock
    private MqProjectRepository repository;

    @Mock
    private MqChannelRepository channelRepository;

    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @Mock
    private MqSecrets secrets;

    @InjectMocks
    private ReadMqProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("A project is read with its channels, their count by status and whether a password is kept")
    public void testProcess(){
        final MqProject project = MqProjectTestBuilder.builder().build();
        final MqChannel channel = MqChannelTestBuilder.builder().status(MqChannelStatus.MOCKED).build();

        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(channelRepository.findWithProjectId(project.getId())).thenReturn(List.of(channel));
        Mockito.when(mockResponseRepository.findWithChannelId(channel.getId())).thenReturn(List.of());
        Mockito.when(secrets.isSet(project.getId())).thenReturn(true);

        final ServiceResult<ReadMqProjectOutput> result = service.process(ServiceTask.of(ReadMqProjectInput.builder()
                .projectId(project.getId())
                .build(), "user"));

        final MqProject read = result.getOutput().getProject().orElseThrow();
        Assertions.assertEquals(project.getId(), read.getId());
        Assertions.assertEquals(1, read.getChannels().size());
        // Mocked without an enabled response: the page warns
        Assertions.assertEquals(Optional.of(true), read.getChannels().getFirst().getNoEnabledMockResponse());
        Assertions.assertEquals(1, read.getStatusCount().get(MqChannelStatus.MOCKED));
        Assertions.assertEquals(0, read.getStatusCount().get(MqChannelStatus.DISABLED));
        Assertions.assertEquals(Optional.of(true), read.getBrokerPasswordSet());
    }
}
