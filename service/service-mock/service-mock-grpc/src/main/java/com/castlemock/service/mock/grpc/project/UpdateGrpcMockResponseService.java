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
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMockResponseOutput;

import java.util.Optional;

/**
 * The service provides functionality to update a specific GRPC mock response.
 * @author Karl Dahlgren
 * @since 1.0
 * @see UpdateGrpcMockResponseInput
 * @see UpdateGrpcMockResponseOutput
 */
@org.springframework.stereotype.Service
public class UpdateGrpcMockResponseService extends AbstractGrpcProjectService implements Service<UpdateGrpcMockResponseInput, UpdateGrpcMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<UpdateGrpcMockResponseOutput> process(final ServiceTask<UpdateGrpcMockResponseInput> serviceTask) {
        final UpdateGrpcMockResponseInput input = serviceTask.getInput();
        final Optional<GrpcMockResponse> grpcMockResponse = this.mockResponseRepository.findOne(input.getMockResponseId())
                .map(mockResponse -> mockResponse.toBuilder()
                        .name(input.getName())
                        .body(input.getBody())
                        .statusCode(input.getStatusCode())
                        .status(input.getStatus())
                        .httpHeaders(input.getHttpHeaders())
                        // Like the switch: a client that does not send the callbacks leaves them as they are
                        .statusMessage(input.getStatusMessage().map(String::strip).filter(text -> !text.isEmpty()).orElse(null))
                        .callbacks(MockCallback.checked(input.getCallbacks().orElseGet(mockResponse::getCallbacks),
                                input.getUsingAdvancedTemplate().or(mockResponse::getUsingAdvancedTemplate).orElse(false)))
                        .usingExpressions(input.getUsingExpressions()
                                .orElse(false))
                        // A client that does not send the switch leaves it as it is; a template that cannot be read is refused
                        .usingAdvancedTemplate(ResponseTemplate.checked(input.getUsingAdvancedTemplate()
                                .or(mockResponse::getUsingAdvancedTemplate).orElse(null), input.getBody()))
                        .jsonPathExpressions(input.getJsonPathExpressions())
                        .metadataQueries(input.getMetadataQueries())
                        .build())
                .map(mockResponse -> mockResponseRepository.update(input.getMockResponseId(), mockResponse));
        return createServiceResult(UpdateGrpcMockResponseOutput.builder()
                .mockResponse(grpcMockResponse.orElse(null))
                .build());
    }
}
