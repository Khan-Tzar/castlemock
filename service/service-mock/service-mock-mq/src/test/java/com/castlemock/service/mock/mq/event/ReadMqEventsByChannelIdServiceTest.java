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

package com.castlemock.service.mock.mq.event;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.model.mock.mq.domain.MqEventTestBuilder;
import com.castlemock.repository.mq.event.MqEventRepository;
import com.castlemock.service.mock.mq.event.input.ReadMqEventsByChannelIdInput;
import com.castlemock.service.mock.mq.event.output.ReadMqEventsByChannelIdOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Karl Dahlgren
 * @since 1.4
 */
public class ReadMqEventsByChannelIdServiceTest {


    @Mock
    private MqEventRepository repository;

    @InjectMocks
    private ReadMqEventsByChannelIdService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final List<MqEvent> mqEvents = new ArrayList<>();
        for(int index = 0; index < 2; index++){
            final MqEvent mqEvent = MqEventTestBuilder.builder()
                    .channelId("ChannelId")
                    .build();
            mqEvents.add(mqEvent);
        }

        Mockito.when(repository.findEventsByChannelId(Mockito.anyString())).thenReturn(mqEvents);

        final ReadMqEventsByChannelIdInput input = ReadMqEventsByChannelIdInput.builder()
                .channelId("ChannelId")
                .build();
        final ServiceTask<ReadMqEventsByChannelIdInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<ReadMqEventsByChannelIdOutput> serviceResult = service.process(serviceTask);
        final ReadMqEventsByChannelIdOutput output = serviceResult.getOutput();


        Assertions.assertEquals(2, output.getMqEvents().size());

        for(int index = 0; index < 2; index++){
            final MqEvent mqEvent = mqEvents.get(index);
            final MqEvent returnedMqEvent = output.getMqEvents().get(index);

            Assertions.assertEquals(mqEvent.getId(), returnedMqEvent.getId());
            Assertions.assertEquals(mqEvent.getChannelId(), returnedMqEvent.getChannelId());
            Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
            Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
        }
    }
}
