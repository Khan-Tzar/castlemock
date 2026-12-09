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
import com.castlemock.service.mock.mq.project.input.DeleteMqProjectInput;
import com.castlemock.service.mock.mq.project.output.DeleteMqProjectOutput;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class DeleteMqProjectService extends AbstractMqProjectService implements Service<DeleteMqProjectInput, DeleteMqProjectOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<DeleteMqProjectOutput> process(final ServiceTask<DeleteMqProjectInput> serviceTask) {
        final DeleteMqProjectInput input = serviceTask.getInput();
        final String mqProjectId = input.getProjectId();
        return createServiceResult(DeleteMqProjectOutput.builder()
                .project(this.deleteProject(mqProjectId)
                        .orElse(null))
                .build());
    }
}
