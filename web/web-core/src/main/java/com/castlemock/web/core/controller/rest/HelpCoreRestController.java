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

import com.castlemock.web.core.help.Help;
import com.castlemock.web.core.help.HelpStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core/help")
@Tag(name = "Core - Help", description = "The help of the running version, shown by the Help page")
public class HelpCoreRestController {

    private final HelpStore helpStore;

    public HelpCoreRestController(final HelpStore helpStore) {
        this.helpStore = Objects.requireNonNull(helpStore, "helpStore");
    }

    @Operation(summary = "The help", description = "The sections of the help that comes with the running version: id, title, group, keywords and the text in markdown. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET)
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Help> read() {
        return ResponseEntity.ok(helpStore.read());
    }
}
