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
import com.castlemock.model.mock.mq.domain.MqProtoFile;
import com.castlemock.model.mock.mq.domain.MqProtoFileTestBuilder;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqProtoServiceRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.repository.mq.project.MqProtoFileRepository;
import com.castlemock.service.mock.mq.project.input.DeleteMqProjectInput;
import com.castlemock.service.mock.mq.project.output.DeleteMqProjectOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class DeleteMqProjectServiceTest {


    @Mock
    private MqProtoServiceRepository protoServiceRepository;

    @Mock
    private MqProjectRepository repository;

    @Mock
    private MqChannelRepository channelRepository;

    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @Mock
    private MqProtoFileRepository resourceRepository;

    @InjectMocks
    private DeleteMqProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqProject mqProject = MqProjectTestBuilder.builder().build();
        final MqProtoService mqProtoService = MqProtoServiceTestBuilder.builder().build();
        final MqChannel mqChannel = MqChannelTestBuilder.builder().build();
        final MqProtoFile mqProtoFile = MqProtoFileTestBuilder.builder().build();
        final MqMockResponse mqMockResponse = MqMockResponseTestBuilder.builder().build();

        Mockito.when(repository.delete(mqProject.getId())).thenReturn(Optional.of(mqProject));
        Mockito.when(protoServiceRepository.findWithProjectId(mqProject.getId())).thenReturn(List.of(mqProtoService));
        Mockito.when(resourceRepository.findWithProjectId(mqProject.getId())).thenReturn(Collections.singletonList(mqProtoFile));
        Mockito.when(mockResponseRepository.findWithChannelId(mqChannel.getId())).thenReturn(List.of(mqMockResponse));

        final DeleteMqProjectInput input = DeleteMqProjectInput.builder()
                .projectId(mqProject.getId())
                .build();
        final ServiceTask<DeleteMqProjectInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<DeleteMqProjectOutput> serviceResult = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).delete(mqProject.getId());
        Mockito.verify(protoServiceRepository, Mockito.times(1)).delete(mqProtoService.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).delete(mqProtoFile.getId());
        Mockito.verify(channelRepository, Mockito.times(1)).delete(mqChannel.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).delete(mqMockResponse.getId());

        Mockito.verify(protoServiceRepository, Mockito.times(1)).findWithProjectId(mqProject.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).findWithProjectId(mqProject.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithChannelId(mqChannel.getId());
    }
}
