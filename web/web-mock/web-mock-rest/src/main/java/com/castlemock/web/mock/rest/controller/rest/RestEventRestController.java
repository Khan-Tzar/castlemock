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

package com.castlemock.web.mock.rest.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.rest.domain.RestEvent;
import com.castlemock.service.mock.rest.event.input.ReadRestEventInput;
import com.castlemock.service.mock.rest.event.output.ReadRestEventOutput;
import com.castlemock.model.mock.rest.domain.RestResponse;
import com.castlemock.repository.rest.event.RestEventRepository;
import com.castlemock.service.mock.rest.event.input.ReadAllRestEventInput;
import com.castlemock.service.mock.rest.event.output.ReadAllRestEventOutput;
import com.castlemock.web.core.event.EventSearch;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import io.swagger.annotations.ApiResponse;
import io.swagger.annotations.ApiResponses;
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
@RequestMapping("api/rest/rest")
@Tag(name="REST - Event")
public class RestEventRestController extends AbstractRestController {

    @Autowired
    public RestEventRestController(final ServiceProcessor serviceProcessor){
        super(serviceProcessor);
    }

    @Operation(summary =  "Get REST event")
    @ApiResponses(value = {
            @ApiResponse(code = 200, message = "Successfully retrieved REST event")})
    @RequestMapping(method = RequestMethod.GET, value = "/event/{eventId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<RestEvent> getRestEvent(
            @Parameter(name = "eventId", description = "The id of the event")
            @PathVariable(value = "eventId") final String eventId) {
        final ReadRestEventOutput output = super.serviceProcessor.process(ReadRestEventInput.builder()
                .restEventId(eventId)
                .build());

        return output.getEvent()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Search the received requests of a project",
            description = "The requests that the mocks of the project received, the newest first. Filters: applicationId, resourceId, methodId, from and to (milliseconds or a date and time like 2026-12-03T10:15:00Z), status, text (contained in the body), jsonPath or xpath with an optional value, header (Name or Name:value), caller, limit (100 by default, at most 1000). The answer holds the number of requests that matched and the requests themselves.")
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
        final List<RestEvent> matching = events(projectId, parameters).stream()
                .filter(event -> EventSearch.matches(criteria, event.getStartDate(),
                        event.getResponse().map(RestResponse::getHttpStatusCode).orElse(null),
                        event.getRequest().getBody().orElse(null), event.getRequest().getHttpHeaders(), event.getCaller().orElse(null)))
                .sorted(Comparator.comparing(RestEvent::getStartDate).reversed())
                .toList();
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", matching.size());
        result.put("events", matching.stream().limit(criteria.limit()).toList());
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Forget the received requests of one method",
            description = "Deletes the events of one method, so that a test starts from zero. The events of other methods are not touched. The parameter methodId is needed. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/event")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Map<String, Object>> deleteEvents(@PathVariable(value = "projectId") final String projectId,
                                                     @RequestParam final Map<String, String> parameters) {
        final String targetId = parameters.get("methodId");
        if (targetId == null || targetId.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "The parameter methodId is needed: the events of one method are deleted, not of a whole project"));
        }
        final List<RestEvent> events = events(projectId, parameters);
        events.forEach(event -> eventRepository.delete(event.getId()));
        return ResponseEntity.ok(Map.of("deleted", events.size()));
    }

    private static boolean matchesId(final String wanted, final String actual) {
        return wanted == null || wanted.isBlank() || wanted.equals(actual);
    }

    /** The events of the project, narrowed by the ids that the parameters give */
    private List<RestEvent> events(final String projectId, final Map<String, String> parameters) {
        final ReadAllRestEventOutput output = super.serviceProcessor.process(ReadAllRestEventInput.builder().build());
        return output.getRestEvents().stream()
                .filter(event -> projectId.equals(event.getProjectId()))
                .filter(event -> matchesId(parameters.get("applicationId"), event.getApplicationId()))
                .filter(event -> matchesId(parameters.get("resourceId"), event.getResourceId()))
                .filter(event -> matchesId(parameters.get("methodId"), event.getMethodId()))
                .toList();
    }

    private RestEventRepository eventRepository;

    @Autowired
    public void setEventRepository(final RestEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

}
