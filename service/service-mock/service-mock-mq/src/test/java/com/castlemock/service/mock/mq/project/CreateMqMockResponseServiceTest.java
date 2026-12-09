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

import com.castlemock.model.core.ServiceResult;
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
import com.castlemock.service.mock.mq.project.input.CreateMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.CreateMqMockResponseOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class CreateMqMockResponseServiceTest {


    @Mock
    private MqMockResponseRepository repository;

    @InjectMocks
    private CreateMqMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqProject mqProject = MqProjectTestBuilder.builder().build();
        final MqProtoService mqProtoService = MqProtoServiceTestBuilder.builder().build();
        final MqChannel mqChannel = MqChannelTestBuilder.builder().build();
        final MqMockResponse mqMockResponse = MqMockResponseTestBuilder.builder().build();

        Mockito.when(repository.save(Mockito.any())).thenReturn(mqMockResponse);

        final CreateMqMockResponseInput input = CreateMqMockResponseInput.builder()
                .projectId(mqProject.getId())
                .channelId(mqChannel.getId())
                .name(mqMockResponse.getName())
                .status(mqMockResponse.getStatus())
                .publishInterval(200)
                .build();
        final ServiceTask<CreateMqMockResponseInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<CreateMqMockResponseOutput> serviceResult = service.process(serviceTask);
        final CreateMqMockResponseOutput output = serviceResult.getOutput();

        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(MqMockResponse.class));
    }
}
