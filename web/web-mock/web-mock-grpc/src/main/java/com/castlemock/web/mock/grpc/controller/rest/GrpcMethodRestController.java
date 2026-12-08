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

import com.castlemock.model.core.rule.ResponseRules;
import com.castlemock.service.mock.grpc.project.input.ChangeGrpcMethodRuleInput;
import org.springframework.web.bind.annotation.ExceptionHandler;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMockResponseStatusInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMethodOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMethodOutput;
import com.castlemock.web.core.scenario.ResponseChoiceCounter;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMockResponseStatusesRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMethodRequest;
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
@Tag(name="GRPC - Method", description="REST Methods for Castle Mock GRPC Method")
public class GrpcMethodRestController extends AbstractRestController {

    @Autowired
    public GrpcMethodRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get Method")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcMethod> getMethod(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId) {
        final ReadGrpcMethodOutput output = super.serviceProcessor.process(ReadGrpcMethodInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .build());
        return output.getMethod()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Update Method")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcMethod> updateMethod(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @RequestBody final UpdateGrpcMethodRequest request) {
        final UpdateGrpcMethodOutput output = super.serviceProcessor.process(UpdateGrpcMethodInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .status(request.getStatus())
                .responseStrategy(request.getResponseStrategy())
                .identifyStrategy(request.getIdentifyStrategy())
                .defaultMockResponseId(request.getDefaultMockResponseId()
                        .orElse(null))
                .forwardedEndpoint(request.getForwardedEndpoint()
                        .orElse(null))
                .mockOnFailure(request.getMockOnFailure()
                        .orElse(null))
                .networkDelay(request.getNetworkDelay()
                        .orElse(null))
                .simulateNetworkDelay(request.getSimulateNetworkDelay()
                        .orElse(null))
                .automaticForward(request.getAutomaticForward()
                        .orElse(null))
                .build());
        return output.getMethod()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Update mock response statuses")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}/mockresponse/status")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateMockResponseStatuses(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @Parameter(name = "methodId", description = "The id of the method")
            @PathVariable(value = "methodId") final String methodId,
            @RequestBody UpdateGrpcMockResponseStatusesRequest request){
        request.getMockResponseIds()
                .forEach(mockResponseId -> super.serviceProcessor.process(UpdateGrpcMockResponseStatusInput.builder()
                        .projectId(projectId)
                        .protoServiceId(protoServiceId)
                        .methodId(methodId)
                        .mockResponseId(mockResponseId)
                        .mockResponseStatus(request.getStatus())
                        .build()));
        // Switching responses off changes the answer for everybody: it is counted, to see how
        // often it is still done next to the response for one test
        if (responseChoiceCounter != null && "DISABLED".equals(String.valueOf(request.getStatus()))) {
            request.getMockResponseIds().forEach(id -> responseChoiceCounter.count(ResponseChoiceCounter.Way.SWITCHED_OFF));
        }
        return ResponseEntity.ok().build();
    }

    private ResponseChoiceCounter responseChoiceCounter;

    @Autowired(required = false)
    public void setResponseChoiceCounter(final ResponseChoiceCounter responseChoiceCounter) {
        this.responseChoiceCounter = responseChoiceCounter;
    }


    @Operation(summary = "Add a response by test data",
            description = "A request whose value in the field (an XPath of the body, or a query parameter) is the value gets the chosen mock response, "
                    + "switched on or not. A rule for the same field and value is replaced. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}/rule")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcMethod> addRule(@PathVariable(value = "projectId") final String projectId,
                                          @PathVariable(value = "protoServiceId") final String protoServiceId,
                                          @PathVariable(value = "methodId") final String methodId,
                                          @RequestBody final ResponseRules.Request request) {
        final UpdateGrpcMethodOutput output = super.serviceProcessor.process(
                new ChangeGrpcMethodRuleInput(projectId, protoServiceId, methodId, request, null));
        if (responseChoiceCounter != null && output.getMethod().isPresent()) {
            responseChoiceCounter.count(ResponseChoiceCounter.Way.RULE_SET);
        }
        return output.getMethod().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Remove a response by test data", description = "Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}/rule/{ruleId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcMethod> removeRule(@PathVariable(value = "projectId") final String projectId,
                                             @PathVariable(value = "protoServiceId") final String protoServiceId,
                                             @PathVariable(value = "methodId") final String methodId,
                                             @PathVariable(value = "ruleId") final String ruleId) {
        final UpdateGrpcMethodOutput output = super.serviceProcessor.process(
                new ChangeGrpcMethodRuleInput(projectId, protoServiceId, methodId, null, ruleId));
        return output.getMethod().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(ResponseRules.RuleException.class)
    public ResponseEntity<java.util.Map<String, String>> ruleRefused(final ResponseRules.RuleException exception) {
        return ResponseEntity.badRequest().body(java.util.Map.of("message", exception.getMessage()));
    }

}
