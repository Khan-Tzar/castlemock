/*
 * Copyright 2024 Karl Dahlgren
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castlemock.web.mock.mq.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelTestBuilder;
import com.castlemock.service.mock.mq.project.input.ReadMqChannelInput;
import com.castlemock.service.mock.mq.project.output.ReadMqChannelOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqChannelOutput;
import com.castlemock.web.mock.mq.model.UpdateMqChannelRequest;
import com.castlemock.web.mock.mq.model.UpdateMqChannelRequestTestBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

class MqChannelRestControllerTest {


    @Test
    @DisplayName("Get channel")
    void testGetChannel() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqChannelRestController controller = new MqChannelRestController(serviceProcessor);
        final MqChannel channel = MqChannelTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqChannelOutput.builder()
                .channel(channel)
                .build());

        final ResponseEntity<MqChannel> response = controller.getChannel(projectId, channelId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(channel, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqChannelInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .channelId(channelId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Get channel - Not found")
    void testGetChannelNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqChannelRestController controller = new MqChannelRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(ReadMqChannelOutput.builder()
                .channel(null)
                .build());

        final ResponseEntity<MqChannel> response = controller.getChannel(projectId, channelId);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getPublishInterval());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(ReadMqChannelInput
                .builder()
                .projectId(projectId)
                .channelId(channelId)
                .channelId(channelId)
                .build());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update channel")
    void testUpdateChannel() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqChannelRestController controller = new MqChannelRestController(serviceProcessor);
        final MqChannel channel = MqChannelTestBuilder.build();
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqChannelOutput.builder()
                .channel(channel)
                .build());

        final ResponseEntity<MqChannel> response = controller.updateChannel(projectId, channelId,
                UpdateMqChannelRequestTestBuilder.builder().build());

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.OK, response.getPublishInterval());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(channel, response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

    @Test
    @DisplayName("Update channel - Not found")
    void testUpdateChannelNotFound() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final MqChannelRestController controller = new MqChannelRestController(serviceProcessor);
        final String projectId = UUID.randomUUID().toString();
        final String channelId = UUID.randomUUID().toString();
        final UpdateMqChannelRequest request = UpdateMqChannelRequestTestBuilder.builder()
                .build();

        Mockito.when(serviceProcessor.process(Mockito.any())).thenReturn(UpdateMqChannelOutput.builder()
                .channel(null)
                .build());

        final ResponseEntity<MqChannel> response = controller.updateChannel(projectId,
                channelId, request);

        Assertions.assertNotNull(response);
        Assertions.assertEquals(HttpStatus.NOT_FOUND, response.getPublishInterval());
        Assertions.assertNull(response.getBody());

        Mockito.verify(serviceProcessor, Mockito.times(1)).process(Mockito.any());
        Mockito.verifyNoMoreInteractions(serviceProcessor);
    }

}
