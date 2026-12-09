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
import com.castlemock.model.core.utility.serializer.ExportContainerSerializer;
import com.castlemock.model.mock.mq.MqExportContainer;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.service.mock.mq.project.input.ExportMqProjectInput;
import com.castlemock.service.mock.mq.project.output.ExportMqProjectOutput;


import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ExportMqProjectService extends AbstractMqProjectService implements Service<ExportMqProjectInput, ExportMqProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ExportMqProjectOutput> process(final ServiceTask<ExportMqProjectInput> serviceTask) {
        final ExportMqProjectInput input = serviceTask.getInput();
        final List<String> leftOut = new ArrayList<>();
        final Optional<String> serialized = repository.findOne(input.getProjectId())
                .map(this::exportProject);

        return createServiceResult(ExportMqProjectOutput.builder()
                .project(serialized.orElse(null))
                .leftOut(leftOut)
                .build());
    }

    private String exportProject(final MqProject mqProject) {
        final List<MqChannel> channels = this.channelRepository.findWithProjectId(mqProject.getId());
        final List<MqMockResponse> mockResponses = new ArrayList<>();
        for (MqChannel channel : channels) {
            mockResponses.addAll(this.mockResponseRepository.findWithChannelId(channel.getId()));
        }

        final MqExportContainer exportContainer = MqExportContainer.builder()
                // Whether a password is kept is a fact of this server, not of the project
                .project(mqProject.toBuilder().brokerPasswordSet(null).build())
                .channels(channels)
                .mockResponses(mockResponses)
                .build();

        return ExportContainerSerializer.serialize(exportContainer);
    }

}
