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

import com.castlemock.model.core.project.OverviewProject;
import com.castlemock.model.core.service.project.ProjectServiceFacade;
import com.castlemock.web.core.usage.MockUsage;
import com.castlemock.web.core.usage.MockUsage.Level;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * How often the mocks are called. Nothing is deleted here: the numbers help to prepare a cleanup.
 */
@Controller
@RequestMapping("/api/rest/core/usage")
@Tag(name = "Core - Usage of the mocks", description = "REST Operations for Castle Mock Core")
public class UsageRestController {

    /** The usage of one project */
    public record ProjectUsage(String id, String type, String name, long total, long lastDays, Long lastCall, Long updated) {
    }

    private final MockUsage mockUsage;
    private final ProjectServiceFacade projectServiceFacade;

    public UsageRestController(final MockUsage mockUsage, final ProjectServiceFacade projectServiceFacade) {
        this.mockUsage = Objects.requireNonNull(mockUsage, "mockUsage");
        this.projectServiceFacade = Objects.requireNonNull(projectServiceFacade, "projectServiceFacade");
    }

    @Operation(summary = "Get the usage of all projects",
            description = "For each project the number of calls since the counting started (total), in the last days (lastDays, at most 31) and the time of the last call.")
    @RequestMapping(method = RequestMethod.GET, value = "/projects")
    public @ResponseBody ResponseEntity<Map<String, Object>> getProjects(
            @RequestParam(value = "days", defaultValue = "30") final int days) {
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("since", mockUsage.getSince());
        result.put("days", Math.max(1, Math.min(days, MockUsage.DAYS)));
        result.put("projects", projects(days));
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get the usage of one project",
            description = "The numbers of the project and of its ports or applications, resources, operations or methods and mock responses, by level and id. The type is rest or soap.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{type}/{projectId}")
    public @ResponseBody ResponseEntity<Map<String, Object>> getProject(@PathVariable("type") final String type,
                                                                        @PathVariable("projectId") final String projectId,
                                                                        @RequestParam(value = "days", defaultValue = "30") final int days) {
        final String kind = type.toUpperCase(Locale.ROOT);
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("since", mockUsage.getSince());
        result.put("days", Math.max(1, Math.min(days, MockUsage.DAYS)));
        result.put("project", mockUsage.numbers(kind, Level.PROJECT, projectId, days));
        // All counters of the kind: the page takes the ones of its own rows
        for (final Level level : List.of(Level.GROUP, Level.RESOURCE, Level.TARGET, Level.RESPONSE)) {
            result.put(level.name().toLowerCase(Locale.ROOT), mockUsage.all(kind, level, days));
        }
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get the unused projects",
            description = "The projects with no call for the given number of days, the ones never called first. With format=csv the list is a CSV file. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/unused")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<?> getUnused(@RequestParam(value = "days", defaultValue = "90") final int days,
                                       @RequestParam(value = "format", required = false) final String format) {
        final long limit = System.currentTimeMillis() - Math.max(0, days) * 86_400_000L;
        final List<ProjectUsage> unused = projects(MockUsage.DAYS).stream()
                .filter(project -> project.lastCall() == null || project.lastCall() < limit)
                .sorted(Comparator.comparing((ProjectUsage project) -> project.lastCall() == null ? 0L : project.lastCall())
                        .thenComparing(project -> project.updated() == null ? 0L : project.updated()))
                .toList();
        if ("csv".equalsIgnoreCase(format)) {
            final StringBuilder csv = new StringBuilder("type,id,name,last call,last change,calls since counting\n");
            for (final ProjectUsage project : unused) {
                csv.append(project.type()).append(',')
                        .append(project.id()).append(',')
                        .append(csvText(project.name())).append(',')
                        .append(project.lastCall() == null ? "never" : Instant.ofEpochMilli(project.lastCall()).toString()).append(',')
                        .append(project.updated() == null ? "" : Instant.ofEpochMilli(project.updated()).toString()).append(',')
                        .append(project.total()).append('\n');
            }
            return ResponseEntity.ok()
                    .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"castlemock-unused-projects.csv\"")
                    .body(csv.toString());
        }
        final Map<String, Object> result = new LinkedHashMap<>();
        result.put("since", mockUsage.getSince());
        result.put("days", days);
        result.put("projects", unused);
        return ResponseEntity.ok(result);
    }

    private List<ProjectUsage> projects(final int days) {
        return projectServiceFacade.findAll().stream()
                .map(project -> usage(project, days))
                .toList();
    }

    private ProjectUsage usage(final OverviewProject project, final int days) {
        final String kind = project.getType().toUpperCase(Locale.ROOT);
        final MockUsage.Numbers numbers = mockUsage.numbers(kind, Level.PROJECT, project.getId(), days);
        return new ProjectUsage(project.getId(), project.getType(), project.getName(), numbers.total(), numbers.lastDays(),
                numbers.lastCall(), project.getUpdated() == null ? null : project.getUpdated().getTime());
    }

    /** A text for one field of the CSV file; a leading sign that a spreadsheet reads as a formula is neutralised */
    private static String csvText(final String value) {
        String text = value == null ? "" : value.replaceAll("[\\r\\n]+", " ");
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

}
