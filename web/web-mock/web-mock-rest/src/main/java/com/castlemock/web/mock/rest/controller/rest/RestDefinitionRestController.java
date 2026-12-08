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


package com.castlemock.web.mock.rest.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.rest.RestDefinitionType;
import com.castlemock.model.mock.rest.domain.RestApplication;
import com.castlemock.model.mock.rest.domain.RestMethod;
import com.castlemock.model.mock.rest.domain.RestMockResponse;
import com.castlemock.model.mock.rest.domain.RestProject;
import com.castlemock.model.mock.rest.domain.RestResource;
import com.castlemock.service.mock.rest.project.input.ReadRestApplicationInput;
import com.castlemock.service.mock.rest.project.input.ReadRestMethodInput;
import com.castlemock.service.mock.rest.project.input.ReadRestMockResponseInput;
import com.castlemock.service.mock.rest.project.input.ReadRestProjectInput;
import com.castlemock.service.mock.rest.project.input.ReadRestResourceInput;
import com.castlemock.service.mock.rest.project.output.ReadRestApplicationOutput;
import com.castlemock.service.mock.rest.project.output.ReadRestMethodOutput;
import com.castlemock.service.mock.rest.project.output.ReadRestMockResponseOutput;
import com.castlemock.service.mock.rest.project.output.ReadRestProjectOutput;
import com.castlemock.service.mock.rest.project.output.ReadRestResourceOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.mock.rest.definition.RestDefinition;
import com.castlemock.web.mock.rest.definition.RestDefinitionCheck;
import com.castlemock.web.mock.rest.definition.RestDefinitionStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The check of a REST project against its definition (OpenAPI, Swagger): the setting, the files
 * that are kept with the project, what of a mock response does not match, and what a newer file
 * would change.
 *
 * @since 1.86
 */
@Controller
@RequestMapping("api/rest/rest")
@Tag(name = "REST - Definition check", description = "Checks requests and mock responses against the OpenAPI or Swagger file of the project")
public class RestDefinitionRestController extends AbstractRestController {

    public record ModeRequest(String mode) {
    }

    private static final String KIND = "REST";
    /** More mock responses that do not match than this are not listed */
    private static final int MAX_RESPONSES = 200;
    private static final Logger LOGGER = LoggerFactory.getLogger(RestDefinitionRestController.class);

    private final DefinitionChecks definitionChecks;
    private final RestDefinitionCheck restDefinitionCheck;
    private final RestDefinitionStore restDefinitionStore;

    @Autowired
    public RestDefinitionRestController(final ServiceProcessor serviceProcessor, final DefinitionChecks definitionChecks,
                                        final RestDefinitionCheck restDefinitionCheck,
                                        final RestDefinitionStore restDefinitionStore) {
        super(serviceProcessor);
        this.definitionChecks = definitionChecks;
        this.restDefinitionCheck = restDefinitionCheck;
        this.restDefinitionStore = restDefinitionStore;
    }

    @Operation(summary = "Get the definition check of a project",
            description = "The mode is OFF, WARN or REFUSE. files are the definition files that are kept with the project. usable says whether they can be used for the check; when they cannot, reason says why.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> getDefinition(@PathVariable("projectId") final String projectId) {
        return ResponseEntity.ok(state(projectId));
    }

