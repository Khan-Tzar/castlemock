/*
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


package com.castlemock.web.core.controller.rest;

import org.springframework.beans.factory.annotation.Autowired;
import com.castlemock.web.core.access.ProjectAccess;
import com.castlemock.service.core.event.EventRetention;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * How many events a project keeps and for how long.
 */
@Controller
@RequestMapping("/api/rest/core/event/retention")
@Tag(name = "Core - Events kept by a project", description = "REST Operations for Castle Mock Core")
public class EventRetentionRestController {

    /** Both empty or zero: the project goes back to the shared store */
    public record RetentionRequest(Integer max, Integer days) {
    }

    private final EventRetention eventRetention;

    // Who changes a project; not there in a test that builds the controller by hand
    private ProjectAccess projectAccess;

    @Autowired(required = false)
    public void setProjectAccess(final ProjectAccess projectAccess) {
        this.projectAccess = projectAccess;
    }

    public EventRetentionRestController(final EventRetention eventRetention) {
        this.eventRetention = Objects.requireNonNull(eventRetention, "eventRetention");
    }

    @Operation(summary = "Get the events kept by a project", description = "The type is rest or soap. Without a rule of its own the project uses the shared store of the latest events.")
    @RequestMapping(method = RequestMethod.GET, value = "/{type}/{projectId}")
    public @ResponseBody ResponseEntity<Map<String, Object>> get(@PathVariable("type") final String type,
                                                                 @PathVariable("projectId") final String projectId) {
        return ResponseEntity.ok(answer(eventRetention.rule(type.toUpperCase(Locale.ROOT), projectId).orElse(null)));
    }

    @Operation(summary = "Set the events kept by a project", description = "A number of events (1 to 10000) and a number of days (1 to 365). Both empty or zero: back to the shared store. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/{type}/{projectId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> set(@PathVariable("type") final String type,
                                                                 @PathVariable("projectId") final String projectId,
                                                                 @RequestBody final RetentionRequest request) {
        if (projectAccess != null) {
            projectAccess.requireChange(type, projectId);
        }
        try {
            return ResponseEntity.ok(answer(eventRetention.set(type.toUpperCase(Locale.ROOT), projectId,
                    request.max(), request.days()).orElse(null)));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    private static Map<String, Object> answer(final EventRetention.Rule rule) {
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("own", rule != null);
        result.put("max", rule == null ? null : rule.max());
        result.put("days", rule == null ? null : rule.days());
        result.put("maxEvents", EventRetention.MAX_EVENTS);
        result.put("maxDays", EventRetention.MAX_DAYS);
        return result;
    }

}
