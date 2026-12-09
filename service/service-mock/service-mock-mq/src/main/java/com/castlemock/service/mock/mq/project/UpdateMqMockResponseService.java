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
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.service.mock.mq.project.input.UpdateMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.UpdateMqMockResponseOutput;

import java.util.Optional;

/**
 * The service provides functionality to update a specific mock response.
 * @author Karl Dahlgren
 * @since 1.0
 * @see UpdateMqMockResponseInput
 * @see UpdateMqMockResponseOutput
 */
@org.springframework.stereotype.Service
public class UpdateMqMockResponseService extends AbstractMqProjectService implements Service<UpdateMqMockResponseInput, UpdateMqMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<UpdateMqMockResponseOutput> process(final ServiceTask<UpdateMqMockResponseInput> serviceTask) {
        final UpdateMqMockResponseInput input = serviceTask.getInput();
        final Optional<MqMockResponse> mqMockResponse = this.mockResponseRepository.findOne(input.getMockResponseId())
                .map(mockResponse -> mockResponse.toBuilder()
                        .name(input.getName())
                        .body(input.getBody())
                        .publishInterval(input.getPublishInterval())
                        .status(input.getStatus())
                        .httpHeaders(input.getHttpHeaders())
                        .messageKey(input.getMessageKey().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .usingExpressions(input.getUsingExpressions()
                                .orElse(false))
                        // A client that does not send the switch leaves it as it is; a template that cannot be read is refused
                        .usingAdvancedTemplate(ResponseTemplate.checked(input.getUsingAdvancedTemplate()
                                .or(mockResponse::getUsingAdvancedTemplate).orElse(null), input.getBody()))
                        .jsonPathExpressions(input.getJsonPathExpressions())
                        .metadataQueries(input.getMetadataQueries())
                        .build())
                .map(mockResponse -> mockResponseRepository.update(input.getMockResponseId(), mockResponse));
        return createServiceResult(UpdateMqMockResponseOutput.builder()
                .mockResponse(mqMockResponse.orElse(null))
                .build());
    }
}
