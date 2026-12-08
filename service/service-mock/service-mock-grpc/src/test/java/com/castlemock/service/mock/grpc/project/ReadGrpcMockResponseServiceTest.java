package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMockResponseOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

public class ReadGrpcMockResponseServiceTest {

    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadGrpcMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder().build();
        final String projectId = "GRPC PROJECT";
        final String protoServiceId = "GRPC PORT";
        final String methodId = "OPERATION ID";

        final ReadGrpcMockResponseInput input = ReadGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(mockResponse.getId())
                .build();
        final ServiceTask<ReadGrpcMockResponseInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));
        final ServiceResult<ReadGrpcMockResponseOutput> result = service.process(serviceTask);

        Mockito.verify(mockResponseRepository, Mockito.times(1)).findOne(mockResponse.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcMockResponse returnedGrpcMockResponse = result.getOutput().getMockResponse()
                .orElse(null);

        Assertions.assertNotNull(returnedGrpcMockResponse);
        Assertions.assertEquals(mockResponse, returnedGrpcMockResponse);
    }

}
