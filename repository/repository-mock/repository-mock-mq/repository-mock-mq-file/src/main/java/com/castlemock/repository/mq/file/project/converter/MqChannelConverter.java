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

package com.castlemock.repository.mq.file.project.converter;

import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.repository.mq.file.project.model.MqChannelFile;

public final class MqChannelConverter {

    private MqChannelConverter() {

    }

    public static MqChannelFile toMqChannelFile(final MqChannel mqChannel) {
        return MqChannelFile.builder()
                .id(mqChannel.getId())
                .name(mqChannel.getName())
                .projectId(mqChannel.getProjectId())
                .responseStrategy(mqChannel.getResponseStrategy())
                .status(mqChannel.getStatus())
                .currentResponseSequenceIndex(mqChannel.getCurrentResponseSequenceIndex())
                .replyDestination(mqChannel.getReplyDestination()
                        .orElse(null))
                .requestDestination(mqChannel.getRequestDestination()
                        .orElse(null))
                .defaultMockResponseId(mqChannel.getDefaultMockResponseId()
                        .orElse(null))
                .simulateNetworkDelay(mqChannel.getSimulateNetworkDelay()
                        .orElse(null))
                .networkDelay(mqChannel.getNetworkDelay()
                        .orElse(null))
                .topic(mqChannel.getTopic()
                        .orElse(null))
                .build();
    }

}
