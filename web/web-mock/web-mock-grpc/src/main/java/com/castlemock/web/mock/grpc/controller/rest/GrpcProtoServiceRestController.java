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
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodsForwardedEndpointInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMethodsStatusInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcProtoServiceOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoServiceOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProtoServiceOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMethodForwardedEndpointsRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcMethodStatusesRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceRequest;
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
@Tag(name="GRPC - ProtoService", description="REST Methods for Castle Mock GRPC ProtoService")
public class GrpcProtoServiceRestController extends AbstractRestController {

    @Autowired
    public GrpcProtoServiceRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get ProtoService")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/protoService/{protoServiceId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<GrpcProtoService> getProtoService(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId) {
        final ReadGrpcProtoServiceOutput output = super.serviceProcessor.process(ReadGrpcProtoServiceInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .build());
        return output.getProtoService()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Delete ProtoService")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/protoService/{protoServiceId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<GrpcProtoService> deleteProtoService(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId) {
        final DeleteGrpcProtoServiceOutput output = super.serviceProcessor.process(DeleteGrpcProtoServiceInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .build());
        return output.getProtoService()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary =  "Update ProtoService")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/protoService/{protoServiceId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcProtoService> updateProtoService(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @RequestBody UpdateGrpcProtoServiceRequest request){
        final UpdateGrpcProtoServiceOutput output = super.serviceProcessor.process(UpdateGrpcProtoServiceInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .uri(request.getUri())
                .build());
        return output.getProtoService()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Update method statuses")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/protoService/{protoServiceId}/method/status")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateMethodStatuses(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @RequestBody UpdateGrpcMethodStatusesRequest request){
        request.getMethodIds()
                .forEach(methodId -> super.serviceProcessor.process(UpdateGrpcMethodsStatusInput.builder()
                        .projectId(projectId)
                        .protoServiceId(protoServiceId)
                        .methodId(methodId)
                        .methodStatus(request.getStatus())
                        .build()));
        return ResponseEntity.ok().build();
    }

    @Operation(summary =  "Update Method forwarded endpoints")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/protoService/{protoServiceId}/method/endpoint/forwarded")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateMethodForwardedEndpoints(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "protoServiceId", description = "The id of the protoService")
            @PathVariable(value = "protoServiceId") final String protoServiceId,
            @RequestBody UpdateGrpcMethodForwardedEndpointsRequest request){
        super.serviceProcessor.process(UpdateGrpcMethodsForwardedEndpointInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodIds(request.getMethodIds())
                .forwardedEndpoint(request.getForwardedEndpoint())
                .build());
        return ResponseEntity.ok().build();
    }

}
