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

package com.castlemock.web.mock.mq.model;

import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;

public final class UpdateMqChannelRequestTestBuilder {

    private UpdateMqChannelRequestTestBuilder() {

    }

    public static UpdateMqChannelRequest.Builder builder() {
        return UpdateMqChannelRequest.builder()
                .name("Orders")
                .requestDestination("orders.in")
                .replyDestination("orders.out")
                .topic(Boolean.FALSE)
                .defaultMockResponseId(null)
                .networkDelay(1000L)
                .responseStrategy(MqResponseStrategy.SEQUENCE)
                .simulateNetworkDelay(Boolean.FALSE)
                .status(MqChannelStatus.MOCKED);
    }

    public static UpdateMqChannelRequest build() {
        return builder().build();
    }

}
