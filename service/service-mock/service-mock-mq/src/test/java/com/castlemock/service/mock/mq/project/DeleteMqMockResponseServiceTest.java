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
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProtoService;
import com.castlemock.model.mock.mq.domain.MqProtoServiceTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.service.mock.mq.project.input.DeleteMqMockResponseInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class DeleteMqMockResponseServiceTest {


    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @InjectMocks
    private DeleteMqMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqMockResponse mqMockResponse = MqMockResponseTestBuilder.builder().build();
        final MqChannel mqChannel = MqChannelTestBuilder.builder()
                .mockResponses(List.of(mqMockResponse))
                .build();
        final MqProtoService mqProtoService = MqProtoServiceTestBuilder.builder()
                .channels(List.of(mqChannel))
                .build();
        final MqProject mqProject = MqProjectTestBuilder.builder()
                .protoServices(List.of(mqProtoService))
                .build();

        Mockito.when(mockResponseRepository.delete(Mockito.any())).thenReturn(Optional.of(mqMockResponse));

        final DeleteMqMockResponseInput input = DeleteMqMockResponseInput.builder()
                .projectId(mqProject.getId())
                .channelId(mqChannel.getId())
                .mockResponseId(mqMockResponse.getId())
                .build();
        final ServiceTask<DeleteMqMockResponseInput> serviceTask = ServiceTask.of(input, "user");
        service.process(serviceTask);

        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(Mockito.anyString());
    }
}
