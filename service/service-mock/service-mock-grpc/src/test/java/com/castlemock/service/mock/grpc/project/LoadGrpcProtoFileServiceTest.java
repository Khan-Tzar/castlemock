package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.mock.grpc.project.input.LoadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.output.LoadGrpcProtoFileOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

public class LoadGrpcProtoFileServiceTest {


    @Mock
    private GrpcProtoFileRepository resourceRepository;

    @InjectMocks
    private LoadGrpcProtoFileService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProtoFile grpcProtoFile = GrpcProtoFileTestBuilder.builder().build();
        final String resourceContent = "Resource content";
        Mockito.when(resourceRepository.loadGrpcProtoFile(grpcProtoFile.getId())).thenReturn(resourceContent);


        final LoadGrpcProtoFileInput input = LoadGrpcProtoFileInput.builder()
                .projectId("Project id")
                .resourceId(grpcProtoFile.getId())
                .build();
        final ServiceTask<LoadGrpcProtoFileInput> serviceTask = ServiceTask.of(input, "user");
        final ServiceResult<LoadGrpcProtoFileOutput> serviceResult = service.process(serviceTask);

        Assertions.assertNotNull(serviceResult.getOutput());

        final String content = serviceResult.getOutput().getResource()
                .orElse(null);

        Assertions.assertNotNull(content);
        Assertions.assertEquals(resourceContent, content);

        Mockito.verify(resourceRepository, Mockito.times(1)).loadGrpcProtoFile(grpcProtoFile.getId());
    }
}
