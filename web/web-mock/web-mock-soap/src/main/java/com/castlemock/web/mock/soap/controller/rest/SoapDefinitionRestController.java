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


package com.castlemock.web.mock.soap.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.soap.domain.SoapMockResponse;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapPort;
import com.castlemock.model.mock.soap.domain.SoapProject;
import com.castlemock.model.mock.soap.domain.SoapResourceType;
import com.castlemock.service.mock.soap.project.input.ReadSoapMockResponseInput;
import com.castlemock.service.mock.soap.project.input.ReadSoapOperationInput;
import com.castlemock.service.mock.soap.project.input.ReadSoapPortInput;
import com.castlemock.service.mock.soap.project.input.ReadSoapProjectInput;
import com.castlemock.service.mock.soap.project.output.ReadSoapMockResponseOutput;
import com.castlemock.service.mock.soap.project.output.ReadSoapOperationOutput;
import com.castlemock.service.mock.soap.project.output.ReadSoapPortOutput;
import com.castlemock.service.mock.soap.project.output.ReadSoapProjectOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.mock.soap.definition.SoapDefinition;
import com.castlemock.web.mock.soap.definition.SoapDefinitionCheck;
import com.castlemock.web.mock.soap.definition.SoapDefinitionDifference;
import com.castlemock.web.mock.soap.definition.WsdlArchive;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The check of a SOAP project against its WSDL: the setting, whether the WSDL can be used for it,
 * what of a mock response does not match, and what a newer WSDL would change.
 *
 * @since 1.86
 */
@Controller
@RequestMapping("api/rest/soap")
@Tag(name = "SOAP - Definition check", description = "Checks requests and mock responses against the WSDL of the project")
public class SoapDefinitionRestController extends AbstractRestController {

    public record ModeRequest(String mode) {
    }

    private static final String KIND = "SOAP";
    /** More mock responses that do not match than this are not listed */
    private static final int MAX_RESPONSES = 200;
    private static final Logger LOGGER = LoggerFactory.getLogger(SoapDefinitionRestController.class);

    private final DefinitionChecks definitionChecks;
    private final SoapDefinitionCheck soapDefinitionCheck;

    @Autowired
    public SoapDefinitionRestController(final ServiceProcessor serviceProcessor, final DefinitionChecks definitionChecks,
                                        final SoapDefinitionCheck soapDefinitionCheck) {
        super(serviceProcessor);
        this.definitionChecks = definitionChecks;
        this.soapDefinitionCheck = soapDefinitionCheck;
    }

    @Operation(summary = "Get the definition check of a project",
            description = "The mode is OFF, WARN or REFUSE. usable says whether the WSDL and its schema files can be used for the check; when they cannot, reason says why.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> getDefinition(@PathVariable("projectId") final String projectId) {
        return ResponseEntity.ok(state(projectId));
    }

