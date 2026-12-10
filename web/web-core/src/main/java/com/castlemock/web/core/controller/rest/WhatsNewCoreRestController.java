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

import com.castlemock.web.core.whatsnew.WhatsNew;
import com.castlemock.web.core.whatsnew.WhatsNewStore;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core/whatsnew")
@Tag(name = "Core - What's new", description = "The notice that shows each user once what a new version brings")
public class WhatsNewCoreRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsNewCoreRestController.class);

    private final WhatsNewStore whatsNewStore;

    public WhatsNewCoreRestController(final WhatsNewStore whatsNewStore) {
        this.whatsNewStore = Objects.requireNonNull(whatsNewStore, "whatsNewStore");
    }

    /** The local note of the administrators */
    public record Note(String note) {
    }

    @Operation(summary = "What's new for the current user", description = "The running version, the notes of the versions the current user has not confirmed yet (newest first, empty when there is nothing to show), the notes of every version up to the running one and the local note of the administrators. The pages ask for it after login; the mocks never show it. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET)
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<WhatsNew> read() {
        return ResponseEntity.ok(whatsNewStore.read(username()));
    }

    @Operation(summary = "The current user has read the notice", description = "The notice is not shown to the current user again until a newer version runs. The answer is the notice after it. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/seen")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<WhatsNew> seen() {
        return ResponseEntity.ok(whatsNewStore.confirm(username()));
    }

    @Operation(summary = "Set the local note", description = "A note of the administrators that the notice shows under the notes of the versions, for example who to ask to allow a host for callbacks. Up to 2000 characters, empty removes it. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/note")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> note(@RequestBody final Note note) {
        try {
            final String saved = whatsNewStore.saveNote(note == null ? null : note.note());
            LOGGER.info("The user {} set the local note of the \"What's new\" notice ({} characters)", username(), saved.length());
            return ResponseEntity.ok(new Note(saved));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", exception.getMessage()));
        }
    }

    private static String username() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            throw new IllegalStateException("No user");
        }
        return authentication.getName();
    }
}
