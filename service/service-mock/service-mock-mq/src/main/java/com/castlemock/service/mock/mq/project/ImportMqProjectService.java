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

import com.castlemock.model.core.project.Project;
import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.utility.serializer.ExportContainerSerializer;
import com.castlemock.model.mock.mq.MqExportContainer;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.service.mock.mq.project.input.ImportMqProjectInput;
import com.castlemock.service.mock.mq.project.output.ImportMqProjectOutput;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ImportMqProjectService extends AbstractMqProjectService implements Service<ImportMqProjectInput, ImportMqProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    @SuppressWarnings("deprecation")
    public ServiceResult<ImportMqProjectOutput> process(final ServiceTask<ImportMqProjectInput> serviceTask) {
        final ImportMqProjectInput input = serviceTask.getInput();

        final MqExportContainer exportContainer = ExportContainerSerializer.deserialize(input.getProjectRaw(), MqExportContainer.class);
        final MqProject imported = exportContainer.getProject();
        // The owner comes with the file; a file without one gets the team of the user who imports.
        // The edit setting comes with it only for an administrator and for the owner team itself.
        final String ownerTeam = imported.getOwnerTeam().orElse(Project.cleanTeam(input.getImporterTeam()));
        final MqProject project = imported.toBuilder()
                .ownerTeam(ownerTeam)
                .ownerOnly(imported.isOwnerOnly() && (input.isImporterAdmin()
                        || (ownerTeam != null && ownerTeam.equalsIgnoreCase(Project.cleanTeam(input.getImporterTeam())))))
                .build();

        if(this.repository.exists(project.getId())){
            throw new IllegalArgumentException("A project with the following key already exists: " + project.getId());
        }

        this.repository.save(project);

        for(MqChannel channel : exportContainer.getChannels()){
            if(this.channelRepository.exists(channel.getId())){
                throw new IllegalArgumentException("A channel with the following key already exists: " + channel.getId());
            }

            this.channelRepository.save(channel.toBuilder()
                    .currentResponseSequenceIndex(0)
                    .build());
        }

        for(MqMockResponse mockResponse : exportContainer.getMockResponses()){
            if(this.mockResponseRepository.exists(mockResponse.getId())){
                throw new IllegalArgumentException("A mocked response with the following key already exists: " + mockResponse.getId());
            }

            this.mockResponseRepository.save(mockResponse);
        }

        return createServiceResult(ImportMqProjectOutput.builder()
                .project(project)
                .build());
    }
}
