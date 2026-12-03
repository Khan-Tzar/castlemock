package com.castlemock.service.mock.soap.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapOperationTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapPort;
import com.castlemock.model.mock.soap.domain.SoapPortTestBuilder;
import com.castlemock.repository.soap.project.SoapOperationRepository;
import com.castlemock.repository.soap.project.SoapPortRepository;
import com.castlemock.service.mock.soap.project.input.ReadSoapPortInput;
import com.castlemock.service.mock.soap.project.output.ReadSoapPortOutput;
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

public class ReadSoapPortServiceTest {

    @Mock
    private SoapPortRepository portRepository;

    @Mock
    private SoapOperationRepository operationRepository;

    @Mock
    private com.castlemock.repository.soap.project.SoapMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadSoapPortService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final SoapPort port = SoapPortTestBuilder.builder().build();
        final SoapOperation operation = SoapOperationTestBuilder.builder().build();
        final String projectId = "SOAP PROJECT";

        final ReadSoapPortInput input = ReadSoapPortInput.builder()
                .projectId(projectId)
                .portId(port.getId())
                .build();
        final ServiceTask<ReadSoapPortInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(portRepository.findOne(port.getId())).thenReturn(Optional.of(port));
        Mockito.when(operationRepository.findWithPortId(port.getId())).thenReturn(List.of(operation));
        final ServiceResult<ReadSoapPortOutput> result = service.process(serviceTask);

        Mockito.verify(portRepository, Mockito.times(1)).findOne(port.getId());
        Mockito.verify(operationRepository, Mockito.times(1)).findWithPortId(port.getId());

        Assertions.assertNotNull(result.getOutput());

        final SoapPort returnedSoapPort = result.getOutput().getPort()
                .orElse(null);

        assertNotNull(returnedSoapPort);
        Assertions.assertEquals(port.toBuilder()
                .operations(List.of(operation))
                .build(), returnedSoapPort);
    }

    @Test
    public void testOperationsWithoutAnEnabledResponseAreMarked() {
        final SoapPort port = SoapPortTestBuilder.builder().build();
        final SoapOperation answered = SoapOperationTestBuilder.builder().id("answered").build();
        final SoapOperation allDisabled = SoapOperationTestBuilder.builder().id("allDisabled").build();
        final SoapOperation none = SoapOperationTestBuilder.builder().id("none").build();
        final SoapOperation forwarding = SoapOperationTestBuilder.builder().id("forwarding")
                .automaticForward(Boolean.TRUE).build();
        final SoapOperation echo = SoapOperationTestBuilder.builder().id("echo")
                .status(com.castlemock.model.mock.soap.domain.SoapOperationStatus.ECHO).build();
        final com.castlemock.model.mock.soap.domain.SoapMockResponse enabled =
                com.castlemock.model.mock.soap.domain.SoapMockResponseTestBuilder.builder().build();
        final com.castlemock.model.mock.soap.domain.SoapMockResponse disabled =
                com.castlemock.model.mock.soap.domain.SoapMockResponseTestBuilder.builder()
                        .status(com.castlemock.model.mock.soap.domain.SoapMockResponseStatus.DISABLED).build();

        Mockito.when(portRepository.findOne(port.getId())).thenReturn(Optional.of(port));
        Mockito.when(operationRepository.findWithPortId(port.getId()))
                .thenReturn(List.of(answered, allDisabled, none, forwarding, echo));
        Mockito.when(mockResponseRepository.findWithOperationId("answered")).thenReturn(List.of(disabled, enabled));
        Mockito.when(mockResponseRepository.findWithOperationId("allDisabled")).thenReturn(List.of(disabled, disabled));

        final SoapPort result = service.process(ServiceTask.of(ReadSoapPortInput.builder()
                .projectId("SOAP PROJECT")
                .portId(port.getId())
                .build(), "user")).getOutput().getPort().orElseThrow();

        Assertions.assertEquals(List.of(false, true, true, false, false), result.getOperations().stream()
                .map(operation -> operation.getNoEnabledMockResponse().orElseThrow())
                .toList());
    }

}
