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
import com.castlemock.service.mock.mq.event.input.ReadMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadMqEventOutput;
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
 * @since 1.4
 */
public class ReadMqEventServiceTest {

    @Mock
    private MqEventRepository repository;

    @InjectMocks
    private ReadMqEventService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqEvent mqEvent = MqEventTestBuilder.builder().build();
        Mockito.when(repository.findOne(mqEvent.getId())).thenReturn(Optional.of(mqEvent));

        final ReadMqEventInput input = ReadMqEventInput.builder()
                .mqEventId(mqEvent.getId())
                .build();
        final ServiceTask<ReadMqEventInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<ReadMqEventOutput> serviceResult = service.process(serviceTask);
        final ReadMqEventOutput output = serviceResult.getOutput();
        final MqEvent returnedMqEvent = output.getEvent()
                        .orElse(null);

        Assertions.assertNotNull(returnedMqEvent);
        Assertions.assertEquals(mqEvent.getId(), returnedMqEvent.getId());
        Assertions.assertEquals(mqEvent.getChannelId(), returnedMqEvent.getChannelId());
        Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
        Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
    }
}
