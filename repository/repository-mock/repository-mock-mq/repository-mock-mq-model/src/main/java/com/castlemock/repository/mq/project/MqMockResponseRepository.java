/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.repository.mq.project;

import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.repository.Repository;

import java.util.List;

public interface MqMockResponseRepository extends Repository<MqMockResponse, String> {

    void deleteWithChannelId(String channelId);

    List<MqMockResponse> findWithChannelId(String channelId);

    /**
     * Retrieve the {@link com.castlemock.model.mock.mq.domain.MqChannel} id
     * for the {@link MqMockResponse} with the provided id.
     * @param mockResponseId The id of the {@link MqMockResponse}.
     * @return The id of the channel.
     * @since 1.20
     */
    String getChannelId(String mockResponseId);

}
