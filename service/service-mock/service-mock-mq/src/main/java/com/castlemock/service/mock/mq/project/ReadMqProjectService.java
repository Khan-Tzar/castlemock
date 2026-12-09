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
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.service.mock.mq.project.input.ReadMqProjectInput;
import com.castlemock.service.mock.mq.project.output.ReadMqProjectOutput;
import com.google.common.base.Preconditions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadMqProjectService extends AbstractMqProjectService implements Service<ReadMqProjectInput, ReadMqProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadMqProjectOutput> process(final ServiceTask<ReadMqProjectInput> serviceTask) {
        final ReadMqProjectInput input = serviceTask.getInput();
        final Optional<MqProject> project = find(input.getProjectId())
                .map(this::prepareMqProject);
        return createServiceResult(ReadMqProjectOutput.builder()
                .project(project.orElse(null))
                .build());
    }

    private MqProject prepareMqProject(final MqProject project) {
        final List<MqChannel> channels = this.channelRepository.findWithProjectId(project.getId())
                .stream()
                .map(channel -> channel.toBuilder()
                        .noEnabledMockResponse(hasNoEnabledMockResponse(channel,
                                this.mockResponseRepository.findWithChannelId(channel.getId())))
                        .build())
                .toList();

        return project.toBuilder()
                .channels(channels)
                .statusCount(getMqChannelStatusCount(channels))
                .brokerPasswordSet(this.secrets.isSet(project.getId()))
                .build();
    }

    /**
     * Count the channel statuses
     * @param mqChannels The list of channels, which status will be counted
     * @return The result of the status count
     */
    private Map<MqChannelStatus, Integer> getMqChannelStatusCount(final List<MqChannel> mqChannels){
        Preconditions.checkNotNull(mqChannels, "The channel list cannot be null");
        final Map<MqChannelStatus, Integer> statuses = new HashMap<>();

        for(MqChannelStatus mqChannelStatus : MqChannelStatus.values()){
            statuses.put(mqChannelStatus, 0);
        }
        for(MqChannel mqChannel : mqChannels){
            MqChannelStatus mqChannelStatus = mqChannel.getStatus();
            statuses.put(mqChannelStatus, statuses.get(mqChannelStatus)+1);
        }
        return statuses;
    }
}
