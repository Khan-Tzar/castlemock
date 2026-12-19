/*
 * Copyright 2020 Karl Dahlgren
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
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.service.core.user.output.UpdateCurrentUserOutput;
import com.castlemock.web.core.model.user.PasswordRefusedResponse;
import com.castlemock.web.core.security.LdapAccountLinker;
import com.castlemock.web.core.security.UserDirectoryDetails;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.web.core.model.UpdateProfileRequestTestBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfileCoreRestControllerTest {

    private ServiceProcessor serviceProcessor;
    private ObjectProvider<LdapAccountLinker> ldapAccountLinkerProvider;
    private ObjectProvider<UserDirectoryDetails> userDirectoryDetailsProvider;
    private ProfileCoreRestController profileCoreRestController;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup(){
        this.serviceProcessor = mock(ServiceProcessor.class);
        this.ldapAccountLinkerProvider = mock(ObjectProvider.class);
        this.userDirectoryDetailsProvider = mock(ObjectProvider.class);
        this.profileCoreRestController = new ProfileCoreRestController(serviceProcessor, ldapAccountLinkerProvider, userDirectoryDetailsProvider);
    }

    @AfterEach
    void clear(){
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Get profile - Unauthorized")
    void testGetProfile(){
        final ResponseEntity<User> responseEntity = profileCoreRestController.getProfile();
        assertNotNull(responseEntity);
        assertEquals(HttpStatus.UNAUTHORIZED, responseEntity.getStatusCode());
    }

    @Test
    @DisplayName("Update profile - Unauthorized")
    void testUpdateProfile(){
        final ResponseEntity<?> responseEntity = profileCoreRestController.updateProfile(UpdateProfileRequestTestBuilder.builder()
                .build());
        assertNotNull(responseEntity);
        assertEquals(HttpStatus.UNAUTHORIZED, responseEntity.getStatusCode());
    }

    @Test
    @DisplayName("Update profile with a password, LDAP off")
    void testUpdateProfileWithPassword(){
        login();
        when(serviceProcessor.process(any())).thenReturn(UpdateCurrentUserOutput.builder()
                .updatedUser(UserTestBuilder.build())
                .build());

        final ResponseEntity<?> responseEntity = profileCoreRestController.updateProfile(UpdateProfileRequestTestBuilder.builder()
                .password("new-password")
                .build());

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        verify(serviceProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("Update profile with a password is refused while the LDAP login is on")
    void testUpdateProfileWithPasswordAndLdap(){
        login();
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));

        final ResponseEntity<?> responseEntity = profileCoreRestController.updateProfile(UpdateProfileRequestTestBuilder.builder()
                .password("new-password")
                .build());

        assertEquals(HttpStatus.FORBIDDEN, responseEntity.getStatusCode());
        final PasswordRefusedResponse body = assertInstanceOf(PasswordRefusedResponse.class, responseEntity.getBody());
        assertEquals(PasswordRefusedResponse.PROFILE_MESSAGE, body.getMessage());
        // The user is read, to see whether the password is the one of the installation; nothing is saved
        verify(serviceProcessor, never()).process(any(com.castlemock.service.core.user.input.UpdateCurrentUserInput.class));
    }

    @Test
    @DisplayName("Update profile without a password still works while the LDAP login is on")
    void testUpdateProfileWithoutPasswordAndLdap(){
        login();
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));
        when(serviceProcessor.process(any())).thenReturn(UpdateCurrentUserOutput.builder()
                .updatedUser(UserTestBuilder.build())
                .build());

        for (final String password : new String[]{null, ""}) {
            final ResponseEntity<?> responseEntity = profileCoreRestController.updateProfile(UpdateProfileRequestTestBuilder.builder()
                    .password(password)
                    .build());
            assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        }
        verify(serviceProcessor, times(2)).process(any());
    }

    @Test
    @DisplayName("The own photo from the directory")
    void testGetProfilePhoto(){
        login();
        final User user = UserTestBuilder.builder().ldapLinked(new Date()).build();
        when(serviceProcessor.process(any())).thenReturn(ReadUserByUsernameOutput.builder().user(user).build());
        final UserDirectoryDetails details = mock(UserDirectoryDetails.class);
        when(userDirectoryDetailsProvider.getIfAvailable()).thenReturn(details);
        when(details.isPhotoEnabled()).thenReturn(true);
        when(details.findPhoto(user.getId())).thenReturn(Optional.of(new byte[]{1, 2, 3}));

        final ResponseEntity<byte[]> responseEntity = profileCoreRestController.getProfilePhoto();

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        assertEquals(3, responseEntity.getBody().length);
    }

    @Test
    @DisplayName("No photo for a local user and while the photos are not read from the directory")
    void testGetProfilePhotoWithoutPhoto(){
        login();
        assertEquals(HttpStatus.NO_CONTENT, profileCoreRestController.getProfilePhoto().getStatusCode());

        final User local = UserTestBuilder.builder().ldapLinked(null).build();
        when(serviceProcessor.process(any())).thenReturn(ReadUserByUsernameOutput.builder().user(local).build());
        final UserDirectoryDetails details = mock(UserDirectoryDetails.class);
        when(userDirectoryDetailsProvider.getIfAvailable()).thenReturn(details);
        when(details.isPhotoEnabled()).thenReturn(true);

        assertEquals(HttpStatus.NO_CONTENT, profileCoreRestController.getProfilePhoto().getStatusCode());
        verify(details, never()).findPhoto(any());
    }

    private static void login() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("username", null, List.of()));
    }


    private User loggedIn(final boolean passwordChangeRequired) {
        final User user = UserTestBuilder.builder().build().toBuilder()
                .passwordChangeRequired(passwordChangeRequired)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getUsername(), "x", List.of()));
        when(serviceProcessor.process(any(com.castlemock.service.core.user.input.ReadUserByUsernameInput.class)))
                .thenReturn(ReadUserByUsernameOutput.builder().user(user).build());
        when(serviceProcessor.process(any(com.castlemock.service.core.user.input.UpdateCurrentUserInput.class)))
                .thenReturn(UpdateCurrentUserOutput.builder().updatedUser(user).build());
        return user;
    }

    @Test
    @DisplayName("Change the own password - the profile stays as it is, only the password is sent on")
    void testUpdatePassword(){
        final User user = loggedIn(true);
        final ResponseEntity<?> response = profileCoreRestController.updatePassword(java.util.Map.of("password", "a new password"));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("", ((User) response.getBody()).getPassword());
        final org.mockito.ArgumentCaptor<com.castlemock.service.core.user.input.UpdateCurrentUserInput> input =
                org.mockito.ArgumentCaptor.forClass(com.castlemock.service.core.user.input.UpdateCurrentUserInput.class);
        verify(serviceProcessor, times(2)).process(input.capture());
        assertEquals(user.getUsername(), input.getValue().getUsername());
        assertEquals(user.getEmail(), input.getValue().getEmail());
        assertEquals(Optional.of("a new password"), input.getValue().getPassword());
    }

    @Test
    @DisplayName("Change the own password - a short one, none and the present one are refused")
    void testUpdatePasswordRefused(){
        loggedIn(true);
        assertEquals(HttpStatus.BAD_REQUEST, profileCoreRestController.updatePassword(java.util.Map.of("password", "short")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, profileCoreRestController.updatePassword(java.util.Map.of()).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, profileCoreRestController.updatePassword(null).getStatusCode());
        verify(serviceProcessor, never()).process(any(com.castlemock.service.core.user.input.UpdateCurrentUserInput.class));

        when(serviceProcessor.process(any(com.castlemock.service.core.user.input.UpdateCurrentUserInput.class)))
                .thenThrow(new IllegalArgumentException("The new password must not be the present one"));
        final ResponseEntity<?> same = profileCoreRestController.updatePassword(java.util.Map.of("password", "the present one"));
        assertEquals(HttpStatus.BAD_REQUEST, same.getStatusCode());
        assertEquals(java.util.Map.of("message", "The new password must not be the present one"), same.getBody());
    }

    @Test
    @DisplayName("Change the own password - with the LDAP login only the password of the installation is changed")
    void testUpdatePasswordWithLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(mock(LdapAccountLinker.class));
        loggedIn(false);
        final ResponseEntity<?> refused = profileCoreRestController.updatePassword(java.util.Map.of("password", "a new password"));
        assertEquals(HttpStatus.FORBIDDEN, refused.getStatusCode());
        assertInstanceOf(PasswordRefusedResponse.class, refused.getBody());

        loggedIn(true);
        assertEquals(HttpStatus.OK, profileCoreRestController.updatePassword(java.util.Map.of("password", "a new password")).getStatusCode());
    }

    @Test
    @DisplayName("Change the own password - Unauthorized")
    void testUpdatePasswordUnauthorized(){
        assertEquals(HttpStatus.UNAUTHORIZED, profileCoreRestController.updatePassword(java.util.Map.of("password", "a new password")).getStatusCode());
    }
}
