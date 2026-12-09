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
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.CreateMqChannelInput;
import com.castlemock.service.mock.mq.secret.MqSecrets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CreateMqChannelServiceTest {

    @Mock
    private MqProjectRepository repository;
    @Mock
    private MqChannelRepository channelRepository;
    @Mock
    private MqMockResponseRepository mockResponseRepository;
    @Mock
    private MqSecrets secrets;
    @InjectMocks
    private CreateMqChannelService service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        Mockito.when(repository.findOne("project")).thenReturn(Optional.of(MqProjectTestBuilder.builder().id("project").build()));
        Mockito.when(channelRepository.findWithName(Mockito.anyString(), Mockito.anyString())).thenReturn(Optional.empty());
        Mockito.when(channelRepository.save(Mockito.any())).thenAnswer(call -> call.getArgument(0));
    }

    private MqChannel create(final String name, final String reads, final String sends) {
        return service.process(ServiceTask.of(CreateMqChannelInput.builder()
                .projectId("project")
                .name(name)
                .requestDestination(reads)
                .replyDestination(sends)
                .build(), "user")).getOutput().getChannel();
    }

    @Test
    @DisplayName("A channel is created switched off, with its destinations without spaces around them")
    void testCreate() {
        final MqChannel channel = create(" Orders ", " orders.requests ", "orders.replies");

        final ArgumentCaptor<MqChannel> saved = ArgumentCaptor.forClass(MqChannel.class);
        Mockito.verify(channelRepository).save(saved.capture());
        assertEquals("Orders", saved.getValue().getName());
        assertEquals(Optional.of("orders.requests"), channel.getRequestDestination());
        assertEquals(Optional.of("orders.replies"), channel.getReplyDestination());
        assertEquals(MqChannelStatus.DISABLED, channel.getStatus());
        assertEquals(Optional.of(false), channel.getTopic());
    }

    @Test
    @DisplayName("A channel can only read or only send, but not neither")
    void testDestinations() {
        assertEquals(Optional.empty(), create("Reader", "in", " ").getReplyDestination());
        assertEquals(Optional.empty(), create("Sender", null, "out").getRequestDestination());
        assertThrows(IllegalArgumentException.class, () -> create("Nothing", " ", null));
        assertThrows(IllegalArgumentException.class, () -> create("  ", "in", "out"));
    }

    @Test
    @DisplayName("A second channel with the name of another, or a channel of a project that is not there, is refused")
    void testRefused() {
        Mockito.when(channelRepository.findWithName("project", "Orders")).thenReturn(Optional.of(MqChannelTestBuilder.builder().build()));
        assertThrows(IllegalArgumentException.class, () -> create("Orders", "in", null));
        Mockito.when(repository.findOne("project")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> create("Other", "in", null));
    }
}
