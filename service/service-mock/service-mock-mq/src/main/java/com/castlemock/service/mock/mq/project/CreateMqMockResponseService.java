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

import com.castlemock.model.core.template.ResponseTemplate;
import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.service.mock.mq.project.input.CreateMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.CreateMqMockResponseOutput;


/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class CreateMqMockResponseService extends AbstractMqProjectService implements Service<CreateMqMockResponseInput, CreateMqMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<CreateMqMockResponseOutput> process(final ServiceTask<CreateMqMockResponseInput> serviceTask) {
        final CreateMqMockResponseInput input = serviceTask.getInput();
        final MqMockResponse mockResponse = MqMockResponse.builder()
                .id(IdUtility.generateId())
                .name(input.getName())
                .body(input.getBody().orElse(""))
                .publishInterval(input.getPublishInterval())
                .usingExpressions(input.getUsingExpressions().orElse(false))
                .usingAdvancedTemplate(ResponseTemplate.checked(input.getUsingAdvancedTemplate().orElse(false), input.getBody().orElse("")))
                .status(input.getStatus())
                .channelId(input.getChannelId())
                .httpHeaders(input.getHttpHeaders())
                .messageKey(input.getMessageKey().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                .jsonPathExpressions(input.getJsonPathExpressions())
                .metadataQueries(input.getMetadataQueries())
                .build();
        final MqMockResponse createdMqMockResponse = this.mockResponseRepository.save(mockResponse);
        return createServiceResult(CreateMqMockResponseOutput.builder()
                .mockResponse(createdMqMockResponse)
                .build());
    }
}
