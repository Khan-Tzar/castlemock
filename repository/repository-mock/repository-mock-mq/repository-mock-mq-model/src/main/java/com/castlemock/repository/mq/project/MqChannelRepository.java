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

import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface MqChannelRepository extends Repository<MqChannel, String> {

    void deleteWithProjectId(String projectId);

    List<MqChannel> findWithProjectId(String projectId);

    /**
     * The method provides the functionality to find a message queue channel with a specific name
     * @param mqProjectId The id of the project.
     * @param mqChannelName The name of the channel that should be retrieved
     * @return A message queue channel that matches the search criteria. If no channel matches the provided
     * name then null will be returned.
     */
    Optional<MqChannel> findWithName(String mqProjectId, String mqChannelName);

    /**
     * Retrieve the id of the project
     * for the {@link MqChannel} with the provided id.
     * @param channelId The id of the {@link MqChannel}.
     * @return The id of the project.
     * @since 1.20
     */
    String getProjectId(String channelId);

}
