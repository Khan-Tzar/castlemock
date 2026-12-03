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

import com.castlemock.web.core.scenario.MockCaller;
import com.castlemock.web.core.scenario.MockScenario;
import com.castlemock.web.core.scenario.ResponseChoiceCounter;
import com.castlemock.web.core.scenario.TemporaryResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The response of one test: what the pages have to know about the header and the mark of the
 * caller, and the temporary responses.
 */
@Controller
@RequestMapping("/api/rest/core/mock")
@Tag(name = "Core - Response for one test", description = "REST Operations for Castle Mock Core")
public class MockSettingsRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(MockSettingsRestController.class);

    /** What a page or a script sends to set up a temporary response */
    public record TemporaryResponseRequest(String kind, String projectId, String targetId, String mockResponseId,
                                           String mockResponseName, TemporaryResponses.CallerKind callerKind,
                                           String caller, Integer minutes) {
    }

    private final MockScenario mockScenario;
    private final MockCaller mockCaller;
    private final TemporaryResponses temporaryResponses;
    private final ResponseChoiceCounter counter;

    public MockSettingsRestController(final MockScenario mockScenario, final MockCaller mockCaller,
                                      final TemporaryResponses temporaryResponses, final ResponseChoiceCounter counter) {
        this.mockScenario = Objects.requireNonNull(mockScenario, "mockScenario");
        this.mockCaller = Objects.requireNonNull(mockCaller, "mockCaller");
        this.temporaryResponses = Objects.requireNonNull(temporaryResponses, "temporaryResponses");
        this.counter = Objects.requireNonNull(counter, "counter");
    }

    @Operation(summary = "Get mock settings", description = "The name of the request header that names the mock response of one request, and of the query parameter that holds the mark of the caller.")
    @RequestMapping(method = RequestMethod.GET, value = "/settings")
    public @ResponseBody ResponseEntity<Map<String, Object>> getMockSettings() {
        return ResponseEntity.ok(Map.of(
                "scenarioHeader", mockScenario.getHeader(),
                "callerParameter", mockCaller.getParameter(),
                "defaultMinutes", TemporaryResponses.DEFAULT_MINUTES,
                "maxMinutes", TemporaryResponses.MAX_MINUTES));
    }

    @Operation(summary = "Get temporary responses", description = "The active temporary responses of one operation or method, or all of them without targetId.")
    @RequestMapping(method = RequestMethod.GET, value = "/temporary")
    public @ResponseBody ResponseEntity<List<TemporaryResponses.Entry>> getTemporaryResponses(
            @RequestParam(value = "targetId", required = false) final String targetId) {
        return ResponseEntity.ok(temporaryResponses.active(targetId));
    }

    @Operation(summary = "Set a temporary response", description = "The calls of one caller get one mock response of an operation or method for a time, at most one day. Nothing changes for other callers. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/temporary")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> createTemporaryResponse(@RequestBody final TemporaryResponseRequest request,
                                                                   final Authentication authentication) {
        try {
            final TemporaryResponses.Entry entry = temporaryResponses.create(request.kind(), request.projectId(),
                    request.targetId(), request.mockResponseId(), request.mockResponseName(), request.callerKind(),
                    request.caller(), authentication == null ? "" : authentication.getName(), request.minutes());
            counter.count(ResponseChoiceCounter.Way.TEMPORARY_SET);
            LOGGER.info("The user {} set the temporary response \"{}\" for the caller {} on {} until {}", entry.username(),
                    entry.mockResponseName(), entry.caller(), entry.targetId(), new java.util.Date(entry.until()));
            return ResponseEntity.ok(entry);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @Operation(summary = "Stop a temporary response", description = "Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/temporary/{id}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Void> stopTemporaryResponse(@PathVariable("id") final String id,
                                                                    final Authentication authentication) {
        return temporaryResponses.stop(id)
                .map(entry -> {
                    LOGGER.info("The user {} stopped the temporary response \"{}\" of {} for the caller {}",
                            authentication == null ? "" : authentication.getName(), entry.mockResponseName(),
                            entry.username(), entry.caller());
                    return ResponseEntity.ok().<Void>build();
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Get callers", description = "The callers that were seen on an operation or method since the start: the mark that a caller put into the address of the mock, or its address when it has no mark.")
    @RequestMapping(method = RequestMethod.GET, value = "/callers")
    public @ResponseBody ResponseEntity<List<TemporaryResponses.SeenCaller>> getCallers(
            @RequestParam("targetId") final String targetId) {
        return ResponseEntity.ok(temporaryResponses.callers(targetId));
    }

    @Operation(summary = "Get usage of the response for one test", description = "How often a response was chosen by the header, by a temporary response, and how often responses were switched off. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/usage")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Long>> getUsage() {
        return ResponseEntity.ok(counter.read(true));
    }

    /** A user switched mock responses off, the way that changes the answer for everybody */
    @Operation(summary = "Count switched off responses", description = "Used by the pages after responses were switched off. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/usage/switched-off")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Void> countSwitchedOff() {
        counter.count(ResponseChoiceCounter.Way.SWITCHED_OFF);
        return ResponseEntity.ok().build();
    }

}
