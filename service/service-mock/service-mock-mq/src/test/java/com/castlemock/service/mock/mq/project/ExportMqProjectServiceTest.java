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

import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqBrokerType;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.ExportMqProjectInput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportMqProjectServiceTest {

    @Mock
    private MqProjectRepository repository;
    @Mock
    private MqChannelRepository channelRepository;
    @Mock
    private MqMockResponseRepository mockResponseRepository;
    @Mock
    private MqSecrets secrets;
    @InjectMocks
    private ExportMqProjectService service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("An export has the channels, the mock responses and the address of the broker, and never its password")
    void testExport() {
        final MqProject project = MqProjectTestBuilder.builder()
                .brokerType(MqBrokerType.KAFKA)
                .brokerUrl("broker.example.com:9092")
                .brokerUser("mock")
                .brokerPasswordSet(true)
                .build();
        final MqChannel channel = MqChannelTestBuilder.builder().name("Orders").build();
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.builder().name("Accepted").build();
        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(channelRepository.findWithProjectId(project.getId())).thenReturn(List.of(channel));
        Mockito.when(mockResponseRepository.findWithChannelId(channel.getId())).thenReturn(List.of(mockResponse));
        Mockito.when(secrets.read(project.getId())).thenReturn(Optional.of("s3cret-of-the-broker"));

        final String exported = service.process(ServiceTask.of(ExportMqProjectInput.builder()
                .projectId(project.getId())
                .build(), "user")).getOutput().getProject().orElseThrow();

        assertTrue(exported.contains("Orders"));
        assertTrue(exported.contains("Accepted"));
        assertTrue(exported.contains("broker.example.com:9092"));
        assertFalse(exported.contains("s3cret-of-the-broker"));
        assertFalse(exported.toLowerCase().contains("password"));
        Mockito.verifyNoInteractions(secrets);
    }
}
