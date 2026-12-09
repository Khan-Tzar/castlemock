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

package com.castlemock.web.mock.mq.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.service.mock.mq.project.input.CreateMqMockResponseInput;
import com.castlemock.service.mock.mq.project.input.DeleteMqMockResponseInput;
import com.castlemock.service.mock.mq.project.input.DuplicateMqMockResponsesInput;
import com.castlemock.service.mock.mq.project.input.ReadMqMockResponseInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.CreateMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.DeleteMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.ReadMqMockResponseOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqMockResponseOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.mq.model.CreateMqMockResponseRequest;
import com.castlemock.web.mock.mq.model.DuplicateMqMockResponsesRequest;
import com.castlemock.web.mock.mq.model.UpdateMqMockResponseRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequestMapping("api/rest/mq")
@Tag(name="message queue - Mocked response", description="message queue: mocked response")
public class MqMockResponseRestController extends AbstractRestController {

    @Autowired
    public MqMockResponseRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get mocked response")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/channel/{channelId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqMockResponse> getMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId) {
        final ReadMqMockResponseOutput output = super.serviceProcessor.process(ReadMqMockResponseInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(responseId)
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Create mocked response")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/channel/{channelId}/mockresponse")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<MqMockResponse> createMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @RequestBody final CreateMqMockResponseRequest request) {
        final CreateMqMockResponseOutput output = super.serviceProcessor.process(CreateMqMockResponseInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .body(request.getBody())
                .httpHeaders(request.getHttpHeaders())
                .publishInterval(request.getPublishInterval())
                .name(request.getName())
                .status(request.getStatus())
                .usingExpressions(request.getUsingExpressions())
                .usingAdvancedTemplate(request.getUsingAdvancedTemplate())
                .messageKey(request.getMessageKey())
                .jsonPathExpressions(request.getJsonPathExpressions())
                .metadataQueries(request.getMetadataQueries())
                .build());
        return ResponseEntity.ok(output.getMockResponse());
    }

    @Operation(summary =  "Update mocked response")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/channel/{channelId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<MqMockResponse> updateMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId,
            @RequestBody final UpdateMqMockResponseRequest request) {
        final UpdateMqMockResponseOutput output = super.serviceProcessor.process(UpdateMqMockResponseInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(responseId)
                .body(request.getBody())
                .httpHeaders(request.getHttpHeaders())
                .publishInterval(request.getPublishInterval())
                .name(request.getName())
                .status(request.getStatus())
                .usingExpressions(request.getUsingExpressions().orElse(null))
                .usingAdvancedTemplate(request.getUsingAdvancedTemplate().orElse(null))
                .messageKey(request.getMessageKey().orElse(null))
                .jsonPathExpressions(request.getJsonPathExpressions())
                .metadataQueries(request.getMetadataQueries())
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary =  "Delete mocked response")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/channel/{channelId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<MqMockResponse> deleteMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId) {
        final DeleteMqMockResponseOutput output = super.serviceProcessor.process(DeleteMqMockResponseInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseId(responseId)
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Duplicate mocked response")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/channel/{channelId}/mockresponse/duplicate")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<Void> duplicateMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @RequestBody DuplicateMqMockResponsesRequest request) {
        super.serviceProcessor.process(DuplicateMqMockResponsesInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .mockResponseIds(request.getMockResponseIds())
                .build());
        return ResponseEntity.ok().build();
    }

    /** A mock response whose advanced template cannot be read is not saved; the answer says the line and the reason */
    @org.springframework.web.bind.annotation.ExceptionHandler(com.castlemock.model.core.template.TemplateException.class)
    public ResponseEntity<java.util.Map<String, String>> templateRefused(final com.castlemock.model.core.template.TemplateException exception) {
        return ResponseEntity.badRequest().body(java.util.Map.of("message", exception.getMessage()));
    }
}
