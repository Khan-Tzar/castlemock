/*
 * Copyright 2020 Karl Dahlgren
 *
 * Licensed under the Apache License, System 2.0 (the "License");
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
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.service.core.user.input.DeleteUserInput;
import com.castlemock.service.core.user.input.ReadAllUsersInput;
import com.castlemock.service.core.user.input.ReadUserInput;
import com.castlemock.service.core.user.input.UpdateUserInput;
import com.castlemock.service.core.user.output.CreateUserOutput;
import com.castlemock.service.core.user.output.DeleteUserOutput;
import com.castlemock.service.core.user.output.ReadAllUsersOutput;
import com.castlemock.service.core.user.output.ReadUserOutput;
import com.castlemock.service.core.user.output.UpdateUserOutput;
import com.castlemock.web.core.model.user.CreateUserRefusedResponse;
import com.castlemock.web.core.model.user.CreateUserRequest;
import com.castlemock.web.core.model.user.CreateUserRequestTestBuilder;
import com.castlemock.web.core.model.user.PasswordRefusedResponse;
import com.castlemock.web.core.model.user.UpdateUserRequest;
import com.castlemock.web.core.model.user.UpdateUserRequestTestBuilder;
import com.castlemock.web.core.security.LdapAccountLinker;
import com.castlemock.web.core.security.UserDirectoryDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserCoreRestControllerTest {

    private ServiceProcessor serviceProcessor;
    private UserCoreRestController userCoreRestController;
    private ObjectProvider<LdapAccountLinker> ldapAccountLinkerProvider;
    private ObjectProvider<UserDirectoryDetails> userDirectoryDetailsProvider;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup(){
        this.serviceProcessor = mock(ServiceProcessor.class);
        this.ldapAccountLinkerProvider = mock(ObjectProvider.class);
        this.userDirectoryDetailsProvider = mock(ObjectProvider.class);
        this.userCoreRestController = new UserCoreRestController(serviceProcessor, ldapAccountLinkerProvider, userDirectoryDetailsProvider);
    }

    @Test
    @DisplayName("Create user")
    void testCreateUser(){
        final CreateUserRequest request = CreateUserRequestTestBuilder.build();
        final User createdUser = UserTestBuilder.build();

        when(serviceProcessor.process(any())).thenReturn(CreateUserOutput.builder()
                .savedUser(createdUser)
                .build());
        final ResponseEntity<?> responseEntity = this.userCoreRestController.createUser(request);

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertNotNull(responseEntity.getBody());
        assertEquals(createdUser.toBuilder()
                .password("")
                .build(), responseEntity.getBody());

        verify(serviceProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("Create user is refused while the LDAP login is on")
    void testCreateUserWithLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));

        final ResponseEntity<?> responseEntity =
                this.userCoreRestController.createUser(CreateUserRequestTestBuilder.build());

        assertEquals(HttpStatus.FORBIDDEN, responseEntity.getStatusCode());
        final CreateUserRefusedResponse body = assertInstanceOf(CreateUserRefusedResponse.class, responseEntity.getBody());
        assertEquals(CreateUserRefusedResponse.LDAP_MESSAGE, body.getMessage());
        verify(serviceProcessor, never()).process(any());
    }

    @Test
    @DisplayName("Update user without a password still works while the LDAP login is on")
    void testUpdateUserWithLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));
        final User updatedUser = UserTestBuilder.build();
        when(serviceProcessor.process(any())).thenReturn(UpdateUserOutput.builder()
                .updatedUser(updatedUser)
                .build());

        final ResponseEntity<?> responseEntity = this.userCoreRestController.updateUser(updatedUser.getId(),
                UpdateUserRequestTestBuilder.builder().password(null).build());

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        verify(serviceProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("With the LDAP login on an administrator sets the password of a local user")
    void testUpdateUserPasswordOfLocalUserWithLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));
        final User local = UserTestBuilder.builder().ldapLinked(null).build();
        when(serviceProcessor.process(any(ReadUserInput.class))).thenReturn(ReadUserOutput.builder()
                .user(local)
                .build());
        when(serviceProcessor.process(any(UpdateUserInput.class))).thenReturn(UpdateUserOutput.builder()
                .updatedUser(local)
                .build());

        final ResponseEntity<?> responseEntity =
                this.userCoreRestController.updateUser(local.getId(), UpdateUserRequestTestBuilder.build());

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        verify(serviceProcessor, times(1)).process(any(UpdateUserInput.class));
    }

    @Test
    @DisplayName("With the LDAP login on nobody sets the password of a user connected to a domain account")
    void testUpdateUserPasswordOfConnectedUserWithLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));
        final User connected = UserTestBuilder.builder().ldapLinked(new Date()).build();
        when(serviceProcessor.process(any(ReadUserInput.class))).thenReturn(ReadUserOutput.builder()
                .user(connected)
                .build());

        final ResponseEntity<?> responseEntity =
                this.userCoreRestController.updateUser(connected.getId(), UpdateUserRequestTestBuilder.build());

        assertEquals(HttpStatus.FORBIDDEN, responseEntity.getStatusCode());
        final PasswordRefusedResponse body = assertInstanceOf(PasswordRefusedResponse.class, responseEntity.getBody());
        assertEquals(PasswordRefusedResponse.CONNECTED_MESSAGE, body.getMessage());
        verify(serviceProcessor, never()).process(any(UpdateUserInput.class));
    }

    @Test
    @DisplayName("Update user")
    void testUpdateUser(){
        final String userId = IdUtility.generateId();
        final UpdateUserRequest request = UpdateUserRequestTestBuilder.build();
        final User updatedUser = UserTestBuilder.build();

        when(serviceProcessor.process(any())).thenReturn(UpdateUserOutput.builder()
                .updatedUser(updatedUser)
                .build());

        final ResponseEntity<?> responseEntity = this.userCoreRestController.updateUser(userId, request);

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertNotNull(responseEntity.getBody());
        assertEquals(updatedUser.toBuilder()
                .password("")
                .build(), responseEntity.getBody());

        verify(serviceProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("Get users")
    void testGetUsers(){
        final User user = UserTestBuilder.builder().build();

        when(serviceProcessor.process(any())).thenReturn(ReadAllUsersOutput.builder()
                .users(List.of(user))
                .build());

        final ResponseEntity<List<User>> responseEntity = this.userCoreRestController.getUsers();

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertNotNull(responseEntity.getBody());
        assertEquals(List.of(user.toBuilder()
                .password("")
                .build()), responseEntity.getBody());

        verify(serviceProcessor, times(1)).process(any(ReadAllUsersInput.class));
    }

    @Test
    @DisplayName("Get user")
    void testGetUser(){
        final User user = UserTestBuilder.builder().build();

        when(serviceProcessor.process(any())).thenReturn(ReadUserOutput.builder()
                .user(user)
                .build());

        final ResponseEntity<User> responseEntity = this.userCoreRestController.getUser(user.getId());

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertNotNull(responseEntity.getBody());
        assertEquals(user.toBuilder()
                .password("")
                .build(), responseEntity.getBody());

        verify(serviceProcessor, times(1)).process(any(ReadUserInput.class));
    }

    @Test
    @DisplayName("Delete user")
    void testUser(){
        when(serviceProcessor.process(any())).thenReturn(new DeleteUserOutput());

        this.userCoreRestController.deleteUser("userid");

        verify(serviceProcessor, times(1)).process(any(DeleteUserInput.class));
    }

    @Test
    @DisplayName("The photo of a user from the directory")
    void testGetUserPhoto(){
        final UserDirectoryDetails details = mock(UserDirectoryDetails.class);
        when(userDirectoryDetailsProvider.getIfAvailable()).thenReturn(details);
        when(details.isPhotoEnabled()).thenReturn(true);
        when(details.findPhoto("with")).thenReturn(Optional.of(new byte[]{1, 2, 3}));
        when(details.findPhoto("without")).thenReturn(Optional.empty());

        final ResponseEntity<byte[]> with = this.userCoreRestController.getUserPhoto("with");
        assertEquals(HttpStatus.OK, with.getStatusCode());
        assertEquals(MediaType.IMAGE_JPEG, with.getHeaders().getContentType());
        assertEquals(3, with.getBody().length);

        assertEquals(HttpStatus.NO_CONTENT, this.userCoreRestController.getUserPhoto("without").getStatusCode());
    }

    @Test
    @DisplayName("No photo while the photos are not read from the directory")
    void testGetUserPhotoWithoutDirectory(){
        assertEquals(HttpStatus.NO_CONTENT, this.userCoreRestController.getUserPhoto("with").getStatusCode());

        final UserDirectoryDetails details = mock(UserDirectoryDetails.class);
        when(userDirectoryDetailsProvider.getIfAvailable()).thenReturn(details);
        when(details.isPhotoEnabled()).thenReturn(false);
        assertEquals(HttpStatus.NO_CONTENT, this.userCoreRestController.getUserPhoto("with").getStatusCode());
        verify(details, never()).findPhoto(any());
    }

    @Test
    @DisplayName("Deleting a user deletes the stored photo")
    void testDeleteUserDeletesThePhoto(){
        final UserDirectoryDetails details = mock(UserDirectoryDetails.class);
        when(userDirectoryDetailsProvider.getIfAvailable()).thenReturn(details);

        this.userCoreRestController.deleteUser("gone");

        verify(details, times(1)).deletePhoto("gone");
    }

}
