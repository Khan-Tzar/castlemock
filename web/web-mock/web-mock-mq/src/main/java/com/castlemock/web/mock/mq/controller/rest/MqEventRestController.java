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
import com.castlemock.service.mock.mq.event.input.ReadMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadMqEventOutput;
import com.castlemock.repository.mq.event.MqEventRepository;
import com.castlemock.service.mock.mq.event.input.ReadAllMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadAllMqEventOutput;
import com.castlemock.web.core.event.EventSearch;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("api/rest/mq")
@Tag(name="message queue - Event")
public class MqEventRestController extends AbstractRestController {

    @Autowired
    public MqEventRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get MQ event")
    @RequestMapping(method = RequestMethod.GET, value = "/event/{eventId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqEvent> getMqEvent(
            @Parameter(name = "eventId", description = "The id of the event")
            @PathVariable(value = "eventId") final String eventId) {
        final ReadMqEventOutput output = super.serviceProcessor.process(ReadMqEventInput.builder()
                .mqEventId(eventId)
                .build());

        return output.getEvent()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary = "Search the messages of a project",
            description = "The received and the sent messages of a project, the newest first. Parameters: channelId, from, to, text, header, caller, jsonPath or xpath, limit. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/event")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Map<String, Object>> searchEvents(@PathVariable(value = "projectId") final String projectId,
                                                     @RequestParam final Map<String, String> parameters) {
        final EventSearch.Criteria criteria;
        try {
            criteria = EventSearch.criteria(parameters);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
        final List<MqEvent> matching = events(projectId, parameters).stream()
                .filter(event -> EventSearch.matches(criteria, event.getStartDate(), null,
                        event.getRequest().getBody(), event.getRequest().getHttpHeaders(), event.getCaller().orElse(null)))
                .sorted(Comparator.comparing(MqEvent::getStartDate).reversed())
                .toList();
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", matching.size());
        result.put("events", matching.stream().limit(criteria.limit()).toList());
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Forget the received requests of one channel",
            description = "Deletes the events of one channel, so that a test starts from zero. The events of other channels are not touched. The parameter channelId is needed. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/event")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Map<String, Object>> deleteEvents(@PathVariable(value = "projectId") final String projectId,
                                                     @RequestParam final Map<String, String> parameters) {
        final String targetId = parameters.get("channelId");
        if (targetId == null || targetId.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "The parameter channelId is needed: the events of one channel are deleted, not of a whole project"));
        }
        final List<MqEvent> events = events(projectId, parameters);
        events.forEach(event -> eventRepository.delete(event.getId()));
        return ResponseEntity.ok(Map.of("deleted", events.size()));
    }

    private static boolean matchesId(final String wanted, final String actual) {
        return wanted == null || wanted.isBlank() || wanted.equals(actual);
    }

    /** The events of the project, narrowed by the ids that the parameters give */
    private List<MqEvent> events(final String projectId, final Map<String, String> parameters) {
        final ReadAllMqEventOutput output = super.serviceProcessor.process(ReadAllMqEventInput.builder().build());
        return output.getMqEvents().stream()
                .filter(event -> projectId.equals(event.getProjectId()))
                .filter(event -> matchesId(parameters.get("channelId"), event.getChannelId()))
                .toList();
    }

    private MqEventRepository eventRepository;

    @Autowired
    public void setEventRepository(final MqEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

}
