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
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;
import com.castlemock.service.mock.mq.project.input.CreateMqChannelInput;
import com.castlemock.service.mock.mq.project.output.CreateMqChannelOutput;

/**
 * Creates a channel: what Castle Mock reads from one queue or topic and, when a reply
 * destination is given, answers on another.
 * @since 2.2
 */
@org.springframework.stereotype.Service
public class CreateMqChannelService extends AbstractMqProjectService implements Service<CreateMqChannelInput, CreateMqChannelOutput> {

    @Override
    public ServiceResult<CreateMqChannelOutput> process(final ServiceTask<CreateMqChannelInput> serviceTask) {
        final CreateMqChannelInput input = serviceTask.getInput();
        final String name = input.getName().strip();
        final String reads = input.getRequestDestination().map(String::strip).filter(text -> !text.isEmpty()).orElse(null);
        final String sends = input.getReplyDestination().map(String::strip).filter(text -> !text.isEmpty()).orElse(null);
        if (name.isEmpty() || (reads == null && sends == null)) {
            throw new IllegalArgumentException("A channel has a name and a destination: one it reads, one it sends to, or both");
        }
        if (this.repository.findOne(input.getProjectId()).isEmpty()) {
            throw new IllegalArgumentException("Unable to find the project of the channel");
        }
        if (this.channelRepository.findWithName(input.getProjectId(), name).isPresent()) {
            throw new IllegalArgumentException("The project has a channel with this name already");
        }
        // A new channel does not read yet: it is switched on when its responses are ready
        final MqChannel channel = this.channelRepository.save(MqChannel.builder()
                .id(IdUtility.generateId())
                .name(name)
                .projectId(input.getProjectId())
                .requestDestination(reads)
                .replyDestination(sends)
                .topic(input.getTopic().orElse(false))
                .status(MqChannelStatus.DISABLED)
                .responseStrategy(MqResponseStrategy.RANDOM)
                .currentResponseSequenceIndex(0)
                .simulateNetworkDelay(false)
                .build());
        return createServiceResult(CreateMqChannelOutput.builder()
                .channel(channel)
                .build());
    }
}
