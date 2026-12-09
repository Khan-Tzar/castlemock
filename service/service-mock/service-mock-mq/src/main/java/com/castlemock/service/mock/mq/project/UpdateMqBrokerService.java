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
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.service.mock.mq.project.input.UpdateMqBrokerInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqBrokerOutput;

import java.util.Date;
import java.util.Optional;

/**
 * Sets the connection of a project to its broker. The password is kept apart from the project
 * (see {@link com.castlemock.service.mock.mq.secret.MqSecrets}): a request without a password
 * leaves the kept one as it is, an empty password takes it away.
 * @since 2.2
 */
@org.springframework.stereotype.Service
public class UpdateMqBrokerService extends AbstractMqProjectService implements Service<UpdateMqBrokerInput, UpdateMqBrokerOutput> {

    @Override
    public ServiceResult<UpdateMqBrokerOutput> process(final ServiceTask<UpdateMqBrokerInput> serviceTask) {
        final UpdateMqBrokerInput input = serviceTask.getInput();
        final Optional<MqProject> project = find(input.getProjectId())
                .map(found -> this.repository.update(found.getId(), found.toBuilder()
                        .brokerType(input.getBrokerType().orElse(null))
                        .brokerUrl(input.getBrokerUrl().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .brokerUser(input.getBrokerUser().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .updated(new Date())
                        .build()));
        project.ifPresent(found -> input.getBrokerPassword()
                .ifPresent(password -> this.secrets.save(found.getId(), password)));
        return createServiceResult(UpdateMqBrokerOutput.builder()
                .project(project.map(found -> found.toBuilder()
                        .brokerPasswordSet(this.secrets.isSet(found.getId()))
                        .build()).orElse(null))
                .build());
    }
}
