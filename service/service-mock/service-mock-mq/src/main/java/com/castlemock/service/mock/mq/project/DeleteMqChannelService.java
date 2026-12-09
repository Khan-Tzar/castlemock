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
import com.castlemock.service.mock.mq.project.input.DeleteMqChannelInput;
import com.castlemock.service.mock.mq.project.output.DeleteMqChannelOutput;

/**
 * Deletes a channel together with its mock responses
 * @since 2.2
 */
@org.springframework.stereotype.Service
public class DeleteMqChannelService extends AbstractMqProjectService implements Service<DeleteMqChannelInput, DeleteMqChannelOutput> {

    @Override
    public ServiceResult<DeleteMqChannelOutput> process(final ServiceTask<DeleteMqChannelInput> serviceTask) {
        final DeleteMqChannelInput input = serviceTask.getInput();
        return createServiceResult(DeleteMqChannelOutput.builder()
                .channel(this.channelRepository.findOne(input.getChannelId())
                        .filter(channel -> channel.getProjectId().equals(input.getProjectId()))
                        .flatMap(channel -> this.deleteChannel(channel.getId()))
                        .orElse(null))
                .build());
    }
}
