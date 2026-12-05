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

import com.castlemock.web.core.access.ProjectAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core/project")
@Tag(name = "Core - Owner team", description = "The owner team of a project and who changes the project")
public class ProjectAccessRestController {

    private final ProjectAccess projectAccess;

    public ProjectAccessRestController(final ProjectAccess projectAccess) {
        this.projectAccess = Objects.requireNonNull(projectAccess, "projectAccess");
    }

    @Operation(summary = "Who changes a project",
            description = "The owner team of the project, whether only the owner team changes it, whether the current user may change it and may set its owner, and the users of the owner team to ask. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/{type}/{projectId}/access")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<ProjectAccess.Access> access(@PathVariable("type") final String type,
                                                                     @PathVariable("projectId") final String projectId) {
        return projectAccess.access(type, projectId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "The teams",
            description = "The teams of the users and of the projects, to choose an owner from, and the team of the current user. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/teams")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<ProjectAccess.Teams> teams() {
        return ResponseEntity.ok(projectAccess.teams());
    }

}
