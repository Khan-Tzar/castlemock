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

import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import com.castlemock.web.core.access.ProjectAccess;
import com.castlemock.web.core.history.MockHistory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The history of the changes of the projects.
 */
@Controller
@RequestMapping("/api/rest/core/history")
@Tag(name = "Core - History of the changes", description = "REST Operations for Castle Mock Core")
public class HistoryRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(HistoryRestController.class);
    private static final int MAX = 2000;

    private final MockHistory mockHistory;

    // Who changes a project; not there in a test that builds the controller by hand
    private ProjectAccess projectAccess;

    @Autowired(required = false)
    public void setProjectAccess(final ProjectAccess projectAccess) {
        this.projectAccess = projectAccess;
    }

    public HistoryRestController(final MockHistory mockHistory) {
        this.mockHistory = Objects.requireNonNull(mockHistory, "mockHistory");
    }

    @Operation(summary = "Get the settings of the history",
            description = "For how many days the changes are kept (0: the history is off) and the time of the oldest change that is kept.")
    @RequestMapping(method = RequestMethod.GET, value = "/settings")
    public @ResponseBody ResponseEntity<Map<String, Object>> getSettings() {
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("days", mockHistory.getDays());
        result.put("since", mockHistory.getSince());
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get the history of an object",
            description = "The changes of one object, the newest first. The kind is rest or soap. The level is project, application, resource, method or mockresponse for REST and project, port, resource, operation or mockresponse for SOAP.")
    @RequestMapping(method = RequestMethod.GET, value = "/object/{kind}/{level}/{id}")
    public @ResponseBody ResponseEntity<List<MockHistory.Entry>> getObject(@PathVariable("kind") final String kind,
                                                                           @PathVariable("level") final String level,
                                                                           @PathVariable("id") final String id) {
        return ResponseEntity.ok(mockHistory.ofObject(kind, level, id));
    }

    @Operation(summary = "Get the history of a project and of everything in it",
            description = "The changes of the project, its ports or applications, resources, operations or methods and mock responses, also of the ones that were deleted. The newest first.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{kind}/{projectId}")
    public @ResponseBody ResponseEntity<List<MockHistory.Entry>> getProject(@PathVariable("kind") final String kind,
                                                                            @PathVariable("projectId") final String projectId,
                                                                            @RequestParam(value = "limit", defaultValue = "500") final int limit) {
        return ResponseEntity.ok(mockHistory.ofProject(kind, projectId, limit(limit)));
    }

    @Operation(summary = "Get the latest changes of all projects",
            description = "The newest first, with an optional filter: a part of the user name, the id or a part of the name of the project, and the time from and to in milliseconds. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/latest")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<List<MockHistory.Entry>> getLatest(
            @RequestParam(value = "user", required = false) final String user,
            @RequestParam(value = "project", required = false) final String project,
            @RequestParam(value = "from", required = false) final Long from,
            @RequestParam(value = "to", required = false) final Long to,
            @RequestParam(value = "limit", defaultValue = "200") final int limit) {
        return ResponseEntity.ok(mockHistory.latest(user, project, from, to, limit(limit)));
    }

    @Operation(summary = "Get one change",
            description = "The change with every field of the object before and after it.")
    @RequestMapping(method = RequestMethod.GET, value = "/change/{id}")
    public @ResponseBody ResponseEntity<MockHistory.Detail> getChange(@PathVariable("id") final String id) {
        return ResponseEntity.ok(mockHistory.detail(id));
    }

    @Operation(summary = "Compare two versions of an object",
            description = "The object as it was after each of the two changes, field by field. The two changes have to be of the same object.")
    @RequestMapping(method = RequestMethod.GET, value = "/compare")
    public @ResponseBody ResponseEntity<MockHistory.Detail> compare(@RequestParam("first") final String first,
                                                                    @RequestParam("second") final String second) {
        return ResponseEntity.ok(mockHistory.compare(first, second));
    }

    @Operation(summary = "Restore a version of an object",
            description = "Puts the object back as it was after the given change. For a change that deleted the object it is put back as it was before, with what was deleted together with it. The restore is written to the history. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/change/{id}/restore")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockHistory.Restored> restore(@PathVariable("id") final String id) {
        if (projectAccess != null) {
            // A version is put back by who may change the project, and a version of the project with
            // another owner or edit setting by who may set those
            final MockHistory.Entry entry = mockHistory.detail(id).entry();
            final boolean project = "PROJECT".equals(entry.level());
            final String projectId = project ? entry.objectId() : entry.projectId();
            final String kind = entry.kind() == null ? null : entry.kind().toLowerCase(Locale.ROOT);
            projectAccess.requireNotManaged(kind, projectId);
            projectAccess.requireChange(kind, projectId);
            if (project) {
                final Map<String, String> fields = mockHistory.restoredFields(id);
                projectAccess.requireOwnerChange(kind, projectId, Objects.requireNonNullElse(fields.get("ownerTeam"), ""),
                        Boolean.parseBoolean(fields.get("ownerOnly")));
            }
        }
        final MockHistory.Restored restored = mockHistory.restore(id);
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        LOGGER.info("The user {} restored the version {} from the history: {} objects written",
                authentication == null ? "?" : authentication.getName(), id, restored.objects());
        return ResponseEntity.ok(restored);
    }

    @ExceptionHandler(MockHistory.HistoryException.class)
    public ResponseEntity<Map<String, String>> refused(final MockHistory.HistoryException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    private static int limit(final int limit) {
        return Math.max(1, Math.min(limit, MAX));
    }
}
