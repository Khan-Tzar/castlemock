package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProtoService;
import com.castlemock.model.mock.mq.domain.MqProtoServiceTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.model.mock.mq.domain.MqProtoFile;
import com.castlemock.model.mock.mq.domain.MqProtoFileTestBuilder;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.repository.mq.project.MqProtoServiceRepository;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.repository.mq.project.MqProtoFileRepository;
import com.castlemock.service.mock.mq.project.input.ReadMqProjectInput;
import com.castlemock.service.mock.mq.project.output.ReadMqProjectOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class ReadMqProjectServiceTest {

    @Mock
    private MqProjectRepository repository;

    @Mock
    private MqProtoServiceRepository protoServiceRepository;

    @Mock
    private MqProtoFileRepository resourceRepository;

    @Mock
    private MqChannelRepository channelRepository;

    @InjectMocks
    private ReadMqProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqProject project = MqProjectTestBuilder.builder().build();
        final MqProtoService protoService = MqProtoServiceTestBuilder.builder().build();
        final MqProtoFile resource = MqProtoFileTestBuilder.builder().build();
        final MqChannel channel = MqChannelTestBuilder.builder().build();

        final ReadMqProjectInput input = ReadMqProjectInput.builder()
                .projectId(project.getId())
                .build();
        final ServiceTask<ReadMqProjectInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(protoServiceRepository.findWithProjectId(project.getId())).thenReturn(List.of(protoService));
        Mockito.when(resourceRepository.findWithProjectId(project.getId())).thenReturn(Collections.singletonList(resource));
        final ServiceResult<ReadMqProjectOutput> result = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).findOne(project.getId());
        Mockito.verify(protoServiceRepository, Mockito.times(1)).findWithProjectId(project.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).findWithProjectId(project.getId());

        Assertions.assertNotNull(result.getOutput());

        final MqProject mqProject = result.getOutput().getProject()
                .orElse(null);

        Assertions.assertNotNull(mqProject);
        Assertions.assertEquals(project, mqProject);
    }

}
