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

package com.castlemock.model.mock.mq.domain;


import java.util.List;

public final class MqChannelTestBuilder {

    private MqChannelTestBuilder() {

    }

    public static MqChannel.Builder builder(){
        return MqChannel.builder()
                .currentResponseSequenceIndex(0)
                .defaultMockResponseId(null)
                .defaultResponseName(null)
                .id("MQ CHANNEL")
                .mockResponses(List.of())
                .name("Mq channel name")
                .networkDelay(1000L)
                .projectId("project id")
                .requestDestination("orders.in")
                .topic(Boolean.FALSE)
                .responseStrategy(MqResponseStrategy.SEQUENCE)
                .simulateNetworkDelay(Boolean.FALSE)
                .status(MqChannelStatus.MOCKED);
    }

    public static MqChannel build() {
        return builder().build();

    }

}
