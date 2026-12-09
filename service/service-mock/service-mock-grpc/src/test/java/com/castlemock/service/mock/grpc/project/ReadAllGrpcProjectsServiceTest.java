package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.service.mock.grpc.project.input.ReadAllGrpcProjectsInput;
import com.castlemock.service.mock.grpc.project.output.ReadAllGrpcProjectsOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;

public class ReadAllGrpcProjectsServiceTest {

    @Mock
    private GrpcProjectRepository repository;

    @InjectMocks
    private ReadAllGrpcProjectsService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject project = GrpcProjectTestBuilder.builder().build();
        final List<GrpcProject> projects = List.of(project);

        final ReadAllGrpcProjectsInput input = ReadAllGrpcProjectsInput.builder().build();
        final ServiceTask<ReadAllGrpcProjectsInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(repository.findAll()).thenReturn(projects);
        final ServiceResult<ReadAllGrpcProjectsOutput> result = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).findAll();

        Assertions.assertNotNull(result.getOutput());
        Assertions.assertEquals(projects, result.getOutput().getProjects());
    }

}
