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

import com.castlemock.web.core.contact.Contact;
import com.castlemock.web.core.contact.ContactStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

/**
 * The contact of the team that runs Castle Mock. Everybody reads it, also the login page before
 * anybody is logged in; an administrator sets it.
 */
@Controller
@RequestMapping("/api/rest/core")
@Tag(name = "Core - Contact", description = "REST Operations for Castle Mock Core")
public class ContactCoreRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ContactCoreRestController.class);

    private final ContactStore contactStore;

    public ContactCoreRestController(final ContactStore contactStore) {
        this.contactStore = Objects.requireNonNull(contactStore, "contactStore");
    }

    @Operation(summary = "Get contact", description = "The name and the e-mail address of the team that runs Castle Mock. No authorization is required.")
    @RequestMapping(method = RequestMethod.GET, value = "/contact")
    public @ResponseBody ResponseEntity<Contact> getContact() {
        return ResponseEntity.ok(contactStore.read());
    }

    @Operation(summary = "Update contact", description = "Set the name and the e-mail address of the team that runs Castle Mock. Both can be empty. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/contact")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<?> updateContact(@RequestBody final Contact contact) {
        try {
            final Contact saved = contactStore.save(contact);
            LOGGER.info("The contact was set to \"{}\", {}", saved.name(), saved.email());
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
        }
    }

}