    @Operation(summary = "Set the definition check of a project",
            description = "OFF: nothing is checked. WARN: a request that does not match the definition is answered as usual and its event says what did not match. REFUSE: such a request gets the status 400 with the reason. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/definition")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> setDefinition(@PathVariable("projectId") final String projectId,
                                                         @RequestBody final ModeRequest request,
                                                         final Authentication authentication) {
        try {
            final DefinitionChecks.Mode mode = definitionChecks.set(KIND, projectId, mode(request));
            LOGGER.info("The user {} set the definition check of the REST project {} to {}",
                    authentication == null ? "" : authentication.getName(), projectId, mode);
            return ResponseEntity.ok(state(projectId));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @Operation(summary = "Download a definition file that is kept with the project")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/definition/file/{fileId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public ResponseEntity<byte[]> getFile(@PathVariable("projectId") final String projectId,
                                          @PathVariable("fileId") final String fileId) {
        final Optional<RestDefinitionStore.Entry> entry = restDefinitionStore.list(projectId).stream()
                .filter(file -> file.id().equals(fileId))
                .findFirst();
        final Optional<String> content = restDefinitionStore.content(projectId, fileId);
        if (entry.isEmpty() || content.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // Always a download of plain text: the file of a user is never shown as a page of this site
        final String name = entry.get().name().replaceAll("[^A-Za-z0-9._-]", "_");
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(content.get().getBytes(StandardCharsets.UTF_8));
    }

    @Operation(summary = "Delete a definition file that is kept with the project",
            description = "Nothing of the project changes: its applications, resources, methods and mock responses stay. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/project/{projectId}/definition/file/{fileId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> deleteFile(@PathVariable("projectId") final String projectId,
                                                      @PathVariable("fileId") final String fileId,
                                                      final Authentication authentication) {
        if (!restDefinitionStore.delete(projectId, fileId)) {
            return ResponseEntity.notFound().build();
        }
        LOGGER.info("The user {} deleted the definition file {} of the REST project {}",
                authentication == null ? "" : authentication.getName(), fileId, projectId);
        return ResponseEntity.ok(state(projectId));
    }

    @Operation(summary = "Check a mock response against the definition of the project",
            description = "The saved mock response is checked, whatever the mode of the project. checked is false when the definition cannot be used for a check; reason says why.")
    @RequestMapping(method = RequestMethod.GET,
            value = "/project/{projectId}/application/{applicationId}/resource/{resourceId}/method/{methodId}/mockresponse/{responseId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> checkMockResponse(
            @PathVariable("projectId") final String projectId, @PathVariable("applicationId") final String applicationId,
            @PathVariable("resourceId") final String resourceId, @PathVariable("methodId") final String methodId,
            @PathVariable("responseId") final String responseId) {
        final ReadRestMockResponseOutput responseOutput = serviceProcessor.process(ReadRestMockResponseInput.builder()
                .projectId(projectId).applicationId(applicationId).resourceId(resourceId).methodId(methodId)
                .mockResponseId(responseId).build());
        final ReadRestResourceOutput resourceOutput = serviceProcessor.process(ReadRestResourceInput.builder()
                .projectId(projectId).applicationId(applicationId).resourceId(resourceId).build());
        final ReadRestMethodOutput methodOutput = serviceProcessor.process(ReadRestMethodInput.builder()
                .projectId(projectId).applicationId(applicationId).resourceId(resourceId).methodId(methodId).build());
        final Optional<RestMockResponse> mockResponse = responseOutput.getMockResponse();
        final Optional<RestResource> resource = resourceOutput.getResource();
        final Optional<RestMethod> method = methodOutput.getMethod();
        if (mockResponse.isEmpty() || resource.isEmpty() || method.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        final RestDefinition definition = restDefinitionCheck.of(projectId);
        final Map<String, Object> answer = new LinkedHashMap<>();
        // The body of an advanced template is made for every request: there is nothing to check
        final boolean template = mockResponse.get().getUsingAdvancedTemplate().orElse(false);
        answer.put("checked", definition.usable() && !template);
        if (definition.usable() && template) {
            answer.put("reason", "The response is an advanced template: its body is made for every request and is not checked");
        } else if (definition.usable()) {
            final List<String> problems = definition.response(method.get().getHttpMethod().name(), resource.get().getUri(),
                    mockResponse.get().getHttpStatusCode(), contentType(mockResponse.get()), mockResponse.get().getBody().orElse(null));
            answer.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                    ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
            answer.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
        } else {
            answer.put("reason", definition.reason());
            answer.put("none", definition.files() == 0);
        }
        return ResponseEntity.ok(answer);
    }

    @Operation(summary = "Compare a newer definition file with the project",
            description = "Nothing of the project is changed. The file is OpenAPI or Swagger, as for the upload; it takes the place of the kept file with the same name. The answer lists the methods that the file adds, the methods of the project that the definition does not have, the methods whose parameters, request body or responses are described differently, and the mock responses that do not match. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/definition/compare")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> compare(@PathVariable("projectId") final String projectId,
                                                                     @RequestParam("file") final MultipartFile file,
                                                                     @RequestParam("definitionType") final RestDefinitionType definitionType) {
        final ReadRestProjectOutput read = serviceProcessor.process(ReadRestProjectInput.builder()
                .projectId(projectId)
                .build());
        final Optional<RestProject> project = read == null ? Optional.empty() : read.getProject();
        if (project.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (definitionType != RestDefinitionType.OPENAPI && definitionType != RestDefinitionType.SWAGGER) {
            return ResponseEntity.badRequest().body(Map.of("message", "Only OpenAPI and Swagger files can be compared."));
        }
        final String name = RestDefinitionStore.nameOf(file.getOriginalFilename());
        final RestDefinition.Source uploaded;
        try {
            uploaded = new RestDefinition.Source(name, definitionType, new String(file.getBytes(), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "The file cannot be read."));
        }
        final RestDefinition alone = RestDefinition.of(List.of(uploaded));
        if (!alone.usable()) {
            return ResponseEntity.badRequest().body(Map.of("message", alone.reason()));
        }
        // The definition as it would be after the upload: the kept files, with this one in the place of its older version
        final List<RestDefinition.Source> sources = new ArrayList<>();
        for (RestDefinitionStore.Entry entry : restDefinitionStore.list(projectId)) {
            if (!entry.name().equalsIgnoreCase(name)) {
                restDefinitionStore.content(projectId, entry.id()).ifPresent(content ->
                        sources.add(new RestDefinition.Source(entry.name(), entry.type(), content)));
            }
        }
        sources.add(uploaded);
        final RestDefinition next = RestDefinition.of(sources);
        final RestDefinition current = restDefinitionCheck.of(projectId);

        final Set<String> present = new HashSet<>();
        final List<String> removed = new ArrayList<>();
        final List<Map<String, Object>> changed = new ArrayList<>();
        final List<Map<String, Object>> responses = new ArrayList<>();
        int unknown = 0;
        int checked = 0;
        int mismatched = 0;
        for (RestApplication listed : project.get().getApplications()) {
            final ReadRestApplicationOutput applicationOutput = serviceProcessor.process(ReadRestApplicationInput.builder()
                    .projectId(projectId).applicationId(listed.getId()).build());
            final Optional<RestApplication> application = applicationOutput == null ? Optional.empty() : applicationOutput.getApplicationId();
            if (application.isEmpty()) {
                continue;
            }
            for (RestResource listedResource : application.get().getResources()) {
                final ReadRestResourceOutput resourceOutput = serviceProcessor.process(ReadRestResourceInput.builder()
                        .projectId(projectId).applicationId(listed.getId()).resourceId(listedResource.getId()).build());
                final Optional<RestResource> resource = resourceOutput == null ? Optional.empty() : resourceOutput.getResource();
                if (resource.isEmpty()) {
                    continue;
                }
                for (RestMethod listedMethod : resource.get().getMethods()) {
                    final String httpMethod = listedMethod.getHttpMethod().name();
                    final String uri = resource.get().getUri();
                    final Optional<RestDefinition.Described> after = next.operation(httpMethod, uri);
                    if (after.isEmpty()) {
                        removed.add(httpMethod + " " + uri);
                        continue;
                    }
                    present.add(after.get().file() + " " + after.get().name());
                    final Optional<RestDefinition.Described> before = current.operation(httpMethod, uri);
                    if (before.isEmpty()) {
                        unknown++;
                    } else {
                        final List<String> changes = RestDefinition.changes(before.get(), after.get());
                        if (!changes.isEmpty()) {
                            changed.add(Map.of("name", httpMethod + " " + uri, "changes", changes));
                        }
                    }
                    final ReadRestMethodOutput methodOutput = serviceProcessor.process(ReadRestMethodInput.builder()
                            .projectId(projectId).applicationId(listed.getId()).resourceId(resource.get().getId())
                            .methodId(listedMethod.getId()).build());
                    final Optional<RestMethod> method = methodOutput == null ? Optional.empty() : methodOutput.getMethod();
                    if (method.isEmpty()) {
                        continue;
                    }
                    for (RestMockResponse mockResponse : method.get().getMockResponses()) {
                        if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
                            // The body of an advanced template is made for every request: nothing to compare
                            continue;
                        }
                        checked++;
                        final String contentType = contentType(mockResponse);
                        final String body = mockResponse.getBody().orElse(null);
                        final List<String> problems = next.response(httpMethod, uri, mockResponse.getHttpStatusCode(), contentType, body);
                        if (problems.isEmpty()) {
                            continue;
                        }
                        mismatched++;
                        if (responses.size() >= MAX_RESPONSES) {
                            continue;
                        }
                        final Map<String, Object> response = new LinkedHashMap<>();
                        response.put("name", httpMethod + " " + uri + " / " + mockResponse.getName());
                        response.put("link", "/web/rest/project/" + projectId + "/application/" + listed.getId() + "/resource/"
                                + resource.get().getId() + "/method/" + listedMethod.getId() + "/mockresponse/" + mockResponse.getId());
                        response.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                                ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
                        response.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
                        // Already so with the definition that the project has now: the newer file does not make it worse
                        response.put("before", current.usable() && !current.response(httpMethod, uri,
                                mockResponse.getHttpStatusCode(), contentType, body).isEmpty());
                        responses.add(response);
                    }
                }
            }
        }
        final List<String> added = new ArrayList<>();
        for (RestDefinition.Described described : alone.operations()) {
            if (!present.contains(described.file() + " " + described.name())) {
                added.add(described.name());
            }
        }

        final Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("added", added);
        answer.put("removed", removed);
        answer.put("changed", changed);
        // Methods that the kept definition does not describe (or the project keeps no file): nothing to compare with
        answer.put("notCompared", unknown);
        answer.put("responsesChecked", true);
        answer.put("responses", responses);
        answer.put("responsesTotal", checked);
        answer.put("responsesMore", mismatched - responses.size());
        return ResponseEntity.ok(answer);
    }

    private static String contentType(final RestMockResponse mockResponse) {
        String contentType = null;
        for (HttpHeader header : mockResponse.getHttpHeaders()) {
            if ("content-type".equals(header.getName().toLowerCase(Locale.ROOT))) {
                contentType = header.getValue();
            }
        }
        return contentType;
    }

    /** The mode of the request; null when it is missing or not one of the three, and the answer says which they are */
    private static DefinitionChecks.Mode mode(final ModeRequest request) {
        if (request == null || request.mode() == null) {
            return null;
        }
        try {
            return DefinitionChecks.Mode.valueOf(request.mode().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private Map<String, Object> state(final String projectId) {
        final RestDefinition definition = restDefinitionCheck.of(projectId);
        final Map<String, Object> state = new LinkedHashMap<>();
        state.put("mode", definitionChecks.mode(KIND, projectId));
        state.put("usable", definition.usable());
        state.put("files", restDefinitionStore.list(projectId));
        if (!definition.usable()) {
            state.put("reason", definition.reason());
        }
        return state;
    }

}
