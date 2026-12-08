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


package com.castlemock.web.mock.grpc.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoServiceInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMockResponseOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMethodOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoServiceOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.mock.grpc.definition.GrpcDefinition;
import com.castlemock.web.mock.grpc.definition.GrpcDefinitionCheck;
import com.castlemock.web.mock.grpc.definition.GrpcDefinitionDifference;
import com.castlemock.service.mock.grpc.proto.ProtoException;
import com.castlemock.web.mock.grpc.definition.ProtoArchive;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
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
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The check of a GRPC project against its WSDL: the setting, whether the WSDL can be used for it,
 * what of a mock response does not match, and what a newer WSDL would change.
 *
 * @since 1.86
 */
@Controller
@RequestMapping("api/rest/grpc")
@Tag(name = "GRPC - Definition check", description = "Checks requests and mock responses against the WSDL of the project")
public class GrpcDefinitionRestController extends AbstractRestController {

    /** More mock responses that do not match than this are not listed */
    private static final int MAX_RESPONSES = 200;

    private final GrpcDefinitionCheck grpcDefinitionCheck;

    @Autowired
    public GrpcDefinitionRestController(final ServiceProcessor serviceProcessor,
                                        final GrpcDefinitionCheck grpcDefinitionCheck) {
        super(serviceProcessor);
        this.grpcDefinitionCheck = grpcDefinitionCheck;
    }

    @Operation(summary = "Get the .proto files of a project",
            description = "usable says whether the files can be read; when they cannot, reason says why and no method of the project is answered. files are their paths.")
    @RequestMapping(method = RequestMethod.GET, value = "/project/{projectId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> getDefinition(@PathVariable("projectId") final String projectId) {
        return ResponseEntity.ok(state(projectId));
    }

