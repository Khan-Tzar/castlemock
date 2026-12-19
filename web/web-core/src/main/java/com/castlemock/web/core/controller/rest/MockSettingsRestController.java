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

import com.castlemock.web.core.callback.MockCallbacks;
import java.util.Locale;
import com.castlemock.web.core.access.ProjectAccess;
import com.castlemock.web.core.fault.MockFaults;
import com.castlemock.web.core.scenario.MockCaller;
import com.castlemock.web.core.scenario.MockScenario;
import com.castlemock.web.core.scenario.ResponseChoiceCounter;
import com.castlemock.web.core.scenario.TemporaryResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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

    private MockFaults mockFaults = new MockFaults();
    private MockCallbacks mockCallbacks = new MockCallbacks();
    private com.castlemock.web.core.forward.ForwardHosts forwardHosts = new com.castlemock.web.core.forward.ForwardHosts();

    @Autowired(required = false)
    public void setForwardHosts(final com.castlemock.web.core.forward.ForwardHosts forwardHosts) {
        this.forwardHosts = forwardHosts;
    }

    @Autowired(required = false)
    public void setMockCallbacks(final MockCallbacks mockCallbacks) {
        this.mockCallbacks = mockCallbacks;
    }

    @Autowired(required = false)
    public void setMockFaults(final MockFaults mockFaults) {
        this.mockFaults = mockFaults;
    }

    /** What a page or a script sends to set a fault; minutes empty means no end */
    public record FaultRequest(String kind, String projectId, String targetId, MockFaults.Type type, Integer millisMin,
                               Integer millisMax, Integer seconds, Integer percent, String mockResponseId,
                               String mockResponseName, Integer minutes) {
    }

    @Operation(summary = "Get the fault of an operation or method", description = "The fault that is on, or nothing. Without targetId: all faults that are on.")
    @RequestMapping(method = RequestMethod.GET, value = "/fault")
    public @ResponseBody ResponseEntity<?> getFault(@RequestParam(value = "kind", required = false) final String kind,
                                                    @RequestParam(value = "targetId", required = false) final String targetId) {
        if (targetId == null || targetId.isBlank()) {
            return ResponseEntity.ok(mockFaults.all());
        }
        return mockFaults.active(kind, targetId)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Set a fault on an operation or method",
            description = "The type is DELAY (millisMin, millisMax), NO_ANSWER (seconds), DROP, EMPTY, CUT or ERROR_SHARE (percent, mockResponseId). It is on for everybody who calls the operation or method, until it is stopped or the minutes are over. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/fault")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> setFault(@RequestBody final FaultRequest request, final Authentication authentication) {
        requireChange(request.kind(), request.projectId());
        try {
            final MockFaults.Fault fault = mockFaults.set(new MockFaults.Fault(request.kind(), request.projectId(), request.targetId(),
                            request.type(), request.millisMin(), request.millisMax(), request.seconds(), request.percent(),
                            request.mockResponseId(), request.mockResponseName(), null, 0, null),
                    authentication == null ? "" : authentication.getName(), request.minutes());
            LOGGER.warn("The user {} switched the fault {} on for the {} {} until {}", fault.username(), fault.type(),
                    "SOAP".equals(fault.kind()) ? "operation" : "method", fault.targetId(),
                    fault.until() == null ? "it is switched off" : new java.util.Date(fault.until()));
            return ResponseEntity.ok(fault);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @Operation(summary = "Switch the fault of an operation or method off", description = "Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/fault")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Void> stopFault(@RequestParam("kind") final String kind,
                                                        @RequestParam("targetId") final String targetId,
                                                        final Authentication authentication) {
        mockFaults.active(kind, targetId).ifPresent(fault -> requireChange(fault.kind(), fault.projectId()));
        return mockFaults.stop(kind, targetId)
                .map(fault -> {
                    LOGGER.warn("The user {} switched the fault {} of {} off for the {} {}",
                            authentication == null ? "" : authentication.getName(), fault.type(), fault.username(),
                            "SOAP".equals(fault.kind()) ? "operation" : "method", fault.targetId());
                    return ResponseEntity.ok().<Void>build();
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // Who changes a project; not there in a test that builds the controller by hand
    private ProjectAccess projectAccess;

    @Autowired(required = false)
    public void setProjectAccess(final ProjectAccess projectAccess) {
        this.projectAccess = projectAccess;
    }

    // A fault is on for everybody who calls the mock, so it is set by who may change the project
    private void requireChange(final String kind, final String projectId) {
        if (projectAccess != null && kind != null && projectId != null && !projectId.isEmpty()) {
            projectAccess.requireChange(kind.toLowerCase(Locale.ROOT), projectId);
        }
    }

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
                "callbackHosts", mockCallbacks.getHosts(),
                "forwardHosts", forwardHosts.getHosts(),
                "faultHeader", mockFaults.getHeader(),
                "maxFaultSeconds", MockFaults.MAX_SECONDS,
                "scenarioHeader", mockScenario.getHeader(),
                "callerParameter", mockCaller.getParameter(),
                "defaultMinutes", TemporaryResponses.DEFAULT_MINUTES,
                "maxMinutes", TemporaryResponses.MAX_MINUTES));
    }

    @Operation(summary = "Check a forwarded endpoint",
            description = "Tells whether Castle Mock forwards to this address. \"hosts\" are the allowed hosts of the setting "
                    + "CASTLEMOCK_FORWARD_HOSTS; while it is empty every host is allowed. \"message\" says why an address is "
                    + "not allowed. The address is saved either way, the list is asked when the mock is called.")
    @RequestMapping(method = RequestMethod.GET, value = "/forward/check")
    public @ResponseBody ResponseEntity<Map<String, Object>> checkForwardedEndpoint(
            @RequestParam(value = "endpoint", required = false) final String endpoint) {
        final String refused = forwardHosts.refused(endpoint);
        final Map<String, Object> answer = new java.util.LinkedHashMap<>();
        answer.put("allowed", refused == null);
        answer.put("limited", forwardHosts.isLimited());
        answer.put("hosts", forwardHosts.getHosts());
        if (refused != null) {
            answer.put("message", refused);
        }
        return ResponseEntity.ok(answer);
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