    @Operation(summary = "Set the definition check of a project",
            description = "OFF: nothing is checked. WARN: a request that does not match the WSDL is answered as usual and its event says what did not match. REFUSE: such a request gets a SOAP fault with the reason. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/project/{projectId}/definition")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> setDefinition(@PathVariable("projectId") final String projectId,
                                                         @RequestBody final ModeRequest request,
                                                         final Authentication authentication) {
        try {
            final DefinitionChecks.Mode mode = definitionChecks.set(KIND, projectId, mode(request));
            LOGGER.info("The user {} set the definition check of the SOAP project {} to {}",
                    authentication == null ? "" : authentication.getName(), projectId, mode);
            return ResponseEntity.ok(state(projectId));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

    @Operation(summary = "Check a mock response against the WSDL of the project",
            description = "The saved mock response is checked, whatever the mode of the project. checked is false when the WSDL cannot be used for a check; reason says why.")
    @RequestMapping(method = RequestMethod.GET,
            value = "/project/{projectId}/port/{portId}/operation/{operationId}/mockresponse/{responseId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> checkMockResponse(
            @PathVariable("projectId") final String projectId, @PathVariable("portId") final String portId,
            @PathVariable("operationId") final String operationId, @PathVariable("responseId") final String responseId) {
        final ReadSoapMockResponseOutput output = serviceProcessor.process(ReadSoapMockResponseInput.builder()
                .projectId(projectId)
                .portId(portId)
                .operationId(operationId)
                .mockResponseId(responseId)
                .build());
        final Optional<SoapMockResponse> mockResponse = output.getMockResponse();
        if (mockResponse.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        final SoapDefinition definition = soapDefinitionCheck.of(projectId);
        final Map<String, Object> answer = new LinkedHashMap<>();
        // The body of an advanced template is made for every request: there is nothing to check
        final boolean template = mockResponse.get().getUsingAdvancedTemplate().orElse(false);
        answer.put("checked", definition.usable() && !template);
        if (definition.usable() && template) {
            answer.put("reason", "The response is an advanced template: its body is made for every request and is not checked");
        } else if (definition.usable()) {
            final List<String> problems = definition.response(mockResponse.get().getBody());
            answer.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                    ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
            answer.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
        } else {
            answer.put("reason", definition.reason());
        }
        return ResponseEntity.ok(answer);
    }

    @Operation(summary = "Compare a newer WSDL with the project",
            description = "Nothing of the project is changed. The file is a WSDL, or a zip archive with the WSDL and its schema files, as for the upload. The answer lists the operations that the file adds, the operations of the project that the file does not have, the operations whose request or response is described differently, and the mock responses that do not match the file. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/definition/compare")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> compare(@PathVariable("projectId") final String projectId,
                                                                     @RequestParam("file") final MultipartFile file) {
        final ReadSoapProjectOutput read = serviceProcessor.process(ReadSoapProjectInput.builder()
                .projectId(projectId)
                .build());
        final Optional<SoapProject> project = read == null ? Optional.empty() : read.getProject();
        if (project.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        final List<SoapDefinition.Source> kept = soapDefinitionCheck.sources(projectId);
        final List<SoapDefinition.Source> newer = new ArrayList<>();
        final Map<String, SoapDefinitionDifference.Described> after;
        try {
            final byte[] content = file.getBytes();
            if (WsdlArchive.isZip(content)) {
                final WsdlArchive archive = WsdlArchive.read(content);
                archive.wsdls().forEach((name, bytes) ->
                        newer.add(new SoapDefinition.Source(name, SoapResourceType.WSDL, WsdlArchive.text(bytes))));
                archive.schemas().forEach((name, text) ->
                        newer.add(new SoapDefinition.Source(name, SoapResourceType.SCHEMA, text)));
            } else {
                newer.add(new SoapDefinition.Source(file.getOriginalFilename() == null ? "the uploaded file" : file.getOriginalFilename(),
                        SoapResourceType.WSDL, WsdlArchive.text(content)));
                // An upload of a WSDL alone leaves the schema files of the project as they are
                kept.stream().filter(source -> source.type() == SoapResourceType.SCHEMA).forEach(newer::add);
            }
            after = SoapDefinitionDifference.operations(newer);
        } catch (WsdlArchive.Refused | IllegalArgumentException refused) {
            return ResponseEntity.badRequest().body(Map.of("message", refused.getMessage()));
        } catch (IOException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "The file cannot be read."));
        }
        if (after.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "The file has no port with operations."));
        }
        Map<String, SoapDefinitionDifference.Described> before;
        try {
            before = SoapDefinitionDifference.operations(kept);
        } catch (IllegalArgumentException exception) {
            before = Map.of();
        }
        final SoapDefinition current = soapDefinitionCheck.of(projectId);
        final SoapDefinition next = SoapDefinition.of(newer);

        final Set<String> present = new LinkedHashSet<>();
        final List<String> removed = new ArrayList<>();
        final List<Map<String, Object>> changed = new ArrayList<>();
        final List<Map<String, Object>> responses = new ArrayList<>();
        int unknown = 0;
        int checked = 0;
        int mismatched = 0;
        for (SoapPort listed : project.get().getPorts()) {
            final ReadSoapPortOutput portOutput = serviceProcessor.process(ReadSoapPortInput.builder()
                    .projectId(projectId).portId(listed.getId()).build());
            final Optional<SoapPort> port = portOutput == null ? Optional.empty() : portOutput.getPort();
            if (port.isEmpty()) {
                continue;
            }
            for (SoapOperation summary : port.get().getOperations()) {
                final String key = SoapDefinitionDifference.key(port.get().getName(), summary.getName());
                present.add(key);
                if (!after.containsKey(key)) {
                    removed.add(key);
                } else if (!before.containsKey(key)) {
                    unknown++;
                } else {
                    final List<String> changes = SoapDefinitionDifference.changes(before.get(key), after.get(key));
                    if (!changes.isEmpty()) {
                        changed.add(Map.of("name", key, "changes", changes));
                    }
                }
                if (!next.usable() || !after.containsKey(key)) {
                    // An operation that the file does not have is in the list above; its mock responses are not checked
                    continue;
                }
                final ReadSoapOperationOutput operationOutput = serviceProcessor.process(ReadSoapOperationInput.builder()
                        .projectId(projectId).portId(port.get().getId()).operationId(summary.getId()).build());
                final Optional<SoapOperation> operation = operationOutput == null ? Optional.empty() : operationOutput.getOperation();
                if (operation.isEmpty()) {
                    continue;
                }
                for (SoapMockResponse mockResponse : operation.get().getMockResponses()) {
                    if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
                        // The body of an advanced template is made for every request: nothing to compare
                        continue;
                    }
                    checked++;
                    final List<String> problems = next.response(mockResponse.getBody());
                    if (problems.isEmpty()) {
                        continue;
                    }
                    mismatched++;
                    if (responses.size() >= MAX_RESPONSES) {
                        continue;
                    }
                    final Map<String, Object> response = new LinkedHashMap<>();
                    response.put("name", key + " / " + mockResponse.getName());
                    response.put("link", "/web/soap/project/" + projectId + "/port/" + port.get().getId() + "/operation/"
                            + operation.get().getId() + "/mockresponse/" + mockResponse.getId());
                    response.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                            ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
                    response.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
                    // Already so with the WSDL that the project has now: the newer file does not make it worse
                    response.put("before", current.usable() && !current.response(mockResponse.getBody()).isEmpty());
                    responses.add(response);
                }
            }
        }
        final List<String> added = new ArrayList<>();
        after.keySet().stream().filter(key -> !present.contains(key)).forEach(added::add);

        final Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("added", added);
        answer.put("removed", removed);
        answer.put("changed", changed);
        // Operations that the WSDL of the project does not describe (or the project keeps no WSDL): nothing to compare with
        answer.put("notCompared", unknown);
        answer.put("responsesChecked", next.usable());
        if (next.usable()) {
            answer.put("responses", responses);
            answer.put("responsesTotal", checked);
            answer.put("responsesMore", mismatched - responses.size());
        } else {
            answer.put("responsesReason", next.reason());
        }
        return ResponseEntity.ok(answer);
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
        final SoapDefinition definition = soapDefinitionCheck.of(projectId);
        final Map<String, Object> state = new LinkedHashMap<>();
        state.put("mode", definitionChecks.mode(KIND, projectId));
        state.put("usable", definition.usable());
        state.put("schemas", definition.schemas());
        if (!definition.usable()) {
            state.put("reason", definition.reason());
        }
        return state;
    }

}
