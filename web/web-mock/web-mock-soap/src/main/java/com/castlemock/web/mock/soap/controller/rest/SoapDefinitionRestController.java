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
import com.castlemock.service.mock.soap.project.input.ReadSoapMockResponseInput;
import com.castlemock.service.mock.soap.project.output.ReadSoapMockResponseOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.mock.soap.definition.SoapDefinition;
import com.castlemock.web.mock.soap.definition.SoapDefinitionCheck;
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
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The check of a SOAP project against its WSDL: the setting, whether the WSDL can be used for it,
 * and what of a mock response does not match.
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
        answer.put("checked", definition.usable());
        if (definition.usable()) {
            final List<String> problems = definition.response(mockResponse.get().getBody());
            answer.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                    ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
            answer.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
        } else {
            answer.put("reason", definition.reason());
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
