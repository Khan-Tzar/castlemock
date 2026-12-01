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
import com.castlemock.service.core.user.input.CreateUserInput;
import com.castlemock.service.core.user.input.DeleteUserInput;
import com.castlemock.service.core.user.input.ReadAllUsersInput;
import com.castlemock.service.core.user.input.ReadUserInput;
import com.castlemock.service.core.user.input.UpdateUserInput;
import com.castlemock.service.core.user.output.CreateUserOutput;
import com.castlemock.service.core.user.output.ReadAllUsersOutput;
import com.castlemock.service.core.user.output.ReadUserOutput;
import com.castlemock.service.core.user.output.UpdateUserOutput;
import com.castlemock.web.core.model.user.CreateUserRefusedResponse;
import com.castlemock.web.core.model.user.CreateUserRequest;
import com.castlemock.web.core.model.user.PasswordRefusedResponse;
import com.castlemock.web.core.model.user.UpdateUserRequest;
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
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/api/rest/core")
@Tag(name="Core - User", description="REST Operations for Castle Mock Core")
@ConditionalOnExpression("${server.mode.demo} == false")
public class UserCoreRestController extends AbstractRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserCoreRestController.class);

    // Only there while the LDAP login is switched on
    private final ObjectProvider<LdapAccountLinker> ldapAccountLinker;
    // The photo and the team from the directory, only there while the LDAP login is switched on
    private final ObjectProvider<UserDirectoryDetails> userDirectoryDetails;

    public UserCoreRestController(final ServiceProcessor serviceProcessor,
                                  final ObjectProvider<LdapAccountLinker> ldapAccountLinker,
                                  final ObjectProvider<UserDirectoryDetails> userDirectoryDetails){
        super(serviceProcessor);
        this.ldapAccountLinker = Objects.requireNonNull(ldapAccountLinker, "ldapAccountLinker");
        this.userDirectoryDetails = Objects.requireNonNull(userDirectoryDetails, "userDirectoryDetails");
    }

    @Operation(summary = "Get the photo of a user",
            description = "The photo of the user from LDAP, a small JPEG picture. 204 when the user has none "
                    + "or the photos are not read from LDAP. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/user/{userId}/photo")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<byte[]> getUserPhoto(@PathVariable("userId") final String userId) {
        final UserDirectoryDetails details = userDirectoryDetails.getIfAvailable();
        final Optional<byte[]> photo = details == null || !details.isPhotoEnabled()
                ? Optional.empty()
                : details.findPhoto(userId);
        return photo
                .map(bytes -> ResponseEntity.ok()
                        .contentType(MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.noStore())
                        .body(bytes))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary =  "Create user",
            description = "Create user. Required authorization: Admin. "
                    + "Refused with 403 while the LDAP login is switched on: the users come from LDAP then.")
    @RequestMapping(method = RequestMethod.POST, value = "/user")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<?> createUser(@RequestBody final CreateUserRequest request) {
        if (ldapAccountLinker.getIfAvailable() != null) {
            LOGGER.warn("The user {} was not created: the LDAP login is switched on, a new user appears at the first login with the domain account",
                    request.getUsername() == null ? "" : request.getUsername().replaceAll("[\\p{Cntrl}]", "?"));
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new CreateUserRefusedResponse(true, CreateUserRefusedResponse.LDAP_MESSAGE));
        }
        final CreateUserOutput output = serviceProcessor.process(CreateUserInput.builder()
                .email(request.getEmail())
                .role(request.getRole())
                .status(request.getStatus())
                .fullName(request.getFullName())
                .username(request.getUsername())
                .password(request.getPassword())
                .build());
        final User createdUser = output.getSavedUser()
                        .toBuilder()
                        .password(EMPTY)
                        .build();
        return ResponseEntity.ok(createdUser);
    }

    @Operation(summary =  "Update user",
            description = "Update user. Required authorization: Admin. While the LDAP login is switched on, "
                    + "a password for a user that is connected to a domain account is refused with 403.")
    @RequestMapping(method = RequestMethod.PUT, value = "/user/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<?> updateUser(@PathVariable("userId") final String userId,
                    @RequestBody final UpdateUserRequest request) {
        // A connected user signs in with the domain account. A local password for it would be a second
        // way in that the domain does not know about
        if (ldapAccountLinker.getIfAvailable() != null
                && request.getPassword().filter(password -> !password.isEmpty()).isPresent()) {
            final boolean connected = serviceProcessor.<ReadUserInput, ReadUserOutput>process(ReadUserInput.builder()
                            .userId(userId)
                            .build())
                    .getUser()
                    .flatMap(User::getLdapLinked)
                    .isPresent();
            if (connected) {
                LOGGER.warn("The user with the id {} was not updated: the request carries a password and the user is connected to a domain account",
                        userId.replaceAll("[\\p{Cntrl}]", "?"));
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new PasswordRefusedResponse(true, PasswordRefusedResponse.CONNECTED_MESSAGE));
            }
        }
        final UpdateUserOutput output = serviceProcessor.process(UpdateUserInput.builder()
                .id(userId)
                .email(request.getEmail().orElse(null))
                .role(request.getRole())
                .status(request.getStatus())
                .fullName(request.getFullName().orElse(null))
                .username(request.getUsername())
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

    @Operation(summary =  "Get all users",
            description = "Get all users. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/user")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<List<User>> getUsers() {
        final ReadAllUsersOutput output = serviceProcessor.process(new ReadAllUsersInput());
        final List<User> users = output.getUsers()
                .stream()
                .map(user -> user.toBuilder()
                    .password(EMPTY)
                    .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(users);
    }

    @Operation(summary =  "Get user",
            description = "Get user. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.GET, value = "/user/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    ResponseEntity<User> getUser(@PathVariable("userId") final String userId) {
        final ReadUserOutput output = serviceProcessor.process(ReadUserInput.builder()
                .userId(userId)
                .build());
        return output.getUser()
                .map(user -> user.toBuilder()
                        .password(EMPTY)
                        .build())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary =  "Delete user", description = "Delete user. Required authorization: Admin.")
    @RequestMapping(method = RequestMethod.DELETE, value = "/user/{userId}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public @ResponseBody
    void deleteUser(@PathVariable("userId") final String userId) {
        this.serviceProcessor.process(DeleteUserInput.builder()
                .userId(userId)
                .build());
        final UserDirectoryDetails details = userDirectoryDetails.getIfAvailable();
        if (details != null) {
            details.deletePhoto(userId);
        }
    }

}
