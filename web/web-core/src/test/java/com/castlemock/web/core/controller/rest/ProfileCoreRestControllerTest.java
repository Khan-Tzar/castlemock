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

import java.util.List;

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
    private ProfileCoreRestController profileCoreRestController;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup(){
        this.serviceProcessor = mock(ServiceProcessor.class);
        this.ldapAccountLinkerProvider = mock(ObjectProvider.class);
        this.profileCoreRestController = new ProfileCoreRestController(serviceProcessor, ldapAccountLinkerProvider);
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
        verify(serviceProcessor, never()).process(any());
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

    private static void login() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("username", null, List.of()));
    }

}
