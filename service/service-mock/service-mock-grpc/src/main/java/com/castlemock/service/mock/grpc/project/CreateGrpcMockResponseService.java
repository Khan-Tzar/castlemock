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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.template.ResponseTemplate;
import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcMockResponseOutput;


/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class CreateGrpcMockResponseService extends AbstractGrpcProjectService implements Service<CreateGrpcMockResponseInput, CreateGrpcMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<CreateGrpcMockResponseOutput> process(final ServiceTask<CreateGrpcMockResponseInput> serviceTask) {
        final CreateGrpcMockResponseInput input = serviceTask.getInput();
        final GrpcMockResponse mockResponse = GrpcMockResponse.builder()
                .id(IdUtility.generateId())
                .name(input.getName())
                .body(input.getBody().orElse(""))
                .statusCode(input.getStatusCode())
                .usingExpressions(input.getUsingExpressions().orElse(false))
                .usingAdvancedTemplate(ResponseTemplate.checked(input.getUsingAdvancedTemplate().orElse(false), input.getBody().orElse("")))
                .status(input.getStatus())
                .methodId(input.getMethodId())
                .httpHeaders(input.getHttpHeaders())
                .statusMessage(input.getStatusMessage().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                .callbacks(MockCallback.checked(input.getCallbacks(), input.getUsingAdvancedTemplate().orElse(false)))
                .jsonPathExpressions(input.getJsonPathExpressions())
                .metadataQueries(input.getMetadataQueries())
                .build();
        final GrpcMockResponse createdGrpcMockResponse = this.mockResponseRepository.save(mockResponse);
        return createServiceResult(CreateGrpcMockResponseOutput.builder()
                .mockResponse(createdGrpcMockResponse)
                .build());
    }
}
