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

package com.castlemock.web.mock.grpc.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcProtoServicesInput;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ExportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ImportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServicesForwardedEndpointInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProtoServicesStatusInput;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.DeleteGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.ExportGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.ImportGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcProjectOutput;
import com.castlemock.web.core.access.ProjectAccess;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.core.model.project.CreateProjectRequest;
import com.castlemock.web.core.model.project.UpdateProjectRequest;
import com.castlemock.web.mock.grpc.definition.GrpcDefinitionCheck;
import com.castlemock.web.mock.grpc.definition.WsdlArchive;
import com.castlemock.web.mock.grpc.model.LinkWsdlRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceForwardedEndpointsRequest;
import com.castlemock.web.mock.grpc.model.UpdateGrpcProtoServiceStatusesRequest;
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
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import java.util.ArrayList;
import java.nio.file.Files;
import java.io.FileReader;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Controller
@RequestMapping("api/rest")
@Tag(name="GRPC - Project", description="REST Methods for Castle Mock GRPC Project")
public class GrpcProjectRestController extends AbstractRestController {

    private final Logger LOGGER = LoggerFactory.getLogger(GrpcProjectRestController.class);

    private final FileManager fileManager;

    @Autowired
    public GrpcProjectRestController(final ServiceProcessor serviceProcessor,
                                     final FileManager fileManager){
        super(serviceProcessor);
        this.fileManager = Objects.requireNonNull(fileManager, "fileManager");
    }

