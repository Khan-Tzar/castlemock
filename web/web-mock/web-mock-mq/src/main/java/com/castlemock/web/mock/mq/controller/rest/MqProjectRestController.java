/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.web.mock.mq.controller.rest;

import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.service.mock.mq.project.input.CreateMqChannelInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqBrokerInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqChannelsStatusInput;
import com.castlemock.service.mock.mq.project.output.CreateMqChannelOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqBrokerOutput;
import com.castlemock.web.mock.mq.model.CreateMqChannelRequest;
import com.castlemock.web.mock.mq.model.UpdateMqBrokerRequest;
import com.castlemock.web.mock.mq.model.UpdateMqChannelStatusesRequest;
import java.util.Map;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.mock.mq.project.input.CreateMqProjectInput;
import com.castlemock.service.mock.mq.project.input.DeleteMqProjectInput;
import com.castlemock.service.mock.mq.project.input.ExportMqProjectInput;
import com.castlemock.service.mock.mq.project.input.ImportMqProjectInput;
import com.castlemock.service.mock.mq.project.input.ReadMqProjectInput;
import com.castlemock.service.mock.mq.project.input.UpdateMqProjectInput;
import com.castlemock.service.mock.mq.project.output.CreateMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.DeleteMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.ExportMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.ImportMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.ReadMqProjectOutput;
import com.castlemock.service.mock.mq.project.output.UpdateMqProjectOutput;
import com.castlemock.web.core.access.ProjectAccess;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.model.project.CreateProjectRequest;
import com.castlemock.web.core.model.project.UpdateProjectRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.File;
import java.util.Map;
import java.io.FileReader;
import java.util.Objects;
import java.util.Optional;

@Controller
@RequestMapping("api/rest")
@Tag(name="message queue - Project", description="message queue: Project")
public class MqProjectRestController extends AbstractRestController {

    private final Logger LOGGER = LoggerFactory.getLogger(MqProjectRestController.class);

    private final FileManager fileManager;

    @Autowired
    public MqProjectRestController(final ServiceProcessor serviceProcessor,
                                     final FileManager fileManager){
        super(serviceProcessor);
        this.fileManager = Objects.requireNonNull(fileManager, "fileManager");
    }

