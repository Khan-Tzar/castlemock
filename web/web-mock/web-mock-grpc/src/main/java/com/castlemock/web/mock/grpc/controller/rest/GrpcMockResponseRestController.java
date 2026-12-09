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

package com.castlemock.web.mock.grpc.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.DuplicateGrpcMockResponsesInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMockResponseOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.grpc.model.CreateGrpcMockResponseRequest;
import com.castlemock.web.mock.grpc.model.DuplicateGrpcMockResponsesRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMockResponseRequest;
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
@RequestMapping("api/rest/grpc")
@Tag(name="gRPC - Mocked response", description="gRPC: mocked response")
public class GrpcMockResponseRestController extends AbstractRestController {

    @Autowired
    public GrpcMockResponseRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get mocked response")
    @RequestMapping(method = RequestMethod.GET,
            value = "/project/{projectId}/service/{protoServiceId}/method/{methodId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcMockResponse> getMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId) {
        final ReadGrpcMockResponseOutput output = super.serviceProcessor.process(ReadGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(responseId)
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Create mocked response")
    @RequestMapping(method = RequestMethod.POST,
            value = "/project/{projectId}/service/{protoServiceId}/method/{methodId}/mockresponse")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<GrpcMockResponse> createMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @RequestBody final CreateGrpcMockResponseRequest request) {
        final CreateGrpcMockResponseOutput output = super.serviceProcessor.process(CreateGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .body(request.getBody())
                .httpHeaders(request.getHttpHeaders())
                .callbacks(request.getCallbacks())
                .statusCode(request.getStatusCode())
                .name(request.getName())
                .status(request.getStatus())
                .usingExpressions(request.getUsingExpressions())
                .usingAdvancedTemplate(request.getUsingAdvancedTemplate())
                .statusMessage(request.getStatusMessage())
                .jsonPathExpressions(request.getJsonPathExpressions())
                .metadataQueries(request.getMetadataQueries())
                .build());
        return ResponseEntity.ok(output.getMockResponse());
    }

    @Operation(summary =  "Update mocked response")
    @RequestMapping(method = RequestMethod.PUT,
            value = "/project/{projectId}/service/{protoServiceId}/method/{methodId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<GrpcMockResponse> updateMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId,
            @RequestBody final UpdateGrpcMockResponseRequest request) {
        final UpdateGrpcMockResponseOutput output = super.serviceProcessor.process(UpdateGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(responseId)
                .body(request.getBody())
                .httpHeaders(request.getHttpHeaders())
                .callbacks(request.getCallbacks().orElse(null))
                .statusCode(request.getStatusCode())
                .name(request.getName())
                .status(request.getStatus())
                .usingExpressions(request.getUsingExpressions().orElse(null))
                .usingAdvancedTemplate(request.getUsingAdvancedTemplate().orElse(null))
                .statusMessage(request.getStatusMessage().orElse(null))
                .jsonPathExpressions(request.getJsonPathExpressions())
                .metadataQueries(request.getMetadataQueries())
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary =  "Delete mocked response")
    @RequestMapping(method = RequestMethod.DELETE,
            value = "/project/{projectId}/service/{protoServiceId}/method/{methodId}/mockresponse/{responseId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<GrpcMockResponse> deleteMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId) {
        final DeleteGrpcMockResponseOutput output = super.serviceProcessor.process(DeleteGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(responseId)
                .build());
        return output.getMockResponse()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Duplicate mocked response")
    @RequestMapping(method = RequestMethod.POST,
            value = "/project/{projectId}/service/{protoServiceId}/method/{methodId}/mockresponse/duplicate")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<Void> duplicateMockResponse(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @RequestBody DuplicateGrpcMockResponsesRequest request) {
        super.serviceProcessor.process(DuplicateGrpcMockResponsesInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseIds(request.getMockResponseIds())
                .build());
        return ResponseEntity.ok().build();
    }

    /** A mock response whose advanced template cannot be read is not saved; the answer says the line and the reason */
    @org.springframework.web.bind.annotation.ExceptionHandler(com.castlemock.model.core.template.TemplateException.class)
    public ResponseEntity<java.util.Map<String, String>> templateRefused(final com.castlemock.model.core.template.TemplateException exception) {
        return ResponseEntity.badRequest().body(java.util.Map.of("message", exception.getMessage()));
    }

    /** A mock response with a callback that cannot be saved is not saved; the answer says which callback and why */
    @org.springframework.web.bind.annotation.ExceptionHandler(com.castlemock.model.core.callback.CallbackException.class)
    public ResponseEntity<java.util.Map<String, String>> callbackRefused(final com.castlemock.model.core.callback.CallbackException exception) {
        return ResponseEntity.badRequest().body(java.util.Map.of("message", exception.getMessage()));
    }

}