    @Operation(summary =  "Get Project")
    @RequestMapping(method = RequestMethod.GET, value = "/grpc/project/{projectId}")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcProject> getProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId){
        final ReadGrpcProjectOutput output = super.serviceProcessor.process(ReadGrpcProjectInput.builder()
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
    @Operation(summary =  "Create GRPC project", description = "Create GRPC project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/grpc/project")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<GrpcProject> createGrpcProject(@RequestBody final CreateProjectRequest request) {
        final CreateGrpcProjectOutput output = super.serviceProcessor.process(CreateGrpcProjectInput.builder()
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
    @Operation(summary =  "Update GRPC project",
            description = "Update GRPC project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/grpc/project/{projectId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<GrpcProject> updateProject(@Parameter(name = "projectId", description = "The id of the project")
                                                                @PathVariable("projectId") final String projectId,
                                                                @RequestBody final UpdateProjectRequest request) {
        if (projectAccess != null) {
            projectAccess.requireOwnerChange("grpc", projectId, request.getOwnerTeam(), request.getOwnerOnly());
        }
        final UpdateGrpcProjectOutput output = super.serviceProcessor.process(UpdateGrpcProjectInput.builder()
                .projectId(projectId)
                .name(request.getName())
                .description(request.getDescription().orElse(null))
                .ownerTeam(request.getOwnerTeam())
                .ownerOnly(request.getOwnerOnly())
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    @Operation(summary =  "Update ProtoService statuses")
    @RequestMapping(method = RequestMethod.PUT, value = "/grpc/project/{projectId}/protoService/status")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateProtoServiceStatuses(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody UpdateGrpcProtoServiceStatusesRequest request){
        request.getProtoServiceIds()
                .forEach(protoServiceId -> super.serviceProcessor.process(UpdateGrpcProtoServicesStatusInput.builder()
                        .projectId(projectId)
                        .protoServiceId(protoServiceId)
                        .methodStatus(request.getStatus())
                        .build()));
        return ResponseEntity.ok().build();
    }

    @Operation(summary =  "Update ProtoService forwarded endpoints")
    @RequestMapping(method = RequestMethod.PUT, value = "/grpc/project/{projectId}/protoService/endpoint/forwarded")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> updateProtoServiceForwardedEndpoints(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody UpdateGrpcProtoServiceForwardedEndpointsRequest request){
        super.serviceProcessor.process(UpdateGrpcProtoServicesForwardedEndpointInput.builder()
                .projectId(projectId)
                .protoServiceIds(request.getProtoServiceIds())
                .forwardedEndpoint(request.getForwardedEndpoint())
                .build());
        return ResponseEntity.ok().build();
    }

    @Operation(summary =  "Upload WSDL")
    @RequestMapping(method = RequestMethod.POST, value = "/grpc/project/{projectId}/wsdl/file")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<?> uploadWSDL(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestParam("file") final MultipartFile multipartFile,
            @RequestParam("generateResponse") final boolean generateResponse){

        final List<File> files = new ArrayList<>();
        File folder = null;
        try {
            final byte[] content = multipartFile.getBytes();
            Map<String, String> schemas = null;
            if (WsdlArchive.isZip(content)) {
                // A WSDL with the files that it needs, as one archive: nothing has to be merged by hand
                final WsdlArchive archive = WsdlArchive.read(content);
                folder = Files.createTempDirectory("castlemock-wsdl-").toFile();
                final Set<String> names = new HashSet<>();
                for (Map.Entry<String, byte[]> wsdl : archive.wsdls().entrySet()) {
                    String name = wsdl.getKey().substring(wsdl.getKey().lastIndexOf('/') + 1);
                    while (!names.add(name)) {
                        name = "_" + name;
                    }
                    final File file = new File(folder, name);
                    Files.write(file.toPath(), wsdl.getValue());
                    files.add(file);
                }
                schemas = archive.schemas();
            } else {
                files.add(fileManager.uploadFile(multipartFile));
            }
            super.serviceProcessor.process(CreateGrpcProtoServicesInput.builder()
                    .projectId(projectId)
                    .files(files)
                    .schemas(schemas)
                    .generateResponse(generateResponse)
                    .includeImports(false)
                    .build());
            if (grpcDefinitionCheck != null) {
                grpcDefinitionCheck.forget(projectId);
            }
            return ResponseEntity.ok().build();
        } catch (WsdlArchive.Refused refused) {
            return ResponseEntity.badRequest().body(Map.of("message", refused.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.badRequest().build();
        } finally {
            if (folder != null) {
                files.forEach(File::delete);
                folder.delete();
            }
        }
    }

    // The compiled WSDL of the projects that are checked; not there in a test that builds the controller by hand
    private GrpcDefinitionCheck grpcDefinitionCheck;

    @Autowired(required = false)
    public void setGrpcDefinitionCheck(final GrpcDefinitionCheck grpcDefinitionCheck) {
        this.grpcDefinitionCheck = grpcDefinitionCheck;
    }

    @Operation(summary =  "Link WSDL")
    @RequestMapping(method = RequestMethod.POST, value = "/grpc/project/{projectId}/wsdl/link")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<Void> linkWSDL(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable(value = "projectId") final String projectId,
            @RequestBody final LinkWsdlRequest request){
        super.serviceProcessor.process(CreateGrpcProtoServicesInput.builder()
                .projectId(projectId)
                .files(null)
                .location(request.getUrl())
                .includeImports(request.getIncludeImports())
                .generateResponse(request.getGenerateResponse())
                .build());
        if (grpcDefinitionCheck != null) {
            grpcDefinitionCheck.forget(projectId);
        }
        return ResponseEntity.ok().build();
    }

    /**
     * The GRPC method deletes a project with a particular ID.
     * @param projectId The project id.
     * @return The deleted project
     */
    @Operation(summary =  "Delete project",
            description = "Delete project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/grpc/project/{projectId}")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcProject> deleteProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable("projectId") final String projectId) {
        final DeleteGrpcProjectOutput output = this.serviceProcessor.process(DeleteGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());    }

    /**
     * The GRPC methods imports a project.
     * @param multipartFile The project file which will be imported.
     * @return A HTTP response.
     */
    @Operation(summary =  "Import project",
            description = "Import project. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/grpc/project/import")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<GrpcProject> importProject(
            @Parameter(name = "file", description = "The project file which will be imported.")
            @RequestParam("file") final MultipartFile multipartFile) {
        return this.importProjectInternally(multipartFile);
    }

    @Operation(summary =  "Import project (Deprecated)",
            description = "Deprecated import project endpoint. Required authorization: Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/core/project/grpc/import")
    @PreAuthorize("hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    @Deprecated
    public @ResponseBody
    ResponseEntity<GrpcProject> deprecatedImportProject(
            @Parameter(name = "file", description = "The project file which will be imported.")
            @RequestParam("file") final MultipartFile multipartFile) {
        return this.importProjectInternally(multipartFile);
    }

    /**
     * The GRPC methods exports a project.
     * @param projectId The id of the project that will be exported.
     * @return A HTTP response.
     */
    @Operation(summary =  "Export project",
            description = "Export project. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/grpc/project/{projectId}/export")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<String> exportProject(
            @Parameter(name = "projectId", description = "The id of the project")
            @PathVariable("projectId") final String projectId) {
        final ExportGrpcProjectOutput output = this.serviceProcessor.process(ExportGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private ResponseEntity<GrpcProject> importProjectInternally(final MultipartFile multipartFile) {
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
            final ImportGrpcProjectOutput output = this.serviceProcessor.process(ImportGrpcProjectInput.builder()
                    .projectRaw(stringBuilder.toString())
                    .importerTeam(importer.map(ProjectAccess.Me::team).orElse(null))
                    .importerAdmin(importer.map(ProjectAccess.Me::admin).orElse(true))
                    .build());

            final GrpcProject project = output.getProject();
            return ResponseEntity.ok(project);
        } catch (Exception e) {
            LOGGER.error("Unable to import project", e);
            throw new RuntimeException(e);
        } finally {
            fileManager.deleteUploadedFile(file);
        }
    }

}
