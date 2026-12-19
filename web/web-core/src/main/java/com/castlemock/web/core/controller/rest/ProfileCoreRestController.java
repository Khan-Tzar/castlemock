/*
 * Copyright 2019 Karl Dahlgren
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

package com.castlemock.web.core.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.input.UpdateCurrentUserInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.service.core.user.output.UpdateCurrentUserOutput;
import com.castlemock.web.core.model.UpdateProfileRequest;
import com.castlemock.web.core.model.user.PasswordRefusedResponse;
import com.castlemock.web.core.security.LdapAccountLinker;
import com.castlemock.web.core.security.UserDirectoryDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Objects;
import java.util.Optional;

@Controller
@RequestMapping("/api/rest/core")
@Tag(name="Core - Profile", description="REST Operations for Castle Mock Core")
@ConditionalOnExpression("${server.mode.demo} == false")
public class ProfileCoreRestController extends AbstractRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileCoreRestController.class);

    // Only there while the LDAP login is switched on
    private final ObjectProvider<LdapAccountLinker> ldapAccountLinker;
    // The photo and the team from the directory, only there while the LDAP login is switched on
    private final ObjectProvider<UserDirectoryDetails> userDirectoryDetails;

    public ProfileCoreRestController(final ServiceProcessor serviceProcessor,
                                     final ObjectProvider<LdapAccountLinker> ldapAccountLinker,
                                     final ObjectProvider<UserDirectoryDetails> userDirectoryDetails){
        super(serviceProcessor);
        this.ldapAccountLinker = Objects.requireNonNull(ldapAccountLinker, "ldapAccountLinker");
        this.userDirectoryDetails = Objects.requireNonNull(userDirectoryDetails, "userDirectoryDetails");
    }

    @Operation(summary = "Get the photo of the profile",
            description = "The photo of the current user from LDAP, a small JPEG picture. 204 when the user has none "
                    + "or the photos are not read from LDAP. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/profile/photo")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<byte[]> getProfilePhoto() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        final UserDirectoryDetails details = userDirectoryDetails.getIfAvailable();
        if (details == null || !details.isPhotoEnabled()) {
            return photoResponse(Optional.empty());
        }
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build());
        return photoResponse(output.getUser()
                .filter(user -> user.getLdapLinked().isPresent())
                .flatMap(user -> details.findPhoto(user.getId())));
    }

    private static ResponseEntity<byte[]> photoResponse(final Optional<byte[]> photo) {
        // Not kept by the browser: the address of the own photo is the same for every user
        return photo
                .map(bytes -> ResponseEntity.ok()
                        .contentType(MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.noStore())
                        .body(bytes))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Get profile", description = "Get current profile. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/profile")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<User> getProfile() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build());

        return output.getUser()
                .map(user -> user.toBuilder()
                        .password(EMPTY)
                        .build())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }


    @Operation(summary =  "Update profile",
            description = "Update current profile. Required authorization: Reader, Modifier or Admin. "
                    + "Refused with 403 when it carries a password while the LDAP login is switched on.")
    @RequestMapping(method = RequestMethod.PUT, value = "/profile")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<?> updateProfile(@RequestBody final UpdateProfileRequest request) {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // With the LDAP login on nobody changes the own password: a domain account has its password in
        // the domain, and the password of a local account is set by an administrator. The one
        // exception is the password that the installation gave: it has to be replaced
        if (ldapAccountLinker.getIfAvailable() != null && request.getPassword().filter(password -> !password.isEmpty()).isPresent()
                && !isPasswordChangeRequired(authentication)) {
            LOGGER.warn("The profile of the user {} was not updated: the request carries a password and the LDAP login is switched on",
                    authentication.getName().replaceAll("[\\p{Cntrl}]", "?"));
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new PasswordRefusedResponse(true, PasswordRefusedResponse.PROFILE_MESSAGE));
        }

        final UpdateCurrentUserOutput output = serviceProcessor.process(UpdateCurrentUserInput.builder()
                .username(request.getUsername())
                .fullName(request.getFullName().orElse(null))
                .email(request.getEmail().orElse(null))
                .password(request.getPassword().orElse(null))
                .build());

        final ResponseEntity<User> response = output.getUpdatedUser()
                .map(user -> user.toBuilder()
                        .password(EMPTY)
                        .build())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
        return response;
    }


    /** The shortest password that is accepted where a user chooses the own one */
    static final int PASSWORD_MIN_LENGTH = 8;

    @Operation(summary = "Change the own password",
            description = "Sets a new password for the current user: {\"password\": \"...\"}, at least 8 characters. "
                    + "While the user still has the password that the installation gave (the login answers "
                    + "passwordChangeRequired), this is the only call that the login opens besides the profile, and the "
                    + "new password must not be the present one. Refused with 403 while the LDAP login is switched on, "
                    + "except for that first change. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.PUT, value = "/profile/password")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<?> updatePassword(@RequestBody final java.util.Map<String, String> request) {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        final User user = serviceProcessor.<ReadUserByUsernameInput, ReadUserByUsernameOutput>process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build()).getUser().orElse(null);
        if (user == null) {
            return ResponseEntity.notFound().build();
        }
        if (ldapAccountLinker.getIfAvailable() != null && !user.isPasswordChangeRequired()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new PasswordRefusedResponse(true, PasswordRefusedResponse.PROFILE_MESSAGE));
        }
        final String password = request == null ? null : request.get("password");
        if (password == null || password.length() < PASSWORD_MIN_LENGTH) {
            return ResponseEntity.badRequest()
                    .body(java.util.Map.of("message", "The password needs at least " + PASSWORD_MIN_LENGTH + " characters"));
        }
        try {
            final UpdateCurrentUserOutput output = serviceProcessor.process(UpdateCurrentUserInput.builder()
                    .username(user.getUsername())
                    .fullName(user.getFullName().orElse(null))
                    .email(user.getEmail().orElse(null))
                    .password(password)
                    .build());
            LOGGER.info("The user {} changed the own password", user.getUsername().replaceAll("[\\p{Cntrl}]", "?"));
            return output.getUpdatedUser()
                    .map(updated -> updated.toBuilder()
                            .password(EMPTY)
                            .build())
                    .map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.notFound().build());
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", String.valueOf(exception.getMessage())));
        }
    }

    private boolean isPasswordChangeRequired(final Authentication authentication) {
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build());
        return output != null && output.getUser().map(User::isPasswordChangeRequired).orElse(false);
    }

}
