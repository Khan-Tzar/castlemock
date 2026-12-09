/*
 * Copyright 2015 Karl Dahlgren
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

package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.service.mock.mq.project.input.UpdateMqChannelInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqChannelOutput;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class UpdateMqChannelService extends AbstractMqProjectService implements Service<UpdateMqChannelInput, UpdateMqChannelOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<UpdateMqChannelOutput> process(final ServiceTask<UpdateMqChannelInput> serviceTask) {
        final UpdateMqChannelInput input = serviceTask.getInput();
        final Optional<MqChannel> updatedMqChannel = this.channelRepository.findOne(input.getChannelId())
                .filter(mqChannel -> mqChannel.getProjectId().equals(input.getProjectId()))
                .map(mqChannel -> mqChannel.toBuilder()
                        .name(input.getName().strip())
                        .requestDestination(input.getRequestDestination().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .replyDestination(input.getReplyDestination().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .topic(input.getTopic().orElse(false))
                        .status(input.getStatus())
                        .responseStrategy(input.getResponseStrategy())
                        .simulateNetworkDelay(input.getSimulateNetworkDelay()
                                .orElse(false))
                        .networkDelay(input.getNetworkDelay()
                                .orElse(null))
                        .defaultMockResponseId(input.getDefaultMockResponseId()
                                .orElse(null))
                        .build())
                .map(mqChannel -> this.channelRepository.update(input.getChannelId(), mqChannel));
        return createServiceResult(UpdateMqChannelOutput.builder()
                .channel(updatedMqChannel.orElse(null))
                .build());
    }
}
