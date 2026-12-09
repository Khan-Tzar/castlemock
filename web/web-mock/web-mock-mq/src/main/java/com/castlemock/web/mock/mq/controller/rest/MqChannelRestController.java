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

import com.castlemock.service.mock.mq.project.input.DeleteMqChannelInput;
import com.castlemock.service.mock.mq.project.output.DeleteMqChannelOutput;
import org.springframework.web.bind.annotation.ExceptionHandler;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.service.mock.mq.project.input.ReadMqChannelInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqMockResponseStatusInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqChannelInput;
import com.castlemock.service.mock.mq.project.output.ReadMqChannelOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqChannelOutput;
import com.castlemock.web.core.scenario.ResponseChoiceCounter;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.mq.model.UpdateMqMockResponseStatusesRequest;
import com.castlemock.web.mock.mq.model.UpdateMqChannelRequest;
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
@Tag(name="message queue - Channel", description="message queue: Channel")
public class MqChannelRestController extends AbstractRestController {

    @Autowired
    public MqChannelRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get Channel")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/channel/{channelId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqChannel> getChannel(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId) {
        final ReadMqChannelOutput output = super.serviceProcessor.process(ReadMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .build());
        return output.getChannel()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Update Channel")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/channel/{channelId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqChannel> updateChannel(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @RequestBody final UpdateMqChannelRequest request) {
        final UpdateMqChannelOutput output = super.serviceProcessor.process(UpdateMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .status(request.getStatus())
                .responseStrategy(request.getResponseStrategy())
                .name(request.getName())
                .requestDestination(request.getRequestDestination().orElse(null))
                .replyDestination(request.getReplyDestination().orElse(null))
                .topic(request.getTopic().orElse(null))
                .defaultMockResponseId(request.getDefaultMockResponseId()
                        .orElse(null))
                .networkDelay(request.getNetworkDelay()
                        .orElse(null))
                .simulateNetworkDelay(request.getSimulateNetworkDelay()
                        .orElse(null))
                .build());
        return output.getChannel()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Update mock response statuses")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/channel/{channelId}/mockresponse/status")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateMockResponseStatuses(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @RequestBody UpdateMqMockResponseStatusesRequest request){
        request.getMockResponseIds()
                .forEach(mockResponseId -> super.serviceProcessor.process(UpdateMqMockResponseStatusInput.builder()
                        .projectId(projectId)
                        .channelId(channelId)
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

    @Operation(summary =  "Delete Channel",
            description = "Deletes the channel together with its mock responses. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/channel/{channelId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqChannel> deleteChannel(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId) {
        final DeleteMqChannelOutput output = super.serviceProcessor.process(DeleteMqChannelInput.builder()
                .projectId(projectId)
                .channelId(channelId)
                .build());
        return output.getChannel()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** What a request asks for and cannot be done is answered with its reason */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<java.util.Map<String, String>> refused(final IllegalArgumentException refused) {
        return ResponseEntity.badRequest().body(java.util.Map.of("message", String.valueOf(refused.getMessage())));
    }
}
