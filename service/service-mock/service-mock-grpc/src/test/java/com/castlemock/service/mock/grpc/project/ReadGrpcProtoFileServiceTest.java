package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoFileOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

public class ReadGrpcProtoFileServiceTest {

    @Mock
    private GrpcProtoFileRepository resourceRepository;

    @InjectMocks
    private ReadGrpcProtoFileService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProtoFile resource = GrpcProtoFileTestBuilder.builder().build();
        final String projectId = "GRPC PROJECT";

        final ReadGrpcProtoFileInput input = ReadGrpcProtoFileInput.builder()
                .projectId(projectId)
                .resourceId(resource.getId())
                .build();
        final ServiceTask<ReadGrpcProtoFileInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(resourceRepository.findOne(resource.getId())).thenReturn(Optional.of(resource));
        final ServiceResult<ReadGrpcProtoFileOutput> result = service.process(serviceTask);

        Mockito.verify(resourceRepository, Mockito.times(1)).findOne(resource.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcProtoFile returnedGrpcProtoFile = result.getOutput().getResource()
                .orElse(null);

        Assertions.assertNotNull(returnedGrpcProtoFile);
        Assertions.assertEquals(resource, returnedGrpcProtoFile);
    }

}