    @Operation(summary = "Check a mock response against the .proto files of the project",
            description = "The saved body is checked against the type of the answer of its method. checked is false when there is nothing to check: the files cannot be read, or the body is made for every request (expressions or an advanced template); reason says which.")
    @RequestMapping(method = RequestMethod.GET,
            value = "/project/{projectId}/protoService/{protoServiceId}/method/{methodId}/mockresponse/{responseId}/definition")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> checkMockResponse(
            @PathVariable("projectId") final String projectId, @PathVariable("protoServiceId") final String protoServiceId,
            @PathVariable("methodId") final String methodId, @PathVariable("responseId") final String responseId) {
        final ReadGrpcMockResponseOutput output = serviceProcessor.process(ReadGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(methodId)
                .mockResponseId(responseId)
                .build());
        final Optional<GrpcMockResponse> mockResponse = output.getMockResponse();
        final Optional<String> name = name(projectId, protoServiceId, methodId);
        if (mockResponse.isEmpty() || name.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        final GrpcDefinition definition = grpcDefinitionCheck.of(projectId);
        final Map<String, Object> answer = new LinkedHashMap<>();
        final boolean made = made(mockResponse.get());
        answer.put("checked", definition.usable() && !made);
        if (!definition.usable()) {
            answer.put("reason", definition.reason());
        } else if (made) {
            answer.put("reason", "The body is made for every request (expressions or an advanced template) and is not checked");
        } else {
            answer.put("problems", definition.response(name.get(), mockResponse.get().getBody()));
            answer.put("more", 0);
        }
        return ResponseEntity.ok(answer);
    }

    /** True for a body that is not sent as it is saved */
    private static boolean made(final GrpcMockResponse mockResponse) {
        return mockResponse.getUsingAdvancedTemplate().orElse(false) || mockResponse.getUsingExpressions().orElse(false);
    }

    /** The full name of a method of the project: package.Service/Method */
    private Optional<String> name(final String projectId, final String protoServiceId, final String methodId) {
        final ReadGrpcProtoServiceOutput output = serviceProcessor.process(ReadGrpcProtoServiceInput.builder()
                .projectId(projectId).protoServiceId(protoServiceId).build());
        final Optional<GrpcProtoService> protoService = output == null ? Optional.empty() : output.getProtoService();
        return protoService.flatMap(service -> service.getMethods().stream()
                .filter(method -> method.getId().equals(methodId))
                .findFirst()
                .map(method -> GrpcDefinitionDifference.key(service.getName(), method.getName())));
    }

    @Operation(summary = "Compare newer .proto files with the project",
            description = "Nothing of the project is changed. The files are .proto files or a zip archive of them, as for the upload. The answer lists the methods that the files add, the methods of the project that they no longer have, the methods whose types changed, and the mock responses whose body does not fit the newer type of the answer.")
    @RequestMapping(method = RequestMethod.POST, value = "/project/{projectId}/definition/compare")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> compare(@PathVariable("projectId") final String projectId,
                                                                     @RequestParam("file") final List<MultipartFile> uploaded) {
        final ReadGrpcProjectOutput read = serviceProcessor.process(ReadGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
        final Optional<GrpcProject> project = read == null ? Optional.empty() : read.getProject();
        if (project.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        final List<GrpcDefinition.Source> kept = grpcDefinitionCheck.sources(projectId);
        final List<GrpcDefinition.Source> newer = new ArrayList<>();
        final Map<String, GrpcDefinitionDifference.Described> after;
        try {
            final List<ProtoArchive.Upload> uploads = new ArrayList<>();
            for (MultipartFile file : uploaded) {
                uploads.add(new ProtoArchive.Upload(file.getOriginalFilename(), file.getBytes()));
            }
            ProtoArchive.read(uploads).forEach((name, text) -> newer.add(new GrpcDefinition.Source(name, text)));
            after = GrpcDefinitionDifference.methods(newer);
        } catch (ProtoArchive.Refused | ProtoException refused) {
            return ResponseEntity.badRequest().body(Map.of("message", refused.getMessage()));
        } catch (IOException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "The file cannot be read."));
        }
        if (after.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "The files have no service with methods."));
        }
        Map<String, GrpcDefinitionDifference.Described> before;
        try {
            before = GrpcDefinitionDifference.methods(kept);
        } catch (ProtoException exception) {
            before = Map.of();
        }
        final GrpcDefinition current = grpcDefinitionCheck.of(projectId);
        final GrpcDefinition next = GrpcDefinition.of(newer);
        final Set<String> present = new LinkedHashSet<>();
        final List<String> removed = new ArrayList<>();
        final List<Map<String, Object>> changed = new ArrayList<>();
        final List<Map<String, Object>> responses = new ArrayList<>();
        int unknown = 0;
        int checked = 0;
        int mismatched = 0;
        for (GrpcProtoService listed : project.get().getProtoServices()) {
            final ReadGrpcProtoServiceOutput protoServiceOutput = serviceProcessor.process(ReadGrpcProtoServiceInput.builder()
                    .projectId(projectId).protoServiceId(listed.getId()).build());
            final Optional<GrpcProtoService> protoService = protoServiceOutput == null ? Optional.empty() : protoServiceOutput.getProtoService();
            if (protoService.isEmpty()) {
                continue;
            }
            for (GrpcMethod summary : protoService.get().getMethods()) {
                final String key = GrpcDefinitionDifference.key(protoService.get().getName(), summary.getName());
                present.add(key);
                if (!after.containsKey(key)) {
                    removed.add(key);
                } else if (!before.containsKey(key)) {
                    unknown++;
                } else {
                    final List<String> changes = GrpcDefinitionDifference.changes(before.get(key), after.get(key));
                    if (!changes.isEmpty()) {
                        changed.add(Map.of("name", key, "changes", changes));
                    }
                }
                if (!next.usable() || !after.containsKey(key)) {
                    // An method that the file does not have is in the list above; its mock responses are not checked
                    continue;
                }
                final ReadGrpcMethodOutput methodOutput = serviceProcessor.process(ReadGrpcMethodInput.builder()
                        .projectId(projectId).protoServiceId(protoService.get().getId()).methodId(summary.getId()).build());
                final Optional<GrpcMethod> method = methodOutput == null ? Optional.empty() : methodOutput.getMethod();
                if (method.isEmpty()) {
                    continue;
                }
                for (GrpcMockResponse mockResponse : method.get().getMockResponses()) {
                    if (made(mockResponse)) {
                        // A body that is made for every request: nothing to compare
                        continue;
                    }
                    checked++;
                    final List<String> problems = next.response(key, mockResponse.getBody());
                    if (problems.isEmpty()) {
                        continue;
                    }
                    mismatched++;
                    if (responses.size() >= MAX_RESPONSES) {
                        continue;
                    }
                    final Map<String, Object> response = new LinkedHashMap<>();
                    response.put("name", key + " / " + mockResponse.getName());
                    response.put("link", "/web/grpc/project/" + projectId + "/protoService/" + protoService.get().getId() + "/method/"
                            + method.get().getId() + "/mockresponse/" + mockResponse.getId());
                    response.put("problems", problems.size() > DefinitionChecks.MAX_PROBLEMS
                            ? problems.subList(0, DefinitionChecks.MAX_PROBLEMS) : problems);
                    response.put("more", Math.max(0, problems.size() - DefinitionChecks.MAX_PROBLEMS));
                    // Already so with the files that the project has now: the newer file does not make it worse
                    response.put("before", current.usable() && !current.response(key, mockResponse.getBody()).isEmpty());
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
        // Methods that the files of the project do not describe (or the project keeps no file): nothing to compare with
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

    private Map<String, Object> state(final String projectId) {
        final GrpcDefinition definition = grpcDefinitionCheck.of(projectId);
        final Map<String, Object> state = new LinkedHashMap<>();
        state.put("usable", definition.usable());
        state.put("files", definition.files());
        if (!definition.usable()) {
            state.put("reason", definition.reason());
        }
        return state;
    }
}
