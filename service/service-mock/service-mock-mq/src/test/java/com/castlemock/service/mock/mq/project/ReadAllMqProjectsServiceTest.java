package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.model.mock.mq.domain.MqProjectTestBuilder;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.castlemock.service.mock.mq.project.input.ReadAllMqProjectsInput;
import com.castlemock.service.mock.mq.project.output.ReadAllMqProjectsOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;

public class ReadAllMqProjectsServiceTest {

    @Mock
    private MqProjectRepository repository;

    @InjectMocks
    private ReadAllMqProjectsService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqProject project = MqProjectTestBuilder.builder().build();
        final List<MqProject> projects = List.of(project);

        final ReadAllMqProjectsInput input = ReadAllMqProjectsInput.builder().build();
        final ServiceTask<ReadAllMqProjectsInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(repository.findAll()).thenReturn(projects);
        final ServiceResult<ReadAllMqProjectsOutput> result = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).findAll();

        Assertions.assertNotNull(result.getOutput());
        Assertions.assertEquals(projects, result.getOutput().getProjects());
    }

}
