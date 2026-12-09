package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqMockResponseTestBuilder;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import com.castlemock.repository.mq.project.MqChannelRepository;
import com.castlemock.service.mock.mq.project.input.ReadMqChannelInput;
import com.castlemock.service.mock.mq.project.output.ReadMqChannelOutput;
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

public class ReadMqChannelServiceTest {

    @Mock
    private MqChannelRepository channelRepository;

    @Mock
    private MqMockResponseRepository mockResponseRepository;

    @InjectMocks
    private ReadMqChannelService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final MqChannel channel = MqChannelTestBuilder.builder().build();
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.builder().build();
        final String projectId = "MQ PROJECT";

        final ReadMqChannelInput input = ReadMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channel.getId())
                .build();
        final ServiceTask<ReadMqChannelInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(channelRepository.findOne(channel.getId())).thenReturn(Optional.of(channel));
        Mockito.when(mockResponseRepository.findWithChannelId(channel.getId())).thenReturn(Collections.singletonList(mockResponse));
        final ServiceResult<ReadMqChannelOutput> result = service.process(serviceTask);

        Mockito.verify(channelRepository, Mockito.times(1)).findOne(channel.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithChannelId(channel.getId());

        Assertions.assertNotNull(result.getOutput());

        final MqChannel returnedMqChannel = result.getOutput().getChannel()
                .orElse(null);

        Assertions.assertNotNull(returnedMqChannel);
        Assertions.assertEquals(channel.toBuilder()
                .mockResponses(List.of(mockResponse))
                .build(), returnedMqChannel);
        Assertions.assertNull(channel.getDefaultResponseName().orElse(null));
    }

    @Test
    public void testProcessWithDefaultXPathResponse(){
        final MqMockResponse mockResponse = MqMockResponseTestBuilder.builder().build();
        final MqChannel channel = MqChannelTestBuilder.builder()
                .defaultMockResponseId(mockResponse.getId())
                .build();
        final String projectId = "MQ PROJECT";

        final ReadMqChannelInput input = ReadMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channel.getId())
                .build();
        final ServiceTask<ReadMqChannelInput> serviceTask = ServiceTask.of(input, "user");

        Mockito.when(channelRepository.findOne(channel.getId())).thenReturn(Optional.of(channel));
        Mockito.when(mockResponseRepository.findWithChannelId(channel.getId())).thenReturn(List.of(mockResponse));
        final ServiceResult<ReadMqChannelOutput> result = service.process(serviceTask);

        Mockito.verify(channelRepository, Mockito.times(1)).findOne(channel.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).findWithChannelId(channel.getId());

        Assertions.assertNotNull(result.getOutput());

        final MqChannel returnedMqChannel = result.getOutput().getChannel()
                .orElse(null);

        Assertions.assertNotNull(returnedMqChannel);
        Assertions.assertEquals(channel.toBuilder()
                .defaultResponseName(mockResponse.getName())
                .mockResponses(List.of(mockResponse))
                .build(), returnedMqChannel);
    }

}
