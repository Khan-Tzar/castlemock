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

import com.castlemock.web.core.backup.MockBackup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core/backup")
@Tag(name = "Core - Backup", description = "A backup of everything as one file, and the restore from such a file. For administrators")
public class BackupRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(BackupRestController.class);

    public record RestoreRequest(String token, Boolean everything, List<String> projects) {
    }

    /** How many parts the downloaded backup left out; they are named in its backup.json */
    static final String LEFT_OUT = "X-Castlemock-Left-Out";

    private final MockBackup mockBackup;

    public BackupRestController(final MockBackup mockBackup) {
        this.mockBackup = Objects.requireNonNull(mockBackup, "mockBackup");
    }

    @Operation(summary = "The scheduled backup", description = "Whether a backup is written on a schedule, where, how many are kept and the last one with its time and size. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET)
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockBackup.Info> info() {
        return ResponseEntity.ok(mockBackup.info());
    }

    @Operation(summary = "Write a backup into the backup folder now", description = "The same file as the schedule writes, into the folder of the setting CASTLEMOCK_BACKUP_FOLDER; the oldest ones over the number kept are deleted. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/run")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockBackup.Info> run() {
        return ResponseEntity.ok(mockBackup.writeScheduled(user()));
    }

    @Operation(summary = "Make a backup and download it", description = "A zip archive with every project in the format of an exported project, the users with their passwords as the hashes they are kept as (left out with users=false), the settings and backup.json that lists the content. A part that cannot be read (a resource whose file is missing) is left out and named in backup.json under leftOut; the header X-Castlemock-Left-Out has their number. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/download")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<InputStreamResource> download(
            @Parameter(description = "false leaves the users, and so their password hashes, out of the file")
            @RequestParam(value = "users", defaultValue = "true") final boolean users) throws IOException {
        final Path file = Files.createTempFile("castlemock-backup-", ".zip");
        final MockBackup.Manifest manifest;
        try (OutputStream output = Files.newOutputStream(file)) {
            manifest = mockBackup.write(output, user(), users);
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(file);
            throw exception;
        }
        final long size = Files.size(file);
        LOGGER.info("The user {} downloaded a backup: {} projects, {}, {} bytes, {} left out", user(),
                manifest.projects().size(), users ? manifest.users().size() + " users" : "without the users", size,
                manifest.leftOut().size());
        // The temporary file is deleted when it has been sent
        final InputStream input = new FilterInputStream(Files.newInputStream(file)) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    Files.deleteIfExists(file);
                }
            }
        };
        final String name = "castlemock-backup-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date(manifest.created())) + ".zip";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .header(LEFT_OUT, String.valueOf(manifest.leftOut().size()))
                .contentType(MediaType.parseMediaType("application/zip"))
                .contentLength(size)
                .body(new InputStreamResource(input));
    }

    @Operation(summary = "Upload a backup file and see what a restore would do", description = "Nothing is changed. The answer lists every project, user and setting of the file as ADD, REPLACE or SAME, and a token that names the uploaded file for the restore within the next hour. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/plan")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockBackup.Plan> plan(@RequestParam("file") final MultipartFile file) throws IOException {
        try (InputStream input = file.getInputStream()) {
            return ResponseEntity.ok(mockBackup.plan(input));
        }
    }

    @Operation(summary = "Restore from an uploaded backup file", description = "With everything=true the projects, users and settings of the file are written, after a backup of the current state was written to the backup folder. Otherwise the projects named in projects (\"rest/<id>\", \"soap/<id>\") are restored. What is the same already is not touched, and nothing that is not in the file is deleted. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/restore")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<MockBackup.Restored> restore(@RequestBody final RestoreRequest request) throws IOException {
        return ResponseEntity.ok(mockBackup.restore(request.token(), Boolean.TRUE.equals(request.everything()),
                request.projects(), user()));
    }

    @ExceptionHandler(MockBackup.BackupException.class)
    public ResponseEntity<Map<String, String>> refused(final MockBackup.BackupException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", exception.getMessage()));
    }

    private static String user() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "?" : authentication.getName();
    }

}
