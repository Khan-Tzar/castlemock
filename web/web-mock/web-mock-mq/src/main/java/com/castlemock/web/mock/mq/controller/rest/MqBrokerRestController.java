/*
 * Copyright 2020 Karl Dahlgren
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
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.mq.engine.MqEngine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

/**
 * What a message queue project does with its broker: the state of the connection, and a mock
 * response that is sent now and not as an answer.
 * @since 2.2
 */
@Controller
@RequestMapping("api/rest/mq")
@Tag(name="message queue - Broker", description="message queue: the connection to the broker")
public class MqBrokerRestController extends AbstractRestController {

    private final MqEngine engine;

    @Autowired
    public MqBrokerRestController(final ServiceProcessor serviceProcessor, final MqEngine engine){
        super(serviceProcessor);
        this.engine = Objects.requireNonNull(engine, "engine");
    }

    @Operation(summary = "The connection of a project to its broker",
            description = "state: NOT_SET (no broker yet), CONNECTING, CONNECTED, FAILED (message says why) or OFF (the server does not connect to brokers). reading: the ids of the channels that are read. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/broker/status")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqEngine.Status> status(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId) {
        return ResponseEntity.ok(this.engine.status(projectId));
    }

    @Operation(summary = "Send a mock response now",
            description = "The mock response is sent to the destination its channel sends to, without a request. The answer is the event that is kept for it. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/channel/{channelId}/mockresponse/{responseId}/publish")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqEvent> publish(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @Parameter(name = "channelId", description = "The id of the channel")
            @PathVariable(value = "channelId") final String channelId,
            @Parameter(name = "responseId", description = "The id of the response")
            @PathVariable(value = "responseId") final String responseId) {
        return ResponseEntity.ok(this.engine.publish(projectId, channelId, responseId));
    }

    /** A message that cannot be sent is answered with its reason */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> refused(final IllegalArgumentException refused) {
        return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(refused.getMessage())));
    }
}
