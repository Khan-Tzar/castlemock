package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoServiceOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class ReadGrpcProtoServiceServiceTest {

    @Mock
    private GrpcProtoServiceRepository protoServiceRepository;

    @Mock
    private GrpcMethodRepository methodRepository;

    @Mock
    private com.castlemock.repository.grpc.project.GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadGrpcProtoServiceService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.builder().build();
        final GrpcMethod method = GrpcMethodTestBuilder.builder().build();
        final String projectId = "GRPC PROJECT";

        final ReadGrpcProtoServiceInput input = ReadGrpcProtoServiceInput.builder()
                .projectId(projectId)
                .protoServiceId(protoService.getId())
                .build();
        final ServiceTask<ReadGrpcProtoServiceInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(protoServiceRepository.findOne(protoService.getId())).thenReturn(Optional.of(protoService));
        Mockito.when(methodRepository.findWithProtoServiceId(protoService.getId())).thenReturn(List.of(method));
        final ServiceResult<ReadGrpcProtoServiceOutput> result = service.process(serviceTask);

        Mockito.verify(protoServiceRepository, Mockito.times(1)).findOne(protoService.getId());
        Mockito.verify(methodRepository, Mockito.times(1)).findWithProtoServiceId(protoService.getId());

        Assertions.assertNotNull(result.getOutput());

        final GrpcProtoService returnedGrpcProtoService = result.getOutput().getProtoService()
                .orElse(null);

        assertNotNull(returnedGrpcProtoService);
        Assertions.assertEquals(protoService.toBuilder()
                .methods(List.of(method))
                .build(), returnedGrpcProtoService);
    }

    @Test
    public void testMethodsWithoutAnEnabledResponseAreMarked() {
        final GrpcProtoService protoService = GrpcProtoServiceTestBuilder.builder().build();
        final GrpcMethod answered = GrpcMethodTestBuilder.builder().id("answered").build();
        final GrpcMethod allDisabled = GrpcMethodTestBuilder.builder().id("allDisabled").build();
        final GrpcMethod none = GrpcMethodTestBuilder.builder().id("none").build();
        final GrpcMethod forwarding = GrpcMethodTestBuilder.builder().id("forwarding")
                .automaticForward(Boolean.TRUE).build();
        final GrpcMethod echo = GrpcMethodTestBuilder.builder().id("echo")
                .status(com.castlemock.model.mock.grpc.domain.GrpcMethodStatus.ECHO).build();
        final com.castlemock.model.mock.grpc.domain.GrpcMockResponse enabled =
                com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder.builder().build();
        final com.castlemock.model.mock.grpc.domain.GrpcMockResponse disabled =
                com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder.builder()
                        .status(com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus.DISABLED).build();

        Mockito.when(protoServiceRepository.findOne(protoService.getId())).thenReturn(Optional.of(protoService));
        Mockito.when(methodRepository.findWithProtoServiceId(protoService.getId()))
                .thenReturn(List.of(answered, allDisabled, none, forwarding, echo));
        Mockito.when(mockResponseRepository.findWithMethodId("answered")).thenReturn(List.of(disabled, enabled));
        Mockito.when(mockResponseRepository.findWithMethodId("allDisabled")).thenReturn(List.of(disabled, disabled));

        final GrpcProtoService result = service.process(ServiceTask.of(ReadGrpcProtoServiceInput.builder()
                .projectId("GRPC PROJECT")
                .protoServiceId(protoService.getId())
                .build(), "user")).getOutput().getProtoService().orElseThrow();

        Assertions.assertEquals(List.of(false, true, true, false, false), result.getMethods().stream()
                .map(method -> method.getNoEnabledMockResponse().orElseThrow())
                .toList());
    }

}
