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

import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.service.mock.mq.project.input.UpdateCurrentMqMockResponseSequenceIndexInput;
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
public class UpdateCurrentMqMockResponseSequenceIndexServiceTest {

    @Mock
    private MqChannelRepository channelRepository;

    @InjectMocks
    private UpdateCurrentMqMockResponseSequenceIndexService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final String projectId = "MQ PROJECT";
        final String channelId = "MQ OPERATION";
        final int responseIndex = 1;

        final MqChannel mqChannel = MqChannelTestBuilder.builder().build();

        Mockito.when(channelRepository.findOne(channelId)).thenReturn(Optional.of(mqChannel));
        Mockito.when(channelRepository.save(Mockito.any())).thenReturn(mqChannel);

        final UpdateCurrentMqMockResponseSequenceIndexInput input = UpdateCurrentMqMockResponseSequenceIndexInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .currentResponseSequenceIndex(responseIndex)
                .build();
        final ServiceTask<UpdateCurrentMqMockResponseSequenceIndexInput> serviceTask = ServiceTask.of(input, "user");
        service.process(serviceTask);

        Mockito.verify(channelRepository, Mockito.times(1)).save(Mockito.eq(mqChannel.toBuilder()
                .currentResponseSequenceIndex(responseIndex)
                .build()));
        Mockito.verify(channelRepository, Mockito.times(1)).findOne(Mockito.eq(channelId));
        Mockito.verifyNoMoreInteractions(channelRepository);
    }
}
