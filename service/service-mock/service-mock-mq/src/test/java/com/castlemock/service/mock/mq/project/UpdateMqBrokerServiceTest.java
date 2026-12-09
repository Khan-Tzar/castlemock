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
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.UpdateMqBrokerInput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpdateMqBrokerServiceTest {

    @Mock
    private MqProjectRepository repository;
    @Mock
    private MqChannelRepository channelRepository;
    @Mock
    private MqMockResponseRepository mockResponseRepository;
    @Mock
    private MqSecrets secrets;
    @InjectMocks
    private UpdateMqBrokerService service;

    private MqProject project;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        project = MqProjectTestBuilder.builder().build();
        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(repository.update(Mockito.eq(project.getId()), Mockito.any())).thenAnswer(call -> call.getArgument(1));
    }

    private Optional<MqProject> update(final String password) {
        return service.process(ServiceTask.of(UpdateMqBrokerInput.builder()
                .projectId(project.getId())
                .brokerType(MqBrokerType.KAFKA)
                .brokerUrl(" broker:9092 ")
                .brokerUser(" ")
                .brokerPassword(password)
                .build(), "user")).getOutput().getProject();
    }

    @Test
    @DisplayName("The broker is set on the project; the password goes to the store and not into the project")
    void testPasswordKeptApart() {
        Mockito.when(secrets.isSet(project.getId())).thenReturn(true);

        final MqProject updated = update("s3cret").orElseThrow();

        assertEquals(Optional.of(MqBrokerType.KAFKA), updated.getBrokerType());
        assertEquals(Optional.of("broker:9092"), updated.getBrokerUrl());
        assertTrue(updated.getBrokerUser().isEmpty());
        assertEquals(Optional.of(true), updated.getBrokerPasswordSet());
        Mockito.verify(secrets).save(project.getId(), "s3cret");
    }

    @Test
    @DisplayName("Without a password the kept one stays; an empty password takes it away")
    void testKeepOrTakeAway() {
        update(null);
        Mockito.verify(secrets, Mockito.never()).save(Mockito.anyString(), Mockito.any());

        update("");
        Mockito.verify(secrets).save(project.getId(), "");
    }

    @Test
    @DisplayName("A project that is not there is not updated and no password is kept for it")
    void testNoProject() {
        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.empty());
        assertTrue(update("s3cret").isEmpty());
        Mockito.verify(secrets, Mockito.never()).save(Mockito.anyString(), Mockito.any());
    }
}
