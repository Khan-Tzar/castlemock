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

import com.castlemock.web.core.git.MockGit;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core/git")
@Tag(name = "Core - Git", description = "The copy of every project in a git repository. For administrators")
public class GitRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(GitRestController.class);

    private final MockGit mockGit;

    public GitRestController(final MockGit mockGit) {
        this.mockGit = Objects.requireNonNull(mockGit, "mockGit");
    }

    @Operation(summary = "The copy of the projects in git", description = "Whether the projects are written to a git repository, to which one and which branch, the last commit, the changes that wait to be written, the commits that are not pushed yet and the last error. The token is never part of the answer. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET)
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockGit.Status> status() {
        return ResponseEntity.ok(mockGit.status());
    }

    @Operation(summary = "Write every project to git now", description = "Every project is written again as Castle Mock has it and pushed; when nothing differs there is no new commit. The answer is the state after it, or after two minutes when it takes longer. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/write")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockGit.Status> write() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        LOGGER.info("The user {} asked for every project to be written to git", authentication == null ? "?" : authentication.getName());
        return ResponseEntity.ok(mockGit.writeEverything());
    }

    /** A project to mark as managed in git, or not any more */
    public record ManagedRequest(String kind, String projectId, boolean managed) {
    }

    @Operation(summary = "Mark a project as managed in git", description = "A project that is managed in git is loaded from the branch of the repository: a change merged there is loaded into Castle Mock, a change that cannot be loaded is refused with the reason, and the project is not changed on its pages. When it is marked, Castle Mock writes it once more as it has it. With managed false it is written by Castle Mock again, as every other project. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/managed")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockGit.Status> managed(@org.springframework.web.bind.annotation.RequestBody final ManagedRequest request) {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        LOGGER.info("The user {} marked the {} project {} as {}", authentication == null ? "?" : authentication.getName(),
                String.valueOf(request.kind()).replaceAll("[\\p{Cntrl}]", "?"), String.valueOf(request.projectId()).replaceAll("[\\p{Cntrl}]", "?"),
                request.managed() ? "managed in git" : "not managed in git");
        return ResponseEntity.ok(mockGit.manage(request.kind(), request.projectId(), request.managed()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> wrong(final IllegalArgumentException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> refused(final IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", exception.getMessage()));
    }

}
