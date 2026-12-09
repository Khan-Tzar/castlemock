/*
 * Copyright 2018 Karl Dahlgren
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
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.service.mock.mq.project.input.UpdateMqChannelInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqChannelOutput;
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
 */
public class UpdateMqChannelServiceTest {


    @Mock
    private MqChannelRepository channelRepository;

    @InjectMocks
    private UpdateMqChannelService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @SuppressWarnings("deprecation")
    public void testProcess(){
        final String projectId = "project id";
        final MqChannel channel = MqChannelTestBuilder.builder().build();
        final UpdateMqChannelInput input = UpdateMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channel.getId())
                .name(channel.getName())
                .requestDestination("orders.in")
                .status(channel.getStatus())
                .responseStrategy(channel.getResponseStrategy())
                .simulateNetworkDelay(channel.getSimulateNetworkDelay().orElse(null))
                .networkDelay(channel.getNetworkDelay().orElse(null))
                .defaultMockResponseId(channel.getDefaultMockResponseId().orElse(null))
                .build();
        final ServiceTask<UpdateMqChannelInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(channelRepository.findOne(channel.getId())).thenReturn(Optional.of(channel));
        Mockito.when(channelRepository.update(Mockito.anyString(), Mockito.any(MqChannel.class))).thenReturn(channel);

        final ServiceResult<UpdateMqChannelOutput> result = service.process(serviceTask);
        final UpdateMqChannelOutput output = result.getOutput();
        final MqChannel returnedMqChannel = output.getChannel()
                .orElse(null);

        Assertions.assertNotNull(returnedMqChannel);
        Mockito.verify(channelRepository, Mockito.times(1)).findOne(channel.getId());
        Mockito.verify(channelRepository, Mockito.times(1)).update(channel.getId(), channel);
        Assertions.assertEquals(channel.getId(), returnedMqChannel.getId());
        Assertions.assertEquals(channel.getName(), returnedMqChannel.getName());
        Assertions.assertEquals(channel.getStatus(), returnedMqChannel.getStatus());
        Assertions.assertEquals(channel.getResponseStrategy(), returnedMqChannel.getResponseStrategy());
        Assertions.assertEquals(channel.getSimulateNetworkDelay(), returnedMqChannel.getSimulateNetworkDelay());
        Assertions.assertEquals(channel.getNetworkDelay(), returnedMqChannel.getNetworkDelay());
        Assertions.assertEquals(channel.getCurrentResponseSequenceIndex(), returnedMqChannel.getCurrentResponseSequenceIndex());
    }
}
