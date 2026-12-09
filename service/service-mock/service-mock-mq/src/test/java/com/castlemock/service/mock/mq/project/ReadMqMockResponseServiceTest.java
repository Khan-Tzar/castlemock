package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.service.mock.mq.project.input.ReadMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.ReadMqMockResponseOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

public class ReadMqMockResponseServiceTest {

    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadMqMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.builder().build();
        final String projectId = "MQ PROJECT";
        final String channelId = "OPERATION ID";

        final ReadMqMockResponseInput input = ReadMqMockResponseInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(mockResponse.getId())
                .build();
        final ServiceTask<ReadMqMockResponseInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));
        final ServiceResult<ReadMqMockResponseOutput> result = service.process(serviceTask);

        Mockito.verify(mockResponseRepository, Mockito.times(1)).findOne(mockResponse.getId());

        Assertions.assertNotNull(result.getOutput());

        final MqMockResponse returnedMqMockResponse = result.getOutput().getMockResponse()
                .orElse(null);

        Assertions.assertNotNull(returnedMqMockResponse);
        Assertions.assertEquals(mockResponse, returnedMqMockResponse);
    }

}
