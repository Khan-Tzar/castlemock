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

package com.castlemock.service.mock.mq.event.adapter;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.model.mock.mq.domain.MqEventTestBuilder;
import com.castlemock.service.mock.mq.event.input.ClearAllMqEventInput;
import com.castlemock.service.mock.mq.event.input.ReadAllMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadAllMqEventOutput;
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
 * @author Karl Dalhgren
 * @since 1.4
 */
public class MqEventServiceAdapterTest {

    @Mock
    private ServiceProcessor serviceProcessor;

    @InjectMocks
    private MqEventServiceAdapter serviceAdapter;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testReadAll(){
        final List<MqEvent> mqEvents = new ArrayList<>();
        for(int index = 0; index < 3; index++){
            final MqEvent mqEvent = MqEventTestBuilder.builder().build();
            mqEvents.add(mqEvent);

        }

        final ReadAllMqEventOutput output = ReadAllMqEventOutput.builder().mqEvents(mqEvents).build();
        Mockito.when(serviceProcessor.process(Mockito.any(ReadAllMqEventInput.class))).thenReturn(output);

        final List<MqEvent> returnedMqEvents = serviceAdapter.readAll();

        for(int index = 0; index < 3; index++){
            final MqEvent mqEvent = mqEvents.get(index);
            final MqEvent returnedMqEvent = returnedMqEvents.get(index);

            Assertions.assertEquals(mqEvent.getId(), returnedMqEvent.getId());
            Assertions.assertEquals(mqEvent.getChannelId(), returnedMqEvent.getChannelId());
            Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
            Assertions.assertEquals(mqEvent.getProjectId(), returnedMqEvent.getProjectId());
        }
    }

    @Test
    public void testClearAll(){
        serviceAdapter.clearAll();
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any(ClearAllMqEventInput.class));
    }
}
