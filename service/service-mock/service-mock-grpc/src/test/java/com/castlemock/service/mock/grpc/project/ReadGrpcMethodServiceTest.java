package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMethodOutput;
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

public class ReadGrpcMethodServiceTest {

    @Mock
    private GrpcMethodRepository methodRepository;

    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadGrpcMethodService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcMethod method = GrpcMethodTestBuilder.builder().build();
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder().build();
        final String projectId = "GRPC PROJECT";
        final String protoServiceId = "GRPC PORT";

        final ReadGrpcMethodInput input = ReadGrpcMethodInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .build();
        final ServiceTask<ReadGrpcMethodInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(methodRepository.findOne(method.getId())).thenReturn(Optional.of(method));
        Mockito.when(mockResponseRepository.findWithMethodId(method.getId())).thenReturn(Collections.singletonList(mockResponse));
        final ServiceResult<ReadGrpcMethodOutput> result = service.process(serviceTask);

        Mockito.verify(methodRepository, Mockito.times(1)).findOne(method.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithMethodId(method.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcMethod returnedGrpcMethod = result.getOutput().getMethod()
                .orElse(null);

        Assertions.assertNotNull(returnedGrpcMethod);
        Assertions.assertEquals(method.toBuilder()
                .mockResponses(List.of(mockResponse))
                .build(), returnedGrpcMethod);
        Assertions.assertNull(method.getDefaultResponseName().orElse(null));
    }

    @Test
    public void testProcessWithDefaultXPathResponse(){
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder().build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder()
                .defaultMockResponseId(mockResponse.getId())
                .build();
        final String projectId = "GRPC PROJECT";
        final String protoServiceId = "GRPC PORT";

        final ReadGrpcMethodInput input = ReadGrpcMethodInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method.getId())
                .build();
        final ServiceTask<ReadGrpcMethodInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(methodRepository.findOne(method.getId())).thenReturn(Optional.of(method));
        Mockito.when(mockResponseRepository.findWithMethodId(method.getId())).thenReturn(List.of(mockResponse));
        final ServiceResult<ReadGrpcMethodOutput> result = service.process(serviceTask);

        Mockito.verify(methodRepository, Mockito.times(1)).findOne(method.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithMethodId(method.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcMethod returnedGrpcMethod = result.getOutput().getMethod()
                .orElse(null);

        Assertions.assertNotNull(returnedGrpcMethod);
        Assertions.assertEquals(method.toBuilder()
                .defaultResponseName(mockResponse.getName())
                .mockResponses(List.of(mockResponse))
                .build(), returnedGrpcMethod);
    }

}