    @Operation(summary =  "Get Project")
    @RequestMapping(method = RequestMethod.GET, value = "/mq/project/{projectId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqProject> getProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId){
        final ReadMqProjectOutput output = super.serviceProcessor.process(ReadMqProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * The method creates a new project
     * @return The retrieved project.
     */
    @Operation(summary =  "Create message queue project", description = "Create message queue project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/mq/project")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MqProject> createMqProject(@RequestBody final CreateProjectRequest request) {
        final CreateMqProjectOutput output = super.serviceProcessor.process(CreateMqProjectInput.builder()
                .name(request.getName())
                .description(request.getDescription().orElse(null))
                .ownerTeam(projectAccess == null ? request.getOwnerTeam() : projectAccess.ownerOfNew(request.getOwnerTeam()))
                .build());

        return ResponseEntity.ok(output.getProject());
    }

    /**
     * The method updates an existing project
     * @return The updated project.
     */
    @Operation(summary =  "Update message queue project",
            description = "Update message queue project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/mq/project/{projectId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MqProject> updateProject(@Parameter(name = "projectId", description = "The id of the project")
                                                                @PathVariable("projectId") final String projectId,
                                                                @RequestBody final UpdateProjectRequest request) {
        if (projectAccess != null) {
            projectAccess.requireOwnerChange("mq", projectId, request.getOwnerTeam(), request.getOwnerOnly());
        }
        final UpdateMqProjectOutput output = super.serviceProcessor.process(UpdateMqProjectInput.builder()
                .projectId(projectId)
                .name(request.getName())
                .description(request.getDescription().orElse(null))
                .ownerTeam(request.getOwnerTeam())
                .ownerOnly(request.getOwnerOnly())
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary =  "Set the broker of a project",
            description = "The kind of the broker (ARTEMIS, ACTIVEMQ or KAFKA), its address and the user. A request without brokerPassword keeps the password that is kept already; an empty one takes it away. The password is never returned. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/mq/project/{projectId}/broker")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqProject> updateBroker(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody final UpdateMqBrokerRequest request){
        final UpdateMqBrokerOutput output = super.serviceProcessor.process(UpdateMqBrokerInput.builder()
                .projectId(projectId)
                .brokerType(request.getBrokerType().orElse(null))
                .brokerUrl(request.getBrokerUrl().orElse(null))
                .brokerUser(request.getBrokerUser().orElse(null))
                .brokerPassword(request.getBrokerPassword().orElse(null))
                .build());
        look();
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Create a channel",
            description = "A channel reads one queue or topic and, with a reply destination, answers on another. It is created switched off. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/mq/project/{projectId}/channel")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqChannel> createChannel(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody final CreateMqChannelRequest request){
        final CreateMqChannelOutput output = super.serviceProcessor.process(CreateMqChannelInput.builder()
                .projectId(projectId)
                .name(request.getName())
                .requestDestination(request.getRequestDestination().orElse(null))
                .replyDestination(request.getReplyDestination().orElse(null))
                .topic(request.getTopic().orElse(null))
                .build());
        return ResponseEntity.ok(output.getChannel());
    }

    @Operation(summary =  "Update channel statuses")
    @RequestMapping(method = RequestMethod.PUT, value = "/mq/project/{projectId}/channel/status")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateChannelStatuses(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody UpdateMqChannelStatusesRequest request){
        request.getChannelIds()
                .forEach(channelId -> super.serviceProcessor.process(UpdateMqChannelsStatusInput.builder()
                        .projectId(projectId)
                        .channelId(channelId)
                        .channelStatus(request.getStatus())
                        .build()));
        look();
        return ResponseEntity.ok().build();
    }

    // The engine that reads the brokers; not there in a test that builds the controller by hand
    private com.castlemock.web.mock.mq.engine.MqEngine engine;

    @Autowired(required = false)
    public void setEngine(final com.castlemock.web.mock.mq.engine.MqEngine engine) {
        this.engine = engine;
    }

    private void look() {
        if (this.engine != null) {
            this.engine.look();
        }
    }

    /** What a request asks for and cannot be done is answered with its reason */
    @org.springframework.web.bind.annotation.ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> refused(final IllegalArgumentException refused) {
        return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(refused.getMessage())));
    }

    /**
     * The method deletes a project with a particular ID.
     * @param projectId The project id.
     * @return The deleted project
     */
    @Operation(summary =  "Delete project",
            description = "Delete project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/mq/project/{projectId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqProject> deleteProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable("projectId") final String projectId) {
        final DeleteMqProjectOutput output = this.serviceProcessor.process(DeleteMqProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    /**
     * The method imports a project.
     * @param multipartFile The project file which will be imported.
     * @return A HTTP response.
     */
    @Operation(summary =  "Import project",
            description = "Import project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/mq/project/import")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<MqProject> importProject(
            @Parameter(name = "file", description = "The project file which will be imported.")
            @RequestParam("file") final MultipartFile multipartFile) {
        return this.importProjectInternally(multipartFile);
    }

    @Operation(summary =  "Import project (Deprecated)",
            description = "Deprecated import project endpoint. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/core/project/mq/import")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    @Deprecated
    public @ResponseBody
    ResponseEntity<MqProject> deprecatedImportProject(
            @Parameter(name = "file", description = "The project file which will be imported.")
            @RequestParam("file") final MultipartFile multipartFile) {
        return this.importProjectInternally(multipartFile);
    }

    /**
     * The method exports a project.
     * @param projectId The id of the project that will be exported.
     * @return A HTTP response.
     */
    @Operation(summary =  "Export project",
            description = "Export project. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/mq/project/{projectId}/export")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<String> exportProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable("projectId") final String projectId) {
        final ExportMqProjectOutput output = this.serviceProcessor.process(ExportMqProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<MqProject> importProjectInternally(final MultipartFile multipartFile) {
        File file = null;
        try {
            file = fileManager.uploadFile(multipartFile);
            final BufferedReader bufferedReader = new BufferedReader(new FileReader(file));
            final StringBuilder stringBuilder = new StringBuilder();

            String line;
            while ((line = bufferedReader.readLine()) != null)
            {
                stringBuilder.append(line).append("\n");
            }

            final Optional<ProjectAccess.Me> importer = projectAccess == null ? Optional.empty() : projectAccess.me();
            final ImportMqProjectOutput output = this.serviceProcessor.process(ImportMqProjectInput.builder()
                    .projectRaw(stringBuilder.toString())
                    .importerTeam(importer.map(ProjectAccess.Me::team).orElse(null))
                    .importerAdmin(importer.map(ProjectAccess.Me::admin).orElse(true))
                    .build());

            final MqProject project = output.getProject();
            return ResponseEntity.ok(project);
        } catch (Exception e) {
            LOGGER.error("Unable to import project", e);
            throw new RuntimeException(e);
        } finally {
            fileManager.deleteUploadedFile(file);
        }
    }

}
