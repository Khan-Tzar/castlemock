package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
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

public class ReadGrpcProjectServiceTest {

    @Mock
    private GrpcProjectRepository repository;

    @Mock
    private GrpcProtoServiceRepository protoServiceRepository;

    @Mock
    private GrpcProtoFileRepository resourceRepository;

    @Mock
    private GrpcMethodRepository methodRepository;

    @InjectMocks
    private ReadGrpcProjectService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProject project = GrpcProjectTestBuilder.builder().build();
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.builder().build();
        final GrpcProtoFile resource = GrpcProtoFileTestBuilder.builder().build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder().build();

        final ReadGrpcProjectInput input = ReadGrpcProjectInput.builder()
                .projectId(project.getId())
                .build();
        final ServiceTask<ReadGrpcProjectInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(protoServiceRepository.findWithProjectId(project.getId())).thenReturn(List.of(protoService));
        Mockito.when(resourceRepository.findWithProjectId(project.getId())).thenReturn(Collections.singletonList(resource));
        Mockito.when(methodRepository.findWithProtoServiceId(protoService.getId())).thenReturn(List.of(method));
        final ServiceResult<ReadGrpcProjectOutput> result = service.process(serviceTask);

        Mockito.verify(repository, Mockito.times(1)).findOne(project.getId());
        Mockito.verify(protoServiceRepository, Mockito.times(1)).findWithProjectId(project.getId());
        Mockito.verify(resourceRepository, Mockito.times(1)).findWithProjectId(project.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).findWithProtoServiceId(protoService.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcProject grpcProject = result.getOutput().getProject()
                .orElse(null);

        Assertions.assertNotNull(grpcProject);
        Assertions.assertEquals(project, grpcProject);
    }

}
